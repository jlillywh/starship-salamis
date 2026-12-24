package com.lillywhite.gravityrun.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot

class CameraTest {
    private val cfg = Config()
    private fun body(x: Double, y: Double, vx: Double = 0.0, vy: Double = 0.0) = Body().apply { this.x = x; this.y = y; this.vx = vx; this.vy = vy }

    @Test
    fun worldIsSeveralScreensAcrossAtTheOldZoom() {
        // Playtest 0.2.0: a much larger world (about 4 x 4 screens), same on-screen ship size (one screen
        // still spans 900 world units top to bottom)
        assertEquals(4.0, cfg.width / cfg.viewWidth, 1e-9)
        assertEquals(4.0, cfg.height / cfg.viewHeight, 1e-9)
        assertEquals(900.0, cfg.viewHeight, 0.0)
    }

    @Test
    fun aShipAtRestIsCentred() {
        val cam = Camera(cfg)
        val ship = body(1234.0, 567.0)
        cam.snap(ship)
        assertEquals(1234.0, cam.x, 1e-9); assertEquals(567.0, cam.y, 1e-9)
        assertEquals(0.0, cam.offsetX(ship.x), 1e-9); assertEquals(0.0, cam.offsetY(ship.y), 1e-9)
        // From elsewhere it glides there (smoothly: no single step covers the gap)
        val far = body(2000.0, 1500.0)
        var biggestStep = 0.0
        repeat((3.0 / cfg.dt).toInt()) {
            val ox = cam.x; val oy = cam.y
            cam.follow(far, cfg.dt)
            biggestStep = maxOf(biggestStep, hypot(cam.x - ox, cam.y - oy))
        }
        assertEquals(2000.0, cam.x, 0.5); assertEquals(1500.0, cam.y, 0.5)
        assertTrue("glides, never jumps ($biggestStep u in one step)", biggestStep < 50.0)
    }

    @Test
    fun looksAheadInTheDirectionOfTravelWithACap() {
        val cam = Camera(cfg)
        val out = DoubleArray(2)
        cam.leadFor(100.0, 0.0, out)
        assertEquals(100.0 * cfg.camLead, out[0], 1e-9); assertEquals(0.0, out[1], 1e-9)
        cam.leadFor(0.0, -5000.0, out) // very fast: capped
        assertEquals(0.0, out[0], 1e-9); assertEquals(-cfg.camMaxLead * cfg.viewHeight, out[1], 1e-9)

        // Flying steadily to the right: the camera settles ahead of the ship, so the player sees more of
        // what's coming, and the ship stays well inside the screen
        val ship = body(1000.0, 1000.0, 250.0, 0.0)
        cam.snap(ship)
        repeat((4.0 / cfg.dt).toInt()) {
            ship.x += ship.vx * cfg.dt
            cam.follow(ship, cfg.dt)
        }
        val ahead = -cam.offsetX(ship.x) // camera centre minus ship position
        assertTrue("camera ahead of the ship ($ahead)", ahead > 20.0)
        assertTrue("ship stays near the middle ($ahead)", ahead < cfg.camMaxLead * cfg.viewHeight + 1e-9)
        assertEquals(0.0, cam.offsetY(ship.y), 1e-6)
    }

    @Test
    fun followsAcrossTheWorldSeamWithoutAJump() {
        val cam = Camera(cfg)
        val ship = body(cfg.width - 100.0, 300.0, 300.0, 0.0)
        cam.snap(ship)
        repeat((2.0 / cfg.dt).toInt()) {
            ship.x += ship.vx * cfg.dt
            if (ship.x >= cfg.width) ship.x -= cfg.width
            val before = cam.travelX
            cam.follow(ship, cfg.dt)
            assertTrue("smooth travel", abs(cam.travelX - before) < 10.0)
            assertTrue("ship stays on screen", abs(cam.offsetX(ship.x)) < cfg.viewWidth / 2)
            assertTrue(cam.x >= 0 && cam.x < cfg.width)
        }
        assertTrue("crossed the seam", ship.x < 1000.0)
        assertTrue("parallax travel keeps counting up", cam.travelX > 400.0)
    }

    @Test
    fun drawsTheWorldOnceOrUpToFourTimesNearASeam() {
        val cam = Camera(cfg)
        val out = DoubleArray(8)
        val halfW = cfg.viewWidth / 2
        val halfH = cfg.viewHeight / 2
        cam.snap(body(cfg.cx, cfg.cy))
        assertEquals(1, cam.worldCopies(halfW, halfH, out))
        assertEquals(0.0, out[0], 0.0); assertEquals(0.0, out[1], 0.0)
        cam.snap(body(100.0, cfg.cy)) // near the left seam: the far right of the world shows on the left
        assertEquals(2, cam.worldCopies(halfW, halfH, out))
        assertTrue((0 until 2).any { out[it * 2] == -cfg.width })
        cam.snap(body(cfg.width - 50.0, 30.0)) // a corner: four copies
        assertEquals(4, cam.worldCopies(halfW, halfH, out))
    }

    @Test
    fun wrappedOffsetsAndMinimapTakeTheShortWayRound() {
        assertEquals(-100.0, wrapDelta(cfg.width - 100.0, cfg.width), 1e-9)
        assertEquals(100.0, wrapDelta(100.0 - cfg.width, cfg.width), 1e-9)
        val cam = Camera(cfg)
        cam.snap(body(50.0, 50.0))
        assertEquals(-150.0, cam.offsetX(cfg.width - 100.0), 1e-9)
        assertEquals(-150.0, cam.offsetY(cfg.height - 100.0), 1e-9)
        // Minimap 320 px wide, centred on the camera: a point a quarter-world to the right is 80 px right
        assertEquals(80.0, minimapOffset(cfg.width / 4, cfg.width, 320.0), 1e-9)
        assertEquals(-80.0, minimapOffset(cfg.width * 3 / 4, cfg.width, 320.0), 1e-9)
    }

    @Test
    fun edgeMarkerPointsAtTheTargetFromTheScreenEdge() {
        val out = DoubleArray(3)
        val hw = 1200.0
        val hh = 540.0
        assertFalse("on screen: no marker", edgeMarker(300.0, -200.0, hw, hh, 40.0, 150.0, out))
        // Straight right: on the right edge, pointing right
        assertTrue(edgeMarker(5000.0, 0.0, hw, hh, 40.0, 150.0, out))
        assertEquals(hw - 40.0, out[0], 1e-9); assertEquals(0.0, out[1], 1e-9); assertEquals(0.0, out[2], 1e-9)
        // Straight up (y down): on the top inset edge, pointing up
        assertTrue(edgeMarker(0.0, -3000.0, hw, hh, 40.0, 150.0, out))
        assertEquals(0.0, out[0], 1e-9); assertEquals(-(hh - 150.0), out[1], 1e-9); assertEquals(-PI / 2, out[2], 1e-9)
        // Diagonal down-left: on the line towards the target, on the inset box's border
        assertTrue(edgeMarker(-4000.0, 4000.0, hw, hh, 40.0, 150.0, out))
        assertEquals(-out[0], out[1], 1e-9)
        assertEquals(hh - 150.0, out[1], 1e-9)
        assertEquals(3 * PI / 4, out[2], 1e-9)
    }

    @Test
    fun zoomOpensWhenSpeedingUpAndClosesInWhenSlowing() {
        // Jason's 2026-12-22 list: automatic speed zoom
        val cam = Camera(cfg)
        val still = body(1000.0, 1000.0)
        cam.snap(still)
        assertEquals("still: zoomed in", cfg.camZoomNear, cam.zoom, 1e-9)
        assertTrue("near < 1 < far", cfg.camZoomNear < 1.0 && cfg.camZoomFar > 1.0)
        // Speeding up: the view opens smoothly (never jumps) to the far zoom
        val fast = body(1000.0, 1000.0, vx = cfg.camZoomSpeed * 1.5)
        var last = cam.zoom
        repeat((5.0 / cfg.dt).toInt()) {
            fast.x += fast.vx * cfg.dt
            cam.follow(fast, cfg.dt)
            assertTrue("eases out, monotonic", cam.zoom >= last - 1e-12)
            assertTrue("smooth", cam.zoom - last < 0.02)
            last = cam.zoom
        }
        assertEquals("at speed: zoomed out", cfg.camZoomFar, cam.zoom, 0.01)
        // Slowing down: it closes back in
        val slow = body(fast.x, fast.y, vx = cfg.camZoomSpeed * 0.3)
        repeat((5.0 / cfg.dt).toInt()) { slow.x += slow.vx * cfg.dt; cam.follow(slow, cfg.dt) }
        assertTrue("slowing closes in", cam.zoom < cfg.camZoomFar - 0.2)
        assertEquals(cam.zoomFor(slow.vx, slow.vy), cam.zoom, 0.01)
        // Monotonic in speed and never outside the near..far range
        var z = 0.0
        for (v in 0..1000 step 50) {
            val zv = cam.zoomFor(v.toDouble(), 0.0)
            assertTrue(zv >= z && zv in cfg.camZoomNear..cfg.camZoomFar)
            z = zv
        }
        assertEquals("direction does not matter", cam.zoomFor(300.0, 0.0), cam.zoomFor(0.0, -300.0), 1e-12)
    }

    @Test
    fun snapSetsTheZoomAtOnceAndTheZoomDoesNotMoveTheCentre() {
        val cam = Camera(cfg)
        val fast = body(2000.0, 1500.0, vx = cfg.camZoomSpeed * 2)
        cam.snap(fast)
        assertEquals("a new round at speed starts zoomed out", cfg.camZoomFar, cam.zoom, 1e-9)
        val lead = DoubleArray(2)
        cam.leadFor(fast.vx, fast.vy, lead)
        assertEquals("the centre is the ship plus its lead, whatever the zoom", 2000.0 + lead[0], cam.x, 1e-9)
        // Half the zoom-speed: part way, on the smoothstep (a gentle start)
        val half = cam.zoomFor(cfg.camZoomSpeed / 2, 0.0)
        assertEquals((cfg.camZoomNear + cfg.camZoomFar) / 2, half, 1e-9)
        val tenth = cam.zoomFor(cfg.camZoomSpeed / 10, 0.0)
        assertTrue("gentle near still: a slow drift barely zooms", tenth - cfg.camZoomNear < 0.05 * (cfg.camZoomFar - cfg.camZoomNear))
        // A tiny shake of speed (a single frame of thrust) moves the zoom only a hair: no pumping
        val c2 = Camera(cfg)
        c2.snap(body(0.0, 0.0, vx = 200.0))
        val z0 = c2.zoom
        c2.follow(body(0.0, 0.0, vx = 260.0), cfg.dt)
        assertTrue(kotlin.math.abs(c2.zoom - z0) < 0.002)
    }
}

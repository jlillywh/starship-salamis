package com.lillywhite.gravityrun.core

import java.util.concurrent.Callable
import java.util.concurrent.Executors

/**
 * Runs independent simulations (each bout with its own Match and seeded pilots, no shared state) on a few
 * threads and hands back the results in index order, so sums come out bit-for-bit as in a plain loop. Two
 * threads by default (the XPS has 4 cores and must stay responsive); GR_TEST_THREADS overrides, 1 = serial.
 */
object InOrder {
    val threads: Int = System.getenv("GR_TEST_THREADS")?.toIntOrNull()?.coerceAtLeast(1) ?: 2

    fun <T> map(count: Int, f: (Int) -> T): List<T> {
        if (threads == 1 || count < 2) return List(count, f)
        val pool = Executors.newFixedThreadPool(threads)
        try {
            val futures = (0 until count).map { i -> pool.submit(Callable { f(i) }) }
            return futures.map { it.get() }
        } finally {
            pool.shutdown()
        }
    }
}

@file:Suppress("unused")

package android.content

import android.content.res.AssetManager
import android.content.res.Resources
import android.graphics.drawable.Drawable
import android.graphics.drawable.VectorDrawable
import com.lillywhite.gravityrun.R

/**
 * Desktop stand-in for android.content.Context: colours and strings come from the generated R (baked from
 * the app's res/values), drawables are parsed from res/drawable on the classpath, assets from assets/.
 * [density] is the dp-to-pixel factor the window chooses (see the desktop Main).
 */
open class Context(density: Float = 1f) {
    val resources = Resources(density)
    val assets = AssetManager()
    val packageName = "com.lillywhite.gravityrun"
    private val drawables = HashMap<Int, VectorDrawable>()

    fun getColor(id: Int): Int = R.values.colors[id - COLOR_BASE]
    fun getString(id: Int): String = R.values.strings[id - STRING_BASE]
    fun getString(id: Int, vararg args: Any?): String = getString(id).format(*args)
    fun getDrawable(id: Int): Drawable? {
        val name = R.values.drawableNames.getOrNull(id - DRAWABLE_BASE) ?: return null
        return drawables.getOrPut(id) {
            val text = javaClass.getResourceAsStream("/res/drawable/$name.xml")?.use { it.readBytes().decodeToString() }
                ?: throw IllegalStateException("missing drawable $name")
            VectorDrawable.parse(text)
        }.mutate()
    }

    companion object {
        const val COLOR_BASE = 0x7f010000
        const val STRING_BASE = 0x7f020000
        const val DRAWABLE_BASE = 0x7f030000
    }
}

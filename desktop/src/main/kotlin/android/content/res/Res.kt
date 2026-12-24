@file:Suppress("unused", "UNUSED_PARAMETER")

package android.content.res

import android.content.Context
import android.util.DisplayMetrics
import com.lillywhite.gravityrun.R

/** Desktop stand-in for Resources: the display density and name lookups. */
class Resources(density: Float) {
    val displayMetrics = DisplayMetrics().also { it.density = density }
    fun getIdentifier(name: String, type: String, pkg: String): Int = when (type) {
        "drawable" -> R.values.drawableNames.indexOf(name).let { if (it < 0) 0 else Context.DRAWABLE_BASE + it }
        "string" -> R.values.stringNames.indexOf(name).let { if (it < 0) 0 else Context.STRING_BASE + it }
        "color" -> R.values.colorNames.indexOf(name).let { if (it < 0) 0 else Context.COLOR_BASE + it }
        else -> 0
    }
}

/** Desktop stand-in for AssetManager: the app's assets/ folder on the classpath. */
class AssetManager {
    fun open(path: String): java.io.InputStream =
        javaClass.getResourceAsStream("/assets/$path") ?: throw java.io.FileNotFoundException("asset $path")
}

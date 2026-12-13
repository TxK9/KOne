package android.content

import android.content.res.AssetManager
import java.io.File

/** JVM stand-in exposing only the members used by tested sources. */
abstract class Context {
    abstract fun getString(resId: Int): String
    open val filesDir: File get() = throw UnsupportedOperationException("filesDir is not stubbed")
    open val assets: AssetManager get() = throw UnsupportedOperationException("assets are not stubbed")
}

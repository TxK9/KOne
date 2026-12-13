package android.content.res

import java.io.InputStream

/** JVM stand-in for the asset lookup used by tested sources. */
abstract class AssetManager {
    abstract fun open(fileName: String): InputStream
}

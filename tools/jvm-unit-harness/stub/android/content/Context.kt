package android.content

/** JVM stand-in exposing only the string lookup used by tested sources. */
abstract class Context {
    abstract fun getString(resId: Int): String
}

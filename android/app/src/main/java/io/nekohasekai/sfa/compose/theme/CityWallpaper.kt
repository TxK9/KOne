package io.nekohasekai.sfa.compose.theme

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.RenderEffect
import android.graphics.Shader
import android.net.Uri
import android.os.Build
import android.view.MotionEvent
import android.view.View
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.produceState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.nekohasekai.sfa.database.Settings
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.runtime.snapshotFlow
import org.json.JSONObject
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.ByteArrayInputStream
import kotlin.math.roundToInt

/** The whole city's veil behind a see-through popup, where the page's own lines are hidden (CityCanvas). */
internal const val CITY_WALLPAPER_VEIL_ALPHA = 0.66f

/** The veil every page shares: the city shows nearly as painted, with shade only where text sits. */
internal const val CITY_WALLPAPER_LIVELY_VEIL = 0.1f

internal data class CityWallpaperChoice(val id: String, val city: String, val country: String, val title: String, val zone: String = "UTC", val code: String = "")

internal object CityWallpapers {
    private var cached: Pair<java.util.Locale, List<CityWallpaperChoice>>? = null

    fun choices(context: Context): List<CityWallpaperChoice> {
        val resources = context.resources
        val locale = androidx.core.os.ConfigurationCompat.getLocales(resources.configuration)[0] ?: java.util.Locale.getDefault()
        cached?.let { (language, entries) -> if (language == locale) return entries }
        val names = resources.getStringArray(io.nekohasekai.sfa.R.array.kone_city_labels)
            .associate { it.substringBefore('|') to it.substringAfter('|') }
        val countries = mutableMapOf<String, String>()
        val entries = runCatching {
            context.assets.open("wallpaper/places.tsv").bufferedReader().useLines { lines ->
                lines.map { line ->
                    val fields = line.split('\t')
                    val code = fields[3]
                    val country = countries.getOrPut(code) {
                        if (code.length == 2) java.util.Locale.Builder().setRegion(code).build().getDisplayCountry(locale) else ""
                    }
                    CityWallpaperChoice(fields[0], names[fields[1]] ?: fields[2], country.ifBlank { fields[4] },
                        fields[5], fields[6].ifBlank { "UTC" }, code)
                }.toList()
            }
        }.getOrNull() ?: return emptyList()
        cached = locale to entries
        return entries
    }

    /** The city on screen now. The cities take turns by themselves; there is nothing to set. */
    var selected by mutableStateOf(Settings.knineCityWallpaper)
        private set

    /** The city to show for a country ([code], ISO alpha-2): the first in the showcase, else any of its own. */
    fun sceneFor(context: Context, code: String?): String? {
        val wanted = code?.uppercase()?.takeIf { it.isNotBlank() } ?: return null
        val own = choices(context).filter { it.code == wanted }.map { it.id }
        return CityShowcase.order().firstOrNull { it in own } ?: own.firstOrNull()
    }

    /** Select a city and restart its normal rotation interval. */
    fun show(id: String, now: Long = System.currentTimeMillis()) {
        Settings.knineCityWallpaper = id
        Settings.knineCityWallpaperChangedAt = now
        selected = id
    }

    var painted by mutableStateOf<String?>(null)
    val visibleScene: String get() = painted ?: selected

    /** How many sheets are up over the home page; while any is, the city goes a little out of focus. */
    var sheets by androidx.compose.runtime.mutableIntStateOf(0)

    /** True while the dashboard shows: the city comes up bright there and steps back behind reading pages. */
    var lively by mutableStateOf(false)

    /** Rises with each change of routing mode; the city answers with a lighter sweep ([sweepBack] reverses it). */
    var sweeps by mutableStateOf(0)
        private set
    var sweepBack = false
        private set

    /** A sweep of light along the skyline: towards Global left to right, back towards Rule. */
    fun sweep(back: Boolean) {
        sweepBack = back
        sweeps += 1
    }

    /** True while KOne is connected: the city answers the connection with a sweep of light. */
    var connected by mutableStateOf(false)

    private var shownThisRun = false

    /**
     * Moves on to the next city each time KOne opens afresh, and after a break of half an hour,
     * so a return opens on another skyline: a US city, then one from elsewhere.
     */
    fun refresh(context: Context, now: Long = System.currentTimeMillis()) {
        val due = !shownThisRun || now - Settings.knineCityWallpaperChangedAt !in 0 until TURN_MS
        shownThisRun = true
        if (!due) return
        val known = choices(context).map { it.id }.toSet()
        val playlist = CityShowcase.order().filter { it in known }.ifEmpty { known.toList() }
        if (playlist.isEmpty()) return
        val next = playlist[(playlist.indexOf(selected) + 1).mod(playlist.size)]
        Settings.knineCityWallpaper = next
        Settings.knineCityWallpaperChangedAt = now
        selected = next
    }

    private const val TURN_MS = 30 * 60_000L
}

/** The order the cities take turns in, kept apart from settings so it can be checked on its own. */
internal object CityShowcase {
    // Busy skylines whose artwork has life of its own, alternating home and abroad.
    private val US = listOf(
        "original", "chicago-river", "las-vegas-strip", "san-francisco-bay", "los-angeles-griffith", "miami-biscayne-bay",
        "east-river", "seattle-elliott-bay", "washington-mall", "boston-harbour", "new-orleans-mississippi", "austin-lady-bird-lake",
        "san-diego-bay", "harbor", "philadelphia-schuylkill", "houston-buffalo-bayou", "dallas-trinity", "atlanta-midtown",
        "denver-civic-center", "honolulu-waikiki", "portland-willamette", "detroit-river", "minneapolis-mississippi",
        "pittsburgh-confluence", "st-louis-mississippi", "baltimore-inner-harbour", "salt-lake-capitol", "san-antonio-riverwalk",
        "savannah-river", "charleston-harbour",
    )
    private val WORLD = listOf(
        "tokyo-bay", "london-thames", "hong-kong-harbour", "paris-seine", "dubai-downtown", "singapore-marina", "sydney-harbour",
        "shanghai-huangpu", "seoul-han", "istanbul-bosphorus", "toronto-lake", "rio-bay", "mexico-city-reforma", "dubai-marina",
        "osaka-river", "bangkok-river", "kuala-lumpur-skyline", "berlin-spree", "amsterdam-canals", "barcelona-coast",
        "vancouver-harbour", "madrid-plaza", "italy-milan-duomo", "italy-rome-forum", "mumbai-harbour", "cairo-nile",
        "cape-town-waterfront", "melbourne-yarra", "montreal-old-port", "germany-frankfurt-main", "yokohama-minato-mirai",
        "shenzhen-bay", "ho-chi-minh-saigon", "jakarta-waterfront", "johannesburg-skyline", "abu-dhabi-corniche",
        "singapore-orchard", "netherlands-rotterdam-erasmus", "lisbon-tagus", "chongqing-rivers",
    )

    fun order(): List<String> = buildList {
        for (i in 0 until maxOf(US.size, WORLD.size)) {
            US.getOrNull(i)?.let(::add)
            WORLD.getOrNull(i)?.let(::add)
        }
    }
}

/** Only bundled wallpaper files can be read. The decorative view has no touch or native bridge. */
internal class WallpaperAssetClient(private val context: Context, private val ready: (WebView) -> Unit = {}) : WebViewClient() {
    override fun onPageFinished(view: WebView, url: String?) { ready(view) }
    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
        val uri = request?.url ?: return true
        return request.isForMainFrame || uri.scheme != "https" || uri.encodedAuthority != "appassets.androidplatform.net" ||
            uri.encodedPath != "/wallpaper/index.html"
    }
    @Deprecated("Legacy WebView navigation callback")
    override fun shouldOverrideUrlLoading(view: WebView?, url: String?) = true

    override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest): WebResourceResponse = resource(request.url)

    internal fun resource(uri: Uri): WebResourceResponse {
        val path = uri.path.orEmpty()
        val valid = uri.scheme == "https" && uri.host == "appassets.androidplatform.net" && uri.port == -1 &&
            uri.userInfo == null && path.startsWith("/wallpaper/") &&
            path.removePrefix("/wallpaper/").matches(Regex("[a-zA-Z0-9_./-]+")) &&
            path.split('/').none { it == ".." || it == "." }
        if (!valid) return denied()
        return try {
            val mime = when (path.substringAfterLast('.')) {
                "html" -> "text/html"
                "js" -> "application/javascript"
                "json" -> "application/json"
                "css" -> "text/css"
                "webp" -> "image/webp"
                else -> return denied()
            }
            WebResourceResponse(mime, if (mime.startsWith("image/")) null else "UTF-8", context.assets.open(path.removePrefix("/")))
        } catch (_: Exception) { denied() }
    }

    private fun denied() = WebResourceResponse("text/plain", "UTF-8", 403, "Forbidden", emptyMap(), ByteArrayInputStream(ByteArray(0)))
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun CityWallpaper(modifier: Modifier = Modifier, blur: () -> Float = { 0f }) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var resumed by remember(lifecycle) { mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
    val active = resumed && (LocalWallpaperOverlay.current?.opaqueWindows?.intValue ?: 0) == 0
    val activeNow by androidx.compose.runtime.rememberUpdatedState(active)
    var systemMotion by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        val scale = currentCoroutineContext()[MotionDurationScale]
        snapshotFlow { (scale?.scaleFactor ?: 1f) > 0f }.collectLatest { systemMotion = it }
    }
    DisposableEffect(lifecycle) {
        CityWallpapers.refresh(context)
        val observer = LifecycleEventObserver { _, event ->
            resumed = lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
            if (event == Lifecycle.Event.ON_RESUME) CityWallpapers.refresh(context)
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    val scene = CityWallpapers.selected
    // Let the native controls draw before WebView loads Chromium on the main thread.
    var startRenderer by remember(context) { mutableStateOf(false) }
    LaunchedEffect(context, active) {
        if (active && !startRenderer) {
            androidx.compose.runtime.withFrameNanos { }
            androidx.compose.runtime.withFrameNanos { }
            startRenderer = true
        }
    }
    var hostReady by remember(context) { mutableStateOf(false) }
    var livePicture by remember(context) { mutableStateOf(false) }
    val web = remember(context, startRenderer) {
        if (!startRenderer) return@remember null
        runCatching {
        object : WebView(context) {
            override fun onTouchEvent(event: MotionEvent?) = false
        }.apply {
            setBackgroundColor(android.graphics.Color.TRANSPARENT)
            isFocusable = false
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
            settings.apply {
                javaScriptEnabled = true
                allowFileAccess = false
                allowContentAccess = false
                domStorageEnabled = false
                databaseEnabled = false
                javaScriptCanOpenWindowsAutomatically = false
                setSupportMultipleWindows(false)
                mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
                blockNetworkLoads = true
                setGeolocationEnabled(false)
                mediaPlaybackRequiresUserGesture = true
            }
            webViewClient = WallpaperAssetClient(context) { hostReady = true }
        }
        }.getOrNull()
    }
    Box(modifier) {
        if (!livePicture) {
            val staticOnly = startRenderer && web == null
            val bitmap by produceState<android.graphics.Bitmap?>(null, scene, staticOnly) {
                val id = scene.takeIf { it.matches(Regex("[a-z0-9-]+")) } ?: "original"
                val night = CityInk.light(context, id)
                val time = if (night) "night" else "day"
                val image = withContext(Dispatchers.IO) {
                    runCatching {
                        context.assets.open("wallpaper/images/$id-$time.webp").use {
                            val options = android.graphics.BitmapFactory.Options().apply { inSampleSize = if (staticOnly) 1 else 2 }
                            android.graphics.BitmapFactory.decodeStream(it, null, options)
                        }
                    }.getOrNull()
                }
                if (image != null) {
                    value = image
                    if (staticOnly) {
                        CityLight.read(id, if (night) "0" else "1")
                        CityWallpapers.painted = id
                    }
                }
            }
            bitmap?.let { Image(it.asImageBitmap(), null, Modifier.matchParentSize(), contentScale = ContentScale.Crop) }
        }
        if (web != null) AndroidView(factory = { web }, modifier = Modifier.matchParentSize().graphicsLayer())
    }
    DisposableEffect(context) { onDispose { CityWallpapers.painted = null } }
    if (web == null) return
    LaunchedEffect(web) {
        web.loadUrl("https://appassets.androidplatform.net/wallpaper/viewer.html")
    }
    LaunchedEffect(web, hostReady, scene, systemMotion) {
        if (hostReady) web.evaluateJavascript("window.KOneCity?.select(${JSONObject.quote(scene)},$systemMotion)", null)
    }
    LaunchedEffect(web, hostReady, CityWallpapers.connected) {
        if (hostReady) web.evaluateJavascript("window.KOneCity?.connected(${CityWallpapers.connected})", null)
    }
    val sweepsOnEntry = remember(web) { CityWallpapers.sweeps }
    LaunchedEffect(web, CityWallpapers.sweeps) {
        if (CityWallpapers.sweeps != sweepsOnEntry) web.evaluateJavascript("window.KOneCity?.sweep(${CityWallpapers.sweepBack})", null)
    }
    LaunchedEffect(web, hostReady, active) {
        if (active) web.onResume()
        if (hostReady) web.evaluateJavascript("window.KOneCity?.active($activeNow)", null)
        if (!active) web.onPause()
    }
    LaunchedEffect(web, hostReady, scene, systemMotion, active) {
        if (!hostReady || !active) return@LaunchedEffect
        val query = "window.KOneCity?.daylight(${JSONObject.quote(scene)})"
        var attempts = 0
        while (true) {
            val value = suspendCancellableCoroutine<String?> { result ->
                web.evaluateJavascript(query) { if (result.isActive) result.resume(it) }
            }
            val ready = CityWallpapers.selected == scene && CityLight.read(scene, value)
            if (ready) {
                CityWallpapers.painted = scene
                livePicture = true
            }
            delay(if (ready) 60_000L else if (attempts++ < 40) 65L else 1000L)
        }
    }
    // The page's depth of field (rememberCityBlur), in whole pixels.
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        LaunchedEffect(web) {
            snapshotFlow { blur().roundToInt() }.collect { radius ->
                web.setRenderEffect(if (radius > 0) RenderEffect.createBlurEffect(radius.toFloat(), radius.toFloat(), Shader.TileMode.CLAMP) else null)
            }
        }
    }
    DisposableEffect(web) { onDispose { web.stopLoading(); web.onPause(); web.removeAllViews(); web.destroy() } }
}

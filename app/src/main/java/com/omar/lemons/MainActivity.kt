package com.omar.lemons

import android.annotation.SuppressLint
import android.app.Activity
import android.graphics.Color
import android.net.http.SslError
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.CookieManager
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView

class MainActivity : Activity() {

    private lateinit var root: FrameLayout
    private lateinit var webView: WebView
    private lateinit var loadingBox: LinearLayout
    private lateinit var progressBar: ProgressBar
    private lateinit var statusText: TextView
    private lateinit var errorBox: LinearLayout
    private lateinit var errorTitle: TextView
    private lateinit var errorDetail: TextView

    private val handler = Handler(Looper.getMainLooper())
    private val notes = ArrayList<String>()

    private var pageFinished = false
    private var failed = false

    private val gameUrl = "https://patch.gg/play/jakey/too-many-lemons"

    // A normal Chrome on Android user agent. The default WebView UA carries the
    // "; wv" marker and a "Version/4.0" token, which makes some sites serve a
    // reduced or broken page (or block it outright).
    private val chromeMobileUa =
        "Mozilla/5.0 (Linux; Android 13; K) AppleWebKit/537.36 (KHTML, like Gecko) " +
            "Chrome/126.0.0.0 Mobile Safari/537.36"

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }

        // Lets the page be inspected with chrome://inspect later.
        WebView.setWebContentsDebuggingEnabled(true)

        root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        setContentView(root)

        webView = buildWebView()
        root.addView(
            webView,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )

        loadingBox = buildLoadingBox()
        root.addView(loadingBox, centerParams())

        errorBox = buildErrorBox()
        root.addView(errorBox, centerParams())

        goFullscreen()
        loadGame()
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun buildWebView(): WebView {
        val wv = WebView(this)
        wv.setBackgroundColor(Color.BLACK)
        wv.isVerticalScrollBarEnabled = false
        wv.isHorizontalScrollBarEnabled = false

        val cm = CookieManager.getInstance()
        cm.setAcceptCookie(true)
        cm.setAcceptThirdPartyCookies(wv, true)

        wv.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            mediaPlaybackRequiresUserGesture = false
            mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
            loadsImagesAutomatically = true
            blockNetworkImage = false
            useWideViewPort = true
            loadWithOverviewMode = true
            setSupportZoom(false)
            builtInZoomControls = false
            displayZoomControls = false
            allowFileAccess = true
            allowContentAccess = true
            javaScriptCanOpenWindowsAutomatically = true
            setSupportMultipleWindows(false)
            cacheMode = WebSettings.LOAD_DEFAULT
            userAgentString = chromeMobileUa
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                forceDark = WebSettings.FORCE_DARK_OFF
            }
        }

        wv.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView, newProgress: Int) {
                progressBar.progress = newProgress
            }

            override fun onConsoleMessage(
                consoleMessage: android.webkit.ConsoleMessage
            ): Boolean {
                note("console ${consoleMessage.messageLevel()}: ${consoleMessage.message()}")
                return true
            }
        }

        wv.webViewClient = object : WebViewClient() {
            override fun onPageStarted(view: WebView, url: String?, favicon: android.graphics.Bitmap?) {
                pageFinished = false
                failed = false
                showLoading()
            }

            override fun onPageFinished(view: WebView, url: String?) {
                pageFinished = true
                if (!failed) {
                    hideLoading()
                    // The page can "finish" with nothing drawn (a JS error, a
                    // blocked embed). Look at the real DOM a moment later.
                    handler.postDelayed({ checkPageActuallyRendered(view) }, 4000)
                }
            }

            override fun onReceivedError(
                view: WebView,
                request: WebResourceRequest,
                error: WebResourceError
            ) {
                if (!request.isForMainFrame) return
                failed = true
                val desc = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    error.description?.toString().orEmpty()
                } else {
                    ""
                }
                val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    error.errorCode
                } else {
                    -1
                }
                showFailure("Page failed to load", "${request.url}\nerror $code: $desc")
            }

            override fun onReceivedHttpError(
                view: WebView,
                request: WebResourceRequest,
                errorResponse: WebResourceResponse
            ) {
                if (!request.isForMainFrame) return
                failed = true
                showFailure(
                    "Page returned an error",
                    "${request.url}\nHTTP ${errorResponse.statusCode} ${errorResponse.reasonPhrase}"
                )
            }

            override fun onReceivedSslError(
                view: WebView,
                handlerObj: SslErrorHandler,
                error: SslError
            ) {
                failed = true
                showFailure("Certificate problem", "${error.url}\n${error.primaryError}")
                handlerObj.cancel()
            }

            override fun shouldOverrideUrlLoading(
                view: WebView,
                request: WebResourceRequest
            ): Boolean {
                // Keep every navigation inside the app.
                return false
            }
        }

        return wv
    }

    private fun centerParams(): FrameLayout.LayoutParams =
        FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { gravity = Gravity.CENTER }

    private fun buildLoadingBox(): LinearLayout {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(48, 48, 48, 48)
            visibility = View.GONE
        }
        progressBar = ProgressBar(this).apply {
            isIndeterminate = true
            max = 100
        }
        statusText = TextView(this).apply {
            text = "Loading Too Many Lemons..."
            setTextColor(Color.parseColor("#CCCCCC"))
            textSize = 15f
            gravity = Gravity.CENTER
            setPadding(0, 32, 0, 0)
        }
        box.addView(progressBar, LinearLayout.LayoutParams(96, 96))
        box.addView(statusText)
        return box
    }

    private fun buildErrorBox(): LinearLayout {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#10131A"))
            setPadding(48, 48, 48, 48)
            visibility = View.GONE
        }
        errorTitle = TextView(this).apply {
            text = "The game did not load"
            setTextColor(Color.WHITE)
            textSize = 20f
            gravity = Gravity.CENTER
        }
        errorDetail = TextView(this).apply {
            setTextColor(Color.parseColor("#A9B0BD"))
            textSize = 12f
            gravity = Gravity.START
            setPadding(0, 24, 0, 32)
            setTextIsSelectable(true)
        }
        val retry = Button(this).apply {
            text = "Try again"
            setOnClickListener { retry() }
        }
        box.addView(errorTitle)
        box.addView(errorDetail)
        box.addView(retry, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { gravity = Gravity.CENTER_HORIZONTAL })
        return box
    }

    private fun note(line: String) {
        val clean = line.replace("\n", " ").take(300)
        notes.add(clean)
        while (notes.size > 8) notes.removeAt(0)
    }

    private fun showLoading() {
        loadingBox.visibility = View.VISIBLE
        errorBox.visibility = View.GONE
        statusText.text = "Loading Too Many Lemons..."
    }

    private fun hideLoading() {
        loadingBox.visibility = View.GONE
    }

    private fun showFailure(title: String, detail: String) {
        note("$title: $detail")
        hideLoading()
        pageFinished = true
        errorTitle.text = title
        errorDetail.text = buildDetail(detail)
        errorBox.visibility = View.VISIBLE
    }

    private fun buildDetail(detail: String): String {
        val sb = StringBuilder()
        sb.append(detail)
        sb.append("\n\nURL: ").append(gameUrl)
        sb.append("\nWebView: ").append(webViewPackageLabel())
        sb.append("\nAndroid: ").append(Build.VERSION.RELEASE)
        if (notes.isNotEmpty()) {
            sb.append("\n\nLast messages:")
            for (n in notes) sb.append("\n- ").append(n)
        }
        return sb.toString()
    }

    private fun webViewPackageLabel(): String {
        return try {
            val p = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WebView.getCurrentWebViewPackage()
            } else {
                null
            }
            if (p == null) "unknown" else "${p.packageName} ${p.versionName}"
        } catch (t: Throwable) {
            "unknown"
        }
    }

    /**
     * Called a few seconds after the page reports it finished. If the document
     * has no visible content and no canvas, say so on screen instead of leaving
     * the user with a black screen.
     */
    private fun checkPageActuallyRendered(view: WebView) {
        if (failed) return
        val js = """
            (function() {
              try {
                var c = document.getElementsByTagName('canvas').length;
                var f = document.getElementsByTagName('iframe').length;
                var t = (document.body && document.body.innerText ? document.body.innerText : '').trim();
                return JSON.stringify({c: c, f: f, t: t.length, u: location.href});
              } catch (e) { return 'error:' + e; }
            })()
        """.trimIndent()
        view.evaluateJavascript(js) { raw ->
            if (failed) return@evaluateJavascript
            val result = raw ?: ""
            note("dom check: $result")
            val blank = result.contains("\"c\":0") && result.contains("\"f\":0") &&
                result.contains("\"t\":0")
            if (blank) {
                showFailure(
                    "The page loaded but stayed blank",
                    "Nothing was drawn in the WebView (no canvas, no text)."
                )
            }
        }
    }

    private fun loadGame() {
        // Drop callbacks from an earlier load so a stale timeout or blank-page
        // check cannot fire over the load that is starting now.
        handler.removeCallbacksAndMessages(null)
        pageFinished = false
        failed = false
        notes.clear()
        showLoading()
        webView.loadUrl(gameUrl)
        handler.postDelayed({
            if (!pageFinished && !failed) {
                showFailure(
                    "Timed out loading the page",
                    "No response after 25 seconds."
                )
            }
        }, 25000)
    }

    private fun retry() {
        errorBox.visibility = View.GONE
        webView.clearCache(true)
        loadGame()
    }

    private fun goFullscreen() {
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_FULLSCREEN
                or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            )
    }

    @Deprecated("Handled manually so back navigates inside the WebView first")
    override fun onBackPressed() {
        if (errorBox.visibility != View.VISIBLE && webView.canGoBack()) {
            webView.goBack()
        } else {
            @Suppress("DEPRECATION")
            super.onBackPressed()
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) goFullscreen()
    }

    override fun onPause() {
        webView.onPause()
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        webView.onResume()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        webView.destroy()
        super.onDestroy()
    }
}

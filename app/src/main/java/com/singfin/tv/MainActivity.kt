package com.singfin.tv

import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

/** Shows the karaoke server's /tv page full screen, with a setup screen for its address. */
class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("settings", MODE_PRIVATE) }
    private val handler = Handler(Looper.getMainLooper())
    private val retry = Runnable { load() }

    private lateinit var webHolder: FrameLayout
    private lateinit var status: TextView
    private lateinit var setup: View
    private lateinit var address: EditText
    private lateinit var keypad: LinearLayout
    private lateinit var message: TextView
    private lateinit var connect: Button
    private lateinit var saveAnyway: Button
    private lateinit var cancel: Button

    private var web: WebView? = null
    private var loadFailed = false
    private var menu: AlertDialog? = null
    private var started = false
    private var pausedByLeaving = false
    private var checkId = 0 // ignores answers from a check that was cancelled

    private var server: String?
        get() = prefs.getString("server", null)
        set(value) = prefs.edit().putString("server", value).apply()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContentView(R.layout.main)
        webHolder = findViewById(R.id.web_holder)
        status = findViewById(R.id.status)
        setup = findViewById(R.id.setup)
        address = findViewById(R.id.address)
        keypad = findViewById(R.id.keypad)
        message = findViewById(R.id.message)
        connect = findViewById(R.id.connect)
        saveAnyway = findViewById(R.id.save_anyway)
        cancel = findViewById(R.id.cancel)

        buildKeypad()
        connect.setOnClickListener { checkAddress() }
        saveAnyway.setOnClickListener { ServerAddress.parse(address.text.toString())?.let(::useServer) }
        cancel.setOnClickListener { closeSetup() }
        address.setOnClickListener {
            address.isFocusableInTouchMode = true
            address.requestFocus()
            getSystemService(InputMethodManager::class.java).showSoftInput(address, 0)
        }
        address.setOnEditorActionListener { _, action, _ ->
            if (action == EditorInfo.IME_ACTION_DONE) checkAddress()
            false
        }

        if (server == null) showSetup() else load()
    }

    // --- Setup screen ---

    private fun showSetup() {
        handler.removeCallbacks(retry)
        web?.onPause()
        address.setText(server?.removePrefix("http://") ?: "")
        address.setSelection(address.text.length)
        val version = webViewVersion()
        message.text = if (version in 1 until MIN_WEBVIEW) getString(R.string.old_webview, version) else ""
        saveAnyway.visibility = View.GONE
        connect.isEnabled = true
        cancel.visibility = if (server == null) View.GONE else View.VISIBLE
        setup.visibility = View.VISIBLE
        // After a touch, Android would give the text box the focus; keep it for the keypad
        address.clearFocus()
        address.isFocusableInTouchMode = false
        keypad.getChildAt(0).requestFocus()
    }

    private fun buildKeypad() {
        // 12 keys plus a double-width Delete, inside the 32dp margins of a small screen
        val screen = resources.displayMetrics
        val size = minOf(48 * screen.density, (screen.widthPixels - 64 * screen.density) / 14).toInt()
        fun key(label: String, width: Int, onPress: () -> Unit) {
            val button = Button(this)
            button.text = label
            button.textSize = 18f
            button.minWidth = 0
            button.minimumWidth = 0
            button.setPadding(0, 0, 0, 0)
            button.setOnClickListener { onPress() }
            keypad.addView(button, width, size)
        }
        "1234567890.:".forEach { char ->
            key(char.toString(), size) { address.append(char.toString()) }
        }
        keypad.getChildAt(0).isFocusedByDefault = true
        key(getString(R.string.delete), size * 2) {
            address.text.let { if (it.isNotEmpty()) it.delete(it.length - 1, it.length) }
        }
    }

    private fun closeSetup() {
        checkId++
        hideKeyboard()
        setup.visibility = View.GONE
        web?.onResume()
        if (web == null || loadFailed) load() else web?.requestFocus()
    }

    private fun checkAddress() {
        val base = ServerAddress.parse(address.text.toString())
        saveAnyway.visibility = View.GONE
        if (base == null) {
            message.setText(R.string.invalid_address)
            return
        }
        hideKeyboard()
        message.text = getString(R.string.checking, base)
        connect.isEnabled = false
        val id = ++checkId
        thread {
            val found = isKaraokeServer(base)
            runOnUiThread {
                if (id != checkId || isDestroyed) return@runOnUiThread
                connect.isEnabled = true
                if (found) {
                    useServer(base)
                } else {
                    message.text = getString(R.string.check_failed, base)
                    saveAnyway.visibility = View.VISIBLE
                    connect.requestFocus()
                }
            }
        }
    }

    private fun isKaraokeServer(base: String): Boolean = runCatching {
        val connection = URL("$base/api/config").openConnection() as HttpURLConnection
        connection.connectTimeout = 6000
        connection.readTimeout = 6000
        try {
            connection.responseCode == 200 &&
                connection.inputStream.bufferedReader().use { it.readText() }.contains("nextSongDuration")
        } finally {
            connection.disconnect()
        }
    }.getOrDefault(false)

    private fun useServer(base: String) {
        checkId++
        server = base
        hideKeyboard()
        setup.visibility = View.GONE
        load()
    }

    private fun hideKeyboard() {
        getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow(address.windowToken, 0)
    }

    // --- Karaoke page ---

    private fun load() {
        val base = server ?: return showSetup()
        handler.removeCallbacks(retry)
        if (!loadFailed) showStatus(getString(R.string.loading, base))
        loadFailed = false
        val view = web ?: createWebView().also {
            web = it
            webHolder.addView(it)
        }
        view.onResume()
        view.loadUrl("$base/tv")
    }

    private fun onLoadFailed() {
        loadFailed = true
        showStatus(getString(R.string.unreachable, server))
        handler.removeCallbacks(retry)
        if (setup.visibility != View.VISIBLE) handler.postDelayed(retry, RETRY_MS)
    }

    private fun showStatus(text: String) {
        status.text = text
        status.visibility = View.VISIBLE
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createWebView() = WebView(this).apply {
        setBackgroundColor(android.graphics.Color.BLACK)
        isVerticalScrollBarEnabled = false
        isHorizontalScrollBarEnabled = false
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.mediaPlaybackRequiresUserGesture = false // songs start from the queue, not a tap
        settings.useWideViewPort = true
        settings.loadWithOverviewMode = true
        settings.textZoom = 100
        webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) =
                request.url.host != Uri.parse(server).host

            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                if (request.isForMainFrame) onLoadFailed()
            }

            override fun onReceivedHttpError(view: WebView, request: WebResourceRequest, response: WebResourceResponse) {
                if (request.isForMainFrame) onLoadFailed()
            }

            override fun onPageFinished(view: WebView, url: String) {
                if (loadFailed) return
                view.evaluateJavascript(FIT_PAGE, null)
                status.visibility = View.GONE
                if (setup.visibility != View.VISIBLE) view.requestFocus()
            }

            // Happens on devices short of memory; without this the whole app would crash
            override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                webHolder.removeView(view)
                view.destroy()
                web = null
                onLoadFailed()
                return true
            }
        }
    }

    /** The TV page is controlled by keyboard shortcuts, so send it one. */
    private fun pressPageKey(key: String) {
        web?.evaluateJavascript(
            "window.dispatchEvent(new KeyboardEvent('keydown',{key:'$key',bubbles:true,cancelable:true}))", null
        )
    }

    /** Runs [action] if the page currently is, or isn't, playing a song. */
    private fun whenPlaying(playing: Boolean, action: () -> Unit) {
        web?.evaluateJavascript(
            "[...document.querySelectorAll('audio,video')].some(m => !m.paused)"
        ) { if (it == playing.toString()) action() }
    }

    private fun webViewVersion(): Int =
        WebView.getCurrentWebViewPackage()?.versionName?.substringBefore('.')?.toIntOrNull() ?: 0

    // --- Remote control ---

    private fun showMenu() {
        if (menu?.isShowing == true) return
        val items = listOf<Pair<Int, () -> Unit>>(
            R.string.menu_play to { pressPageKey(" ") },
            R.string.menu_skip to { pressPageKey("s") },
            R.string.menu_queue to { pressPageKey("q") },
            R.string.menu_reload to { load() },
            R.string.menu_address to { showSetup() },
            R.string.menu_exit to { finishAndRemoveTask() },
        )
        menu = AlertDialog.Builder(this)
            .setTitle(R.string.app_name)
            .setItems(items.map { getString(it.first) }.toTypedArray()) { _, which -> items[which].second() }
            .setOnDismissListener { goFullScreen() }
            .show()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (setup.visibility == View.VISIBLE) return super.dispatchKeyEvent(event)
        val action: () -> Unit = when (event.keyCode) {
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER,
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_MEDIA_PLAY, KeyEvent.KEYCODE_MEDIA_PAUSE,
            -> ({ pressPageKey(" ") })
            KeyEvent.KEYCODE_MEDIA_NEXT -> ({ pressPageKey("s") })
            KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_SETTINGS -> ({ showMenu() })
            else -> return super.dispatchKeyEvent(event)
        }
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) action()
        return true
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        when {
            setup.visibility != View.VISIBLE -> showMenu()
            server != null -> closeSetup()
            else -> finish()
        }
    }

    // --- Lifecycle ---

    @Suppress("DEPRECATION") // the replacement needs Android 11
    private fun goFullScreen() {
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
            View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
            View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) goFullScreen()
    }

    override fun onStart() {
        super.onStart()
        started = true
        if (setup.visibility == View.VISIBLE) return
        web?.onResume()
        if (loadFailed) load()
        else whenPlaying(false) {
            if (pausedByLeaving) pressPageKey(" ")
            pausedByLeaving = false
        }
    }

    override fun onStop() {
        started = false
        handler.removeCallbacks(retry)
        // Pause the song when leaving the app, otherwise it keeps playing unseen. This uses the
        // page's own pause: the server restarts a song that is only paused in the player.
        val view = web
        whenPlaying(true) {
            pausedByLeaving = true
            pressPageKey(" ")
        }
        view?.evaluateJavascript("0") { if (!started) view.onPause() }
        super.onStop()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        menu?.dismiss()
        web?.let { webHolder.removeView(it); it.destroy() }
        web = null
        super.onDestroy()
    }

    private companion object {
        // Projectors often report a small logical screen, which crowds the page. Always lay it
        // out as a 1280-wide display and let the WebView scale that to the real one.
        const val FIT_PAGE =
            "(document.querySelector('meta[name=viewport]')||document.head.appendChild(" +
                "Object.assign(document.createElement('meta'),{name:'viewport'}))).content='width=1280';" +
                // The page's status badges cover its QR code; move them to an empty corner
                "document.head.appendChild(Object.assign(document.createElement('style'),{textContent:" +
                "'div:has(> [data-testid=connection-status]){position:fixed;top:auto;bottom:1rem}'}))"
        const val RETRY_MS = 5000L
        const val MIN_WEBVIEW = 111 // Tailwind 4, which styles the TV page, needs this
    }
}

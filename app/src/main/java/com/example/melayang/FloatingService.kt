package com.example.melayang

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import kotlin.math.abs

/**
 * Service yang menampilkan bubble mengambang, menu cepat, dan browser mengambang
 * di atas aplikasi lain (butuh izin "Tampil di atas aplikasi lain").
 */
class FloatingService : Service() {

    private lateinit var wm: WindowManager
    private var bubble: View? = null
    private lateinit var bubbleLp: WindowManager.LayoutParams
    private var panel: View? = null
    private var browserView: View? = null
    private var webView: WebView? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        running = true
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        startAsForeground()
        if (!Settings.canDrawOverlays(this)) {
            toast("Izin tampil di atas aplikasi lain belum diberikan")
            stopSelf()
            return
        }
        showBubble()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onDestroy() {
        running = false
        closePanel()
        closeBrowser()
        bubble?.let { runCatching { wm.removeView(it) } }
        bubble = null
        super.onDestroy()
    }

    // ---------------------------------------------------------------- notifikasi

    private fun startAsForeground() {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Melayang", NotificationManager.IMPORTANCE_LOW)
        )
        val stopIntent = PendingIntent.getService(
            this, 0,
            Intent(this, FloatingService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopAction = Notification.Action.Builder(
            Icon.createWithResource(this, R.drawable.ic_launcher), "Matikan", stopIntent
        ).build()
        val notification = Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("Melayang aktif")
            .setContentText("Ketuk bubble untuk membuka menu")
            .setSmallIcon(R.drawable.ic_launcher)
            .setOngoing(true)
            .addAction(stopAction)
            .build()

        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }

    // ---------------------------------------------------------------- bubble

    private fun showBubble() {
        val size = dp(BUBBLE_DP)
        val view = TextView(this).apply {
            text = "M"
            gravity = Gravity.CENTER
            textSize = 20f
            setTextColor(Color.WHITE)
            setTypeface(typeface, Typeface.BOLD)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(0xFF3D5AFE.toInt())
            }
            elevation = dp(6).toFloat()
        }
        bubbleLp = params(size, size, focusable = false).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(8)
            y = dp(200)
        }

        val slop = dp(6)
        view.setOnTouchListener(object : View.OnTouchListener {
            private var startX = 0
            private var startY = 0
            private var touchX = 0f
            private var touchY = 0f
            private var moved = false

            override fun onTouch(v: View, e: MotionEvent): Boolean {
                when (e.action) {
                    MotionEvent.ACTION_DOWN -> {
                        startX = bubbleLp.x
                        startY = bubbleLp.y
                        touchX = e.rawX
                        touchY = e.rawY
                        moved = false
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = (e.rawX - touchX).toInt()
                        val dy = (e.rawY - touchY).toInt()
                        if (abs(dx) > slop || abs(dy) > slop) moved = true
                        if (moved) {
                            bubbleLp.x = startX + dx
                            bubbleLp.y = startY + dy
                            wm.updateViewLayout(v, bubbleLp)
                            closePanel()
                        }
                    }
                    MotionEvent.ACTION_UP -> if (!moved) togglePanel()
                }
                return true
            }
        })

        wm.addView(view, bubbleLp)
        bubble = view
    }

    // ---------------------------------------------------------------- menu cepat

    private fun togglePanel() {
        if (panel != null) closePanel() else showPanel()
    }

    private fun closePanel() {
        panel?.let { runCatching { wm.removeView(it) } }
        panel = null
    }

    private fun showPanel() {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(6), dp(6), dp(6), dp(6))
            background = rounded(Color.WHITE, 14)
            elevation = dp(8).toFloat()
        }

        fun item(label: String, onClick: () -> Unit) {
            box.addView(TextView(this).apply {
                text = label
                textSize = 15f
                setTextColor(0xFF1B1B1F.toInt())
                setPadding(dp(14), dp(10), dp(14), dp(10))
                setOnClickListener {
                    closePanel()
                    onClick()
                }
            })
        }

        item("🌐  Browser") { openBrowser(HOME_URL) }
        item("🔤  Terjemah") { openBrowser(TRANSLATE_URL) }
        ShortcutStore.load(this).forEach { s ->
            item("⭐  ${s.name}") { launchTarget(s.target) }
        }
        item("✕  Matikan Melayang") { stopSelf() }

        val lp = params(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            focusable = false
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = bubbleLp.x
            y = bubbleLp.y + dp(BUBBLE_DP + 8)
        }
        wm.addView(box, lp)
        panel = box
    }

    // ---------------------------------------------------------------- browser mengambang

    private fun openBrowser(url: String) {
        if (browserView != null) {
            webView?.loadUrl(normalizeUrl(url))
            return
        }

        val urlField = EditText(this).apply {
            setSingleLine()
            setText(url)
            textSize = 13f
            imeOptions = EditorInfo.IME_ACTION_GO
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val web = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView, url: String) {
                    urlField.setText(url)
                }
            }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
            )
        }

        fun go() {
            web.loadUrl(normalizeUrl(urlField.text.toString()))
        }
        urlField.setOnEditorActionListener { _, _, _ ->
            go()
            true
        }

        fun button(label: String, onClick: () -> Unit) = TextView(this).apply {
            text = label
            textSize = 16f
            setPadding(dp(10), dp(8), dp(10), dp(8))
            setOnClickListener { onClick() }
        }

        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(button("◀") { if (web.canGoBack()) web.goBack() })
            addView(urlField)
            addView(button("Go") { go() })
            addView(button("✕") { closeBrowser() })
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(Color.WHITE, 12)
            setPadding(dp(4), dp(4), dp(4), dp(4))
            elevation = dp(10).toFloat()
            addView(bar)
            addView(web)
        }

        val dm = resources.displayMetrics
        val lp = params(
            (dm.widthPixels * 0.94).toInt(),
            (dm.heightPixels * 0.6).toInt(),
            focusable = true
        ).apply {
            gravity = Gravity.CENTER
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN
        }
        wm.addView(root, lp)
        browserView = root
        webView = web
        web.loadUrl(normalizeUrl(url))
    }

    private fun closeBrowser() {
        browserView?.let { runCatching { wm.removeView(it) } }
        webView?.destroy()
        browserView = null
        webView = null
    }

    private fun normalizeUrl(input: String): String {
        val t = input.trim()
        return when {
            t.isEmpty() -> HOME_URL
            t.startsWith("http://") || t.startsWith("https://") -> t
            !t.contains(' ') && t.contains('.') -> "https://$t"
            else -> "https://www.google.com/search?q=" + Uri.encode(t)
        }
    }

    // ---------------------------------------------------------------- pintasan

    private fun launchTarget(target: String) {
        val intent = if (target.startsWith("http://") || target.startsWith("https://")) {
            Intent(Intent.ACTION_VIEW, Uri.parse(target))
        } else {
            packageManager.getLaunchIntentForPackage(target)
        }
        if (intent == null) {
            toast("Aplikasi tidak ditemukan: $target")
            return
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { startActivity(intent) }.onFailure { toast("Gagal membuka: $target") }
    }

    // ---------------------------------------------------------------- helper

    private fun params(w: Int, h: Int, focusable: Boolean) = WindowManager.LayoutParams(
        w, h,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        (if (focusable) 0 else WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE) or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
        PixelFormat.TRANSLUCENT
    )

    private fun rounded(color: Int, radiusDp: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radiusDp).toFloat()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()

    companion object {
        const val ACTION_STOP = "com.example.melayang.STOP"
        private const val CHANNEL_ID = "melayang"
        private const val NOTIF_ID = 1
        private const val BUBBLE_DP = 52
        private const val HOME_URL = "https://www.google.com"
        private const val TRANSLATE_URL = "https://translate.google.com/?sl=auto&tl=id&op=translate"

        @Volatile
        var running = false
    }
}

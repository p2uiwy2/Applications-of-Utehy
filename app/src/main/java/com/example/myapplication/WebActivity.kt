package com.example.myapplication

import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONArray
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class WebActivity : AppCompatActivity() {
    private lateinit var webView: WebView
    private var mode: String = "lichhoc"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        mode = intent.getStringExtra("mode") ?: "lichhoc"
        title = intent.getStringExtra("title")

        val isDark = getSharedPreferences("app", MODE_PRIVATE).getBoolean("dark_mode", false)
        window.statusBarColor = AttioTheme.bg(isDark)
        window.navigationBarColor = AttioTheme.bg(isDark)

        webView = WebView(this)
        val root = FrameLayout(this)
        root.fitsSystemWindows = true
        root.setBackgroundColor(AttioTheme.bg(isDark))
        root.addView(webView)

        if (intent.getBooleanExtra("extract", false)) {
            val btn = Button(this).apply {
                text = "Trích xuất & Lưu"
                isAllCaps = false
                setTextColor(AttioTheme.logoInk(isDark))
                background = AttioTheme.pillDrawable(this@WebActivity, AttioTheme.logoBg(isDark), radiusDp = 24)
                val padH = AttioTheme.dp(this@WebActivity, 18)
                val padV = AttioTheme.dp(this@WebActivity, 10)
                setPadding(padH, padV, padH, padV)
                setOnClickListener { extract() }
            }
            val lp = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM or Gravity.END
            )
            val m = AttioTheme.dp(this, 18)
            lp.setMargins(0, 0, m, m)
            root.addView(btn, lp)
        }
        setContentView(root)

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            useWideViewPort = true
            loadWithOverviewMode = true
            setSupportZoom(true)
            builtInZoomControls = true
            displayZoomControls = false
        }

        val cm = CookieManager.getInstance()
        cm.setAcceptCookie(true)
        cm.setAcceptThirdPartyCookies(webView, true)

        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                CookieManager.getInstance().flush()
            }
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (webView.canGoBack()) webView.goBack() else finish()
            }
        })

        webView.loadUrl(intent.getStringExtra("url") ?: "")
    }

    private fun extract() {
        val js = if (mode == "lichthi") TableActivity.JS_EXTRACT_EXAM else TableActivity.JS_EXTRACT
        val label = if (mode == "lichthi") "lịch thi" else "thời khóa biểu"

        webView.evaluateJavascript(js) { result ->
            val raw = result ?: "[]"
            val arr = try {
                JSONArray(raw)
            } catch (e: Exception) {
                JSONArray()
            }

            if (arr.length() > 0) {
                val now = System.currentTimeMillis()
                val timeStr = SimpleDateFormat("HH:mm dd/MM/yyyy", Locale.getDefault()).format(Date(now))
                getSharedPreferences("app", MODE_PRIVATE).edit()
                    .putString("${mode}_json", raw)
                    .putString("${mode}_time", timeStr)
                    .putLong("${mode}_ts", now)
                    .apply()
                Toast.makeText(this, "Đã lưu $label!", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, "Không tìm thấy bảng $label để lưu", Toast.LENGTH_SHORT).show()
            }

            val i = Intent(this, TableActivity::class.java)
            i.putExtra("mode", mode)
            i.putExtra("data", raw)
            startActivity(i)
            finish()
        }
    }

    override fun onPause() {
        super.onPause()
        CookieManager.getInstance().flush()
    }
}
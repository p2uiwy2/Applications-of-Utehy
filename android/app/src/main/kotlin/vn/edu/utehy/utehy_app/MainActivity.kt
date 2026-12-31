package vn.edu.utehy.utehy_app

import android.webkit.CookieManager
import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.MethodChannel

class MainActivity : FlutterActivity() {
    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)
        MethodChannel(
            flutterEngine.dartExecutor.binaryMessenger,
            "vn.edu.utehy.utehy_app/cookies"
        ).setMethodCallHandler { call, result ->
            when (call.method) {
                "getCookies" -> {
                    val url = call.argument<String>("url") ?: ""
                    val cm = CookieManager.getInstance()
                    cm.flush()
                    val cookies = if (url.isNotEmpty()) cm.getCookie(url) ?: "" else ""
                    result.success(cookies)
                }
                else -> result.notImplemented()
            }
        }
    }
}

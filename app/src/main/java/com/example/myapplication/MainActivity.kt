package com.example.myapplication

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.app.Dialog
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.net.http.SslError
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.text.TextUtils
import android.util.Base64
import android.view.Gravity
import android.view.View
import android.view.ViewAnimationUtils
import android.view.Window
import android.view.animation.AccelerateDecelerateInterpolator
import android.webkit.CookieManager
import android.webkit.SslErrorHandler
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.hypot

class MainActivity : AppCompatActivity() {

    private val SIX_HOURS_MS = 6L * 60L * 60L * 1000L
    private val base = "https://qldaotao.utehy.edu.vn"
    private val loginUrl = "$base/DangNhap/Login"
    private val lichHocUrl = "$base/TraCuuLichHoc/Index"
    private val lichThiUrl = "$base/TraCuuLichThi/Index"
    private val diemUrl = "$base/TraCuuDiem/Index"

    private val match = LinearLayout.LayoutParams.MATCH_PARENT
    private val wrap = LinearLayout.LayoutParams.WRAP_CONTENT

    private var isDark = false
    private val blue = Color.parseColor("#1877F2")
    private val orange = Color.parseColor("#E65100")
    private val teal = Color.parseColor("#00897B")
    private val redAccent = Color.parseColor("#D32F2F")

    private fun cSurface() = if (isDark) Color.parseColor("#242526") else Color.WHITE
    private fun cBg() = if (isDark) Color.parseColor("#18191A") else Color.parseColor("#F0F2F5")
    private fun cInk() = if (isDark) Color.parseColor("#E4E6EB") else Color.parseColor("#050505")
    private fun cGray() = if (isDark) Color.parseColor("#B0B3B8") else Color.parseColor("#65676B")
    private fun cChipOff() = if (isDark) Color.parseColor("#3A3B3C") else Color.parseColor("#E4E6EB")
    private fun cDivider() = if (isDark) Color.parseColor("#3E4042") else Color.parseColor("#DADDE1")

    private val categories = listOf("Tin mới" to 5, "Thông báo" to 2, "Văn bản" to 1)
    private var currentTab = 0
    private var currentCat = 0
    private var loadToken = 0
    private var lastFeedResult: String? = null
    private var isSyncingAll = false
    private var isAnimatingTheme = false

    private var selectedWeekIndex = 0
    private var selectedDayFilter = "ALL"

    private var isScoreUnlocked = false

    private lateinit var rootFrame: FrameLayout
    private lateinit var revealOverlay: ImageView
    private lateinit var rootView: LinearLayout
    private lateinit var topHeader: LinearLayout
    private lateinit var btnTheme: TextView
    private lateinit var tabBar: LinearLayout
    private lateinit var headerDivider: View
    private lateinit var contentHost: FrameLayout

    private val tabLabels = mutableListOf<TextView>()
    private val tabIndicators = mutableListOf<View>()

    private lateinit var homeView: LinearLayout
    private lateinit var feedBox: LinearLayout
    private val chipViews = mutableListOf<TextView>()

    private lateinit var lichHocView: FrameLayout
    private lateinit var lhIsland: TextView
    private lateinit var lhListBox: LinearLayout

    private lateinit var lichThiView: FrameLayout
    private lateinit var ltIsland: TextView
    private lateinit var ltListBox: LinearLayout

    private lateinit var diemView: FrameLayout
    private lateinit var diemIsland: TextView
    private lateinit var diemListBox: LinearLayout

    private lateinit var fabRefresh: TextView

    private val jsNews = """
        (function() {
            var out = [], seen = {};
            document.querySelectorAll('a[href*="/Common/ChiTietTin/"]').forEach(function(a) {
                var title = (a.textContent || '').trim().replace(/\s+/g, ' ');
                if (!title || seen[a.href]) return;
                seen[a.href] = 1;
                var date = '', box = a;
                for (var i = 0; i < 4 && box; i++) {
                    var m = (box.textContent || '').match(/\d{1,2}\/\s*\d{1,2}\/\s*\d{4}/);
                    if (m) { date = m[0].replace(/\s+/g, ''); break; }
                    box = box.parentElement;
                }
                out.push({ title: title, url: a.href, date: date });
            });
            return out;
        })();
    """.trimIndent()

    override fun onCreate(savedInstanceState: Bundle?) {
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
        super.onCreate(savedInstanceState)

        isDark = getSharedPreferences("app", MODE_PRIVATE).getBoolean("dark_mode", false)

        buildLayout()
        applyTheme(reloadFeed = true)
        showTab(0)
        selectCategory(0)
        renderSchedule("lichhoc")
        renderSchedule("lichthi")
        renderScores()

        val (u, p) = getSavedCredentials()
        if (u.isEmpty() || p.isEmpty()) {
            askCredentials(firstRun = true)
        } else {
            checkAutoSync()
        }

        checkAppUpdate(manual = false)
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun saveCredentials(user: String, pass: String) {
        val encUser = Base64.encodeToString(user.toByteArray(), Base64.NO_WRAP)
        val encPass = Base64.encodeToString(pass.toByteArray(), Base64.NO_WRAP)
        getSharedPreferences("auth_store", MODE_PRIVATE).edit()
            .putString("u", encUser)
            .putString("p", encPass)
            .apply()
    }

    private fun getSavedCredentials(): Pair<String, String> {
        val sp = getSharedPreferences("auth_store", MODE_PRIVATE)
        val uRaw = sp.getString("u", "") ?: ""
        val pRaw = sp.getString("p", "") ?: ""
        return try {
            val u = if (uRaw.isEmpty()) "" else String(Base64.decode(uRaw, Base64.NO_WRAP))
            val p = if (pRaw.isEmpty()) "" else String(Base64.decode(pRaw, Base64.NO_WRAP))
            u to p
        } catch (e: Exception) {
            "" to ""
        }
    }

    private fun getScorePin(): String =
        getSharedPreferences("auth_store", MODE_PRIVATE).getString("score_pin", "") ?: ""

    private fun saveScorePin(pin: String) {
        getSharedPreferences("auth_store", MODE_PRIVATE).edit().putString("score_pin", pin).apply()
    }

    private fun rippleCircle(fillColor: Int): RippleDrawable {
        val content = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(fillColor)
        }
        val mask = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.WHITE)
        }
        return RippleDrawable(ColorStateList.valueOf(Color.parseColor("#66FFFFFF")), content, mask)
    }

    private fun toggleThemeWithReveal() {
        if (isAnimatingTheme) return
        isAnimatingTheme = true

        val w = rootView.width
        val h = rootView.height
        if (w <= 0 || h <= 0) {
            isDark = !isDark
            getSharedPreferences("app", MODE_PRIVATE).edit().putBoolean("dark_mode", isDark).apply()
            applyTheme(reloadFeed = false)
            isAnimatingTheme = false
            return
        }

        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        rootView.draw(canvas)

        revealOverlay.setImageBitmap(bitmap)
        revealOverlay.visibility = View.VISIBLE

        val loc = IntArray(2)
        btnTheme.getLocationInWindow(loc)
        val rootLoc = IntArray(2)
        rootFrame.getLocationInWindow(rootLoc)
        val cx = (loc[0] - rootLoc[0]) + btnTheme.width / 2
        val cy = (loc[1] - rootLoc[1]) + btnTheme.height / 2
        val maxRadius = hypot(maxOf(cx, w - cx).toDouble(), maxOf(cy, h - cy).toDouble()).toFloat()

        isDark = !isDark
        getSharedPreferences("app", MODE_PRIVATE).edit().putBoolean("dark_mode", isDark).apply()
        applyTheme(reloadFeed = false)

        rootView.bringToFront()
        val anim = ViewAnimationUtils.createCircularReveal(rootView, cx, cy, 0f, maxRadius)
        anim.duration = 480L
        anim.interpolator = AccelerateDecelerateInterpolator()
        anim.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                revealOverlay.visibility = View.GONE
                revealOverlay.setImageDrawable(null)
                bitmap.recycle()
                isAnimatingTheme = false
            }
        })
        anim.start()
    }

    private fun buildLayout() {
        rootFrame = FrameLayout(this).apply { fitsSystemWindows = true }
        revealOverlay = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_XY
            visibility = View.GONE
        }
        rootFrame.addView(revealOverlay, FrameLayout.LayoutParams(match, match))

        rootView = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        rootFrame.addView(rootView, FrameLayout.LayoutParams(match, match))

        topHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(8), dp(12), dp(2))
        }

        val titleWrap = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.BOTTOM
        }
        titleWrap.addView(TextView(this).apply {
            text = "UTEHY"
            textSize = 26f
            setTypeface(null, Typeface.BOLD)
            setTextColor(blue)
        })
        val currentVerName = try {
            packageManager.getPackageInfo(packageName, 0).versionName ?: "1.0"
        } catch (_: Exception) { "1.0" }
        titleWrap.addView(TextView(this).apply {
            text = "v$currentVerName"
            textSize = 11f
            setTextColor(cGray())
            setPadding(dp(6), 0, 0, dp(4))
        })
        topHeader.addView(titleWrap, LinearLayout.LayoutParams(0, wrap, 1f))

        val btnCheckUpdate = TextView(this).apply {
            text = "🔄"
            textSize = 16f
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(6), dp(10), dp(6))
            setOnClickListener { checkAppUpdate(manual = true) }
        }
        topHeader.addView(btnCheckUpdate)

        val btnAccount = TextView(this).apply {
            text = "👤"
            textSize = 16f
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(6), dp(10), dp(6))
            setOnClickListener { askCredentials(firstRun = false) }
        }
        topHeader.addView(btnAccount)

        btnTheme = TextView(this).apply {
            textSize = 18f
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(6), dp(10), dp(6))
            setOnClickListener { toggleThemeWithReveal() }
        }
        topHeader.addView(btnTheme)
        rootView.addView(topHeader, LinearLayout.LayoutParams(match, wrap))

        tabBar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        tabBar.addView(makeTab("🏠\nTrang chủ", { switchTab(0) }))
        tabBar.addView(makeTab("📅\nLịch học", { switchTab(1) }))
        tabBar.addView(makeTab("📝\nLịch thi", { switchTab(2) }))
        tabBar.addView(makeTab("📊\nĐiểm", { onScoreTabClicked() }))
        tabBar.addView(makeTab("🎓\nCổng SV", { openWeb("Cổng SV", "$base/", false, "lichhoc") }))
        rootView.addView(tabBar, LinearLayout.LayoutParams(match, wrap))

        headerDivider = View(this)
        rootView.addView(headerDivider, LinearLayout.LayoutParams(match, dp(1)))

        contentHost = FrameLayout(this)
        rootView.addView(contentHost, LinearLayout.LayoutParams(match, 0, 1f))

        homeView = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val chipRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(8), dp(8), dp(8), dp(8))
        }
        for ((i, c) in categories.withIndex()) {
            val tv = TextView(this).apply {
                text = c.first
                textSize = 14f
                setPadding(dp(14), dp(6), dp(14), dp(6))
                setOnClickListener { selectCategory(i) }
            }
            val lp = LinearLayout.LayoutParams(wrap, wrap)
            lp.setMargins(dp(4), 0, dp(4), 0)
            chipRow.addView(tv, lp)
            chipViews.add(tv)
        }
        homeView.addView(chipRow, LinearLayout.LayoutParams(match, wrap))

        feedBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8), dp(8), dp(8), dp(16))
        }
        homeView.addView(ScrollView(this).apply { addView(feedBox) }, LinearLayout.LayoutParams(match, 0, 1f))
        contentHost.addView(homeView, FrameLayout.LayoutParams(match, match))

        val lhBuilt = buildIslandSchedulePanel()
        lichHocView = lhBuilt.first
        lhIsland = lhBuilt.second
        lhListBox = lhBuilt.third
        contentHost.addView(lichHocView, FrameLayout.LayoutParams(match, match))

        val ltBuilt = buildIslandSchedulePanel()
        lichThiView = ltBuilt.first
        ltIsland = ltBuilt.second
        ltListBox = ltBuilt.third
        contentHost.addView(lichThiView, FrameLayout.LayoutParams(match, match))

        val dBuilt = buildIslandSchedulePanel()
        diemView = dBuilt.first
        diemIsland = dBuilt.second
        diemListBox = dBuilt.third
        contentHost.addView(diemView, FrameLayout.LayoutParams(match, match))

        fabRefresh = TextView(this).apply {
            text = "🔁"
            textSize = 22f
            gravity = Gravity.CENTER
            elevation = dp(8).toFloat()
            visibility = View.GONE
            setOnClickListener { startAutoLoginAndSync(showToast = true) }
        }
        val fabLp = FrameLayout.LayoutParams(dp(54), dp(54), Gravity.BOTTOM or Gravity.END)
        fabLp.setMargins(0, 0, dp(18), dp(20))
        contentHost.addView(fabRefresh, fabLp)

        setContentView(rootFrame)
    }

    private fun onScoreTabClicked() {
        if (isScoreUnlocked) {
            switchTab(3)
            return
        }
        val savedPin = getScorePin()
        if (savedPin.isEmpty()) {
            showPinDialog(isCreating = true) {
                isScoreUnlocked = true
                switchTab(3)
            }
        } else {
            showPinDialog(isCreating = false) {
                isScoreUnlocked = true
                switchTab(3)
            }
        }
    }

    private fun showPinDialog(isCreating: Boolean, onSuccess: () -> Unit) {
        val input = EditText(this).apply {
            hint = if (isCreating) "Nhập mã PIN mới (4–6 số)" else "Nhập mã PIN để xem điểm"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            textSize = 18f
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(14), dp(16), dp(14))
        }
        val wrapBox = FrameLayout(this).apply {
            setPadding(dp(20), dp(10), dp(20), dp(0))
            addView(input)
        }
        AlertDialog.Builder(this)
            .setTitle(if (isCreating) "🔒 Tạo mã PIN tab Điểm" else "🔒 Mở khóa tab Điểm")
            .setView(wrapBox)
            .setPositiveButton(if (isCreating) "Lưu PIN" else "Mở khóa") { _, _ ->
                val pin = input.text.toString().trim()
                if (isCreating) {
                    if (pin.length < 4) {
                        Toast.makeText(this, "Mã PIN cần ít nhất 4 số", Toast.LENGTH_SHORT).show()
                        return@setPositiveButton
                    }
                    saveScorePin(pin)
                    Toast.makeText(this, "Đã đặt mã PIN thành công!", Toast.LENGTH_SHORT).show()
                    onSuccess()
                } else {
                    if (pin == getScorePin()) {
                        onSuccess()
                    } else {
                        Toast.makeText(this, "Sai mã PIN!", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            .setNegativeButton("Hủy", null)
            .show()
    }

    private data class IslandPanelRefs(
        val first: FrameLayout,
        val second: TextView,
        val third: LinearLayout
    )

    private fun buildIslandSchedulePanel(): IslandPanelRefs {
        val frame = FrameLayout(this)
        val list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), dp(46), dp(10), dp(86))
        }
        frame.addView(ScrollView(this).apply { addView(list) }, FrameLayout.LayoutParams(match, match))

        val island = TextView(this).apply {
            textSize = 11f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(dp(14), dp(6), dp(14), dp(6))
            elevation = dp(6).toFloat()
        }
        val islandLp = FrameLayout.LayoutParams(wrap, wrap, Gravity.TOP or Gravity.CENTER_HORIZONTAL)
        islandLp.setMargins(0, dp(10), 0, 0)
        frame.addView(island, islandLp)

        return IslandPanelRefs(frame, island, list)
    }

    private fun makeTab(label: String, onClick: () -> Unit): LinearLayout {
        val cell = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, wrap, 1f)
            setOnClickListener { onClick() }
        }
        val tv = TextView(this).apply {
            text = label
            textSize = 11f
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, dp(6))
        }
        val bar = View(this)
        cell.addView(tv)
        cell.addView(bar, LinearLayout.LayoutParams(match, dp(3)))
        tabLabels.add(tv)
        tabIndicators.add(bar)
        return cell
    }

    private fun applyTheme(reloadFeed: Boolean) {
        rootFrame.setBackgroundColor(cBg())
        rootView.setBackgroundColor(cSurface())
        topHeader.setBackgroundColor(cSurface())
        tabBar.setBackgroundColor(cSurface())
        headerDivider.setBackgroundColor(cDivider())
        contentHost.setBackgroundColor(cBg())

        btnTheme.text = if (isDark) "☀️" else "🌙"
        btnTheme.background = rippleCircle(cChipOff())

        updateTabStyles()
        val accent = when (currentTab) {
            2 -> orange
            3 -> teal
            else -> blue
        }
        fabRefresh.background = rippleCircle(accent)

        chipViews.forEachIndexed { idx, tv ->
            val on = idx == currentCat
            tv.setTextColor(if (on) Color.WHITE else cInk())
            tv.background = GradientDrawable().apply {
                cornerRadius = dp(20).toFloat()
                setColor(if (on) blue else cChipOff())
            }
        }

        homeView.setBackgroundColor(cBg())
        homeView.getChildAt(0).setBackgroundColor(cSurface())
        lichHocView.setBackgroundColor(cBg())
        lichThiView.setBackgroundColor(cBg())
        diemView.setBackgroundColor(cBg())

        styleIsland(lhIsland)
        styleIsland(ltIsland)
        styleIsland(diemIsland)

        renderSchedule("lichhoc")
        renderSchedule("lichthi")
        renderScores()
        if (reloadFeed) {
            loadFeed("$base/ThongTin/ThongBao?CatID=${categories[currentCat].second}")
        } else {
            showFeed(lastFeedResult)
        }
    }

    private fun styleIsland(tv: TextView) {
        tv.setTextColor(if (isDark) Color.WHITE else Color.parseColor("#050505"))
        tv.background = GradientDrawable().apply {
            cornerRadius = dp(20).toFloat()
            setColor(if (isDark) Color.parseColor("#0A0A0A") else Color.WHITE)
            setStroke(dp(1), if (isDark) Color.parseColor("#2E3136") else Color.parseColor("#DADDE1"))
        }
    }

    private fun updateTabStyles() {
        for (i in tabLabels.indices) {
            val active = i == currentTab
            val color = when {
                !active -> cGray()
                i == 2 -> orange
                i == 3 -> teal
                else -> blue
            }
            tabLabels[i].setTextColor(color)
            tabLabels[i].setTypeface(null, if (active) Typeface.BOLD else Typeface.NORMAL)
            tabIndicators[i].setBackgroundColor(if (active) color else Color.TRANSPARENT)
        }
    }

    private fun switchTab(newTab: Int) {
        if (newTab == currentTab) return
        val dir = if (newTab > currentTab) 1f else -1f
        val oldView = getPanel(currentTab)
        val newView = getPanel(newTab)

        currentTab = newTab
        updateTabStyles()
        val accent = when (newTab) {
            2 -> orange
            3 -> teal
            else -> blue
        }
        fabRefresh.background = rippleCircle(accent)
        fabRefresh.visibility = if (newTab in 1..3) View.VISIBLE else View.GONE

        newView.visibility = View.VISIBLE
        newView.alpha = 0f
        newView.translationX = dp(48) * dir
        newView.animate().alpha(1f).translationX(0f).setDuration(220).start()

        oldView.animate().alpha(0f).translationX(-dp(32) * dir).setDuration(180)
            .withEndAction {
                oldView.visibility = View.GONE
                oldView.translationX = 0f
                oldView.alpha = 1f
            }.start()
    }

    private fun showTab(tab: Int) {
        currentTab = tab
        updateTabStyles()
        homeView.visibility = if (tab == 0) View.VISIBLE else View.GONE
        lichHocView.visibility = if (tab == 1) View.VISIBLE else View.GONE
        lichThiView.visibility = if (tab == 2) View.VISIBLE else View.GONE
        diemView.visibility = if (tab == 3) View.VISIBLE else View.GONE
        fabRefresh.visibility = if (tab in 1..3) View.VISIBLE else View.GONE
    }

    private fun getPanel(tab: Int): View = when (tab) {
        1 -> lichHocView
        2 -> lichThiView
        3 -> diemView
        else -> homeView
    }

    private fun askCredentials(firstRun: Boolean) {
        val (oldUser, _) = getSavedCredentials()
        val dialog = Dialog(this)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.setCancelable(!firstRun)

        val glassCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(26), dp(24), dp(22))
            elevation = dp(18).toFloat()
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                if (isDark) intArrayOf(
                    Color.parseColor("#CC1F2937"),
                    Color.parseColor("#B80F172A")
                ) else intArrayOf(
                    Color.parseColor("#E6FFFFFF"),
                    Color.parseColor("#CCF0F7FF")
                )
            ).apply {
                cornerRadius = dp(28).toFloat()
                setStroke(
                    dp(1),
                    if (isDark) Color.parseColor("#6693C5FD") else Color.parseColor("#AAFFFFFF")
                )
            }
        }

        val badge = TextView(this).apply {
            text = "U"
            textSize = 24f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#3B82F6"), Color.parseColor("#1D4ED8"))
            ).apply {
                shape = GradientDrawable.OVAL
            }
        }
        glassCard.addView(badge, LinearLayout.LayoutParams(dp(56), dp(56)).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            bottomMargin = dp(12)
        })

        glassCard.addView(TextView(this).apply {
            text = "Cổng SV UTEHY"
            textSize = 20f
            setTypeface(null, Typeface.BOLD)
            setTextColor(if (isDark) Color.WHITE else Color.parseColor("#0F172A"))
            gravity = Gravity.CENTER
        })
        glassCard.addView(TextView(this).apply {
            text = "Đăng nhập để tự động đồng bộ lịch học, lịch thi & điểm"
            textSize = 12f
            setTextColor(if (isDark) Color.parseColor("#CBD5E1") else Color.parseColor("#475569"))
            gravity = Gravity.CENTER
            setPadding(0, dp(4), 0, dp(18))
        })

        fun makeGlassInput(hintText: String, prefill: String, isPass: Boolean): EditText {
            return EditText(this).apply {
                hint = hintText
                setText(prefill)
                setTextColor(if (isDark) Color.WHITE else Color.parseColor("#0F172A"))
                setHintTextColor(if (isDark) Color.parseColor("#94A3B8") else Color.parseColor("#64748B"))
                textSize = 14f
                setPadding(dp(16), dp(13), dp(16), dp(13))
                inputType = if (isPass) {
                    InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
                } else {
                    InputType.TYPE_CLASS_TEXT
                }
                background = GradientDrawable().apply {
                    cornerRadius = dp(16).toFloat()
                    setColor(if (isDark) Color.parseColor("#55334155") else Color.parseColor("#88FFFFFF"))
                    setStroke(dp(1), if (isDark) Color.parseColor("#44FFFFFF") else Color.parseColor("#551877F2"))
                }
            }
        }

        val etUser = makeGlassInput("Mã sinh viên", oldUser, false)
        val etPass = makeGlassInput("Mật khẩu cổng sinh viên", "", true)
        glassCard.addView(etUser, LinearLayout.LayoutParams(match, wrap).apply { bottomMargin = dp(10) })
        glassCard.addView(etPass, LinearLayout.LayoutParams(match, wrap).apply { bottomMargin = dp(18) })

        val btnLogin = TextView(this).apply {
            text = "Lưu & Đồng bộ"
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(0, dp(13), 0, dp(13))
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#2563EB"), Color.parseColor("#1877F2"))
            ).apply {
                cornerRadius = dp(18).toFloat()
            }
            setOnClickListener {
                val u = etUser.text.toString().trim()
                val p = etPass.text.toString()
                if (u.isEmpty() || p.isEmpty()) {
                    Toast.makeText(this@MainActivity, "Vui lòng nhập đủ tài khoản và mật khẩu", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                saveCredentials(u, p)
                dialog.dismiss()
                startAutoLoginAndSync(showToast = true)
            }
        }
        glassCard.addView(btnLogin, LinearLayout.LayoutParams(match, wrap))

        if (!firstRun) {
            val btnClose = TextView(this).apply {
                text = "Đóng"
                textSize = 13f
                setTextColor(if (isDark) Color.parseColor("#94A3B8") else Color.parseColor("#64748B"))
                gravity = Gravity.CENTER
                setPadding(0, dp(12), 0, dp(2))
                setOnClickListener { dialog.dismiss() }
            }
            glassCard.addView(btnClose)
        }

        val wrapper = FrameLayout(this).apply {
            setPadding(dp(22), 0, dp(22), 0)
            addView(glassCard, FrameLayout.LayoutParams(match, wrap))
        }
        dialog.setContentView(wrapper)
        dialog.window?.setLayout(match, wrap)
        dialog.show()
    }

    private fun checkAutoSync() {
        val prefs = getSharedPreferences("app", MODE_PRIVATE)
        val lastTs = prefs.getLong("last_sync_ts", 0L)
        if (isWifiConnected() && (System.currentTimeMillis() - lastTs >= SIX_HOURS_MS)) {
            startAutoLoginAndSync(showToast = false)
        }
    }

    private fun isWifiConnected(): Boolean {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
    }

    private fun startAutoLoginAndSync(showToast: Boolean) {
        if (isSyncingAll) return
        val (user, pass) = getSavedCredentials()
        if (user.isEmpty() || pass.isEmpty()) {
            askCredentials(firstRun = false)
            return
        }

        isSyncingAll = true
        lhIsland.text = "Đang đồng bộ..."
        ltIsland.text = "Đang đồng bộ..."
        diemIsland.text = "Đang đồng bộ..."

        val w = WebView(this)
        w.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
            userAgentString = "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
        }
        val cm = CookieManager.getInstance()
        cm.setAcceptCookie(true)
        cm.setAcceptThirdPartyCookies(w, true)
        w.visibility = View.INVISIBLE
        rootView.addView(w, LinearLayout.LayoutParams(1, 1))

        var step = 0
        var loginSubmitted = false

        fun doneAll(msg: String?) {
            isSyncingAll = false
            rootView.removeView(w)
            w.destroy()
            renderSchedule("lichhoc")
            renderSchedule("lichthi")
            renderScores()
            if (showToast && !msg.isNullOrEmpty()) {
                Toast.makeText(this@MainActivity, msg, Toast.LENGTH_SHORT).show()
            }
        }

        val escUser = JSONObject.quote(user)
        val escPass = JSONObject.quote(pass)
        val jsLogin = """
            (function() {
                var u = document.querySelector('input[type="text"], input[name*="user" i], input[name*="User" i], input[id*="user" i]');
                var p = document.querySelector('input[type="password"]');
                if (!u || !p) return 'NO_FORM';
                u.value = $escUser;
                p.value = $escPass;
                var btn = document.querySelector('button[type="submit"], input[type="submit"], .btn-login, button');
                if (btn) { btn.click(); return 'SUBMITTED'; }
                var form = p.closest('form');
                if (form) { form.submit(); return 'SUBMITTED'; }
                return 'NO_BTN';
            })();
        """.trimIndent()

        w.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, u: String?) {
                CookieManager.getInstance().flush()
                val curUrl = u ?: ""
                when (step) {
                    0 -> {
                        if (!curUrl.contains("Login", ignoreCase = true) && loginSubmitted) {
                            step = 1
                            w.loadUrl(lichHocUrl)
                        } else if (!loginSubmitted) {
                            view?.evaluateJavascript(jsLogin) { r ->
                                val status = (r ?: "").replace("\"", "")
                                if (status == "SUBMITTED") {
                                    loginSubmitted = true
                                } else {
                                    step = 1
                                    w.loadUrl(lichHocUrl)
                                }
                            }
                        }
                    }
                    1 -> {
                        view?.evaluateJavascript(TableActivity.JS_EXTRACT) { result ->
                            val raw = result ?: "[]"
                            val arr = try { JSONArray(raw) } catch (e: Exception) { JSONArray() }
                            if (arr.length() > 0) {
                                val now = System.currentTimeMillis()
                                val timeStr = SimpleDateFormat("HH:mm dd/MM", Locale.getDefault()).format(Date(now))
                                getSharedPreferences("app", MODE_PRIVATE).edit()
                                    .putString("lichhoc_json", raw)
                                    .putString("lichhoc_time", timeStr)
                                    .putLong("last_sync_ts", now)
                                    .apply()
                            }
                            step = 2
                            w.loadUrl(lichThiUrl)
                        }
                    }
                    2 -> {
                        view?.evaluateJavascript(TableActivity.JS_EXTRACT_EXAM) { result ->
                            val raw = result ?: "[]"
                            val arr = try { JSONArray(raw) } catch (e: Exception) { JSONArray() }
                            if (arr.length() > 0) {
                                val now = System.currentTimeMillis()
                                val timeStr = SimpleDateFormat("HH:mm dd/MM", Locale.getDefault()).format(Date(now))
                                getSharedPreferences("app", MODE_PRIVATE).edit()
                                    .putString("lichthi_json", raw)
                                    .putString("lichthi_time", timeStr)
                                    .putLong("last_sync_ts", now)
                                    .apply()
                            }
                            step = 3
                            w.loadUrl(diemUrl)
                        }
                    }
                    3 -> {
                        view?.evaluateJavascript(TableActivity.JS_EXTRACT_SCORE) { result ->
                            val raw = result ?: "{}"
                            val obj = try { JSONObject(raw) } catch (e: Exception) { JSONObject() }
                            val rows = obj.optJSONArray("rows") ?: JSONArray()
                            if (rows.length() > 0 || obj.has("summary")) {
                                val now = System.currentTimeMillis()
                                val timeStr = SimpleDateFormat("HH:mm dd/MM", Locale.getDefault()).format(Date(now))
                                getSharedPreferences("app", MODE_PRIVATE).edit()
                                    .putString("diem_json", raw)
                                    .putString("diem_time", timeStr)
                                    .apply()
                            }
                            doneAll("Đã đồng bộ Lịch học, Lịch thi & Điểm!")
                        }
                    }
                }
            }

            override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
                if (request?.isForMainFrame == true) doneAll("Lỗi mạng, không đồng bộ được")
            }
        }
        w.loadUrl(loginUrl)
    }

    private fun selectCategory(i: Int) {
        currentCat = i
        chipViews.forEachIndexed { idx, tv ->
            val on = idx == i
            tv.setTextColor(if (on) Color.WHITE else cInk())
            tv.background = GradientDrawable().apply {
                cornerRadius = dp(20).toFloat()
                setColor(if (on) blue else cChipOff())
            }
        }
        loadFeed("$base/ThongTin/ThongBao?CatID=${categories[i].second}")
    }

    private fun infoText(t: String) = TextView(this).apply {
        text = t
        textSize = 14f
        setTextColor(cGray())
        gravity = Gravity.CENTER
        setPadding(dp(16), dp(32), dp(16), 0)
    }

    private fun loadFeed(url: String) {
        val token = ++loadToken
        feedBox.removeAllViews()
        feedBox.addView(infoText("Đang tải..."))

        val w = WebView(this)
        w.settings.javaScriptEnabled = true
        w.settings.domStorageEnabled = true
        w.visibility = View.INVISIBLE
        rootView.addView(w, LinearLayout.LayoutParams(1, 1))
        var done = false

        w.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, u: String?) {
                if (done) return
                done = true
                view?.evaluateJavascript(jsNews) { result ->
                    if (token == loadToken) showFeed(result)
                    rootView.removeView(w)
                    w.destroy()
                }
            }

            override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
                if (done || request?.isForMainFrame != true) return
                done = true
                if (token == loadToken) {
                    feedBox.removeAllViews()
                    feedBox.addView(infoText("Không tải được tin."))
                }
                rootView.removeView(w)
                w.destroy()
            }

            override fun onReceivedSslError(view: WebView?, handler: SslErrorHandler?, error: SslError?) {
                handler?.cancel()
                if (done) return
                done = true
                if (token == loadToken) {
                    feedBox.removeAllViews()
                    feedBox.addView(infoText("Lỗi SSL."))
                }
                rootView.removeView(w)
                w.destroy()
            }
        }
        w.loadUrl(url)
    }

    private fun showFeed(result: String?) {
        lastFeedResult = result
        feedBox.removeAllViews()
        val arr = try { JSONArray(result ?: "[]") } catch (e: Exception) { JSONArray() }
        if (arr.length() == 0) {
            feedBox.addView(infoText("Không có bài viết nào."))
            return
        }
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(14), dp(12), dp(14), dp(12))
                background = GradientDrawable().apply {
                    cornerRadius = dp(12).toFloat()
                    setColor(cSurface())
                }
                setOnClickListener { openWeb(o.getString("title"), o.getString("url"), false, "lichhoc") }
            }
            card.addView(TextView(this).apply {
                text = o.getString("title")
                textSize = 15f
                setTextColor(cInk())
                maxLines = 4
                ellipsize = TextUtils.TruncateAt.END
            })
            val date = o.optString("date")
            if (date.isNotEmpty()) {
                card.addView(TextView(this).apply {
                    text = date
                    textSize = 12f
                    setTextColor(cGray())
                    setPadding(0, dp(6), 0, 0)
                })
            }
            val lp = LinearLayout.LayoutParams(match, wrap)
            lp.setMargins(0, 0, 0, dp(8))
            feedBox.addView(card, lp)
        }
    }

    private fun renderSchedule(mode: String) {
        val isExam = mode == "lichthi"
        val islandTv = if (isExam) ltIsland else lhIsland
        val listBox = if (isExam) ltListBox else lhListBox

        val prefs = getSharedPreferences("app", MODE_PRIVATE)
        val raw = prefs.getString("${mode}_json", "[]") ?: "[]"
        val lastTime = prefs.getString("${mode}_time", "") ?: ""

        islandTv.text = if (lastTime.isEmpty()) "Chưa đồng bộ" else lastTime

        listBox.removeAllViews()
        val weeks = try { JSONArray(raw) } catch (e: Exception) { JSONArray() }
        if (weeks.length() == 0) {
            listBox.addView(infoText("Chưa có dữ liệu. Bấm nút 🔁 góc dưới phải để tự đồng bộ."))
            return
        }

        if (isExam) {
            for (w in 0 until weeks.length()) {
                val week = weeks.getJSONObject(w)
                val card = makeWeekCard(week, true, orange)
                listBox.addView(card, LinearLayout.LayoutParams(match, wrap).apply { bottomMargin = dp(10) })
            }
            return
        }

        if (selectedWeekIndex >= weeks.length()) selectedWeekIndex = 0
        val currentWeek = weeks.getJSONObject(selectedWeekIndex)
        val weekTitle = currentWeek.optString("tuan", "Tuần ${selectedWeekIndex + 1}")

        val weekSelector = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(8), dp(8), dp(8))
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(cSurface())
            }
        }
        val btnPrev = TextView(this).apply {
            text = "‹"
            textSize = 22f
            setTextColor(if (selectedWeekIndex > 0) blue else cGray())
            gravity = Gravity.CENTER
            setPadding(dp(14), dp(2), dp(14), dp(4))
            setOnClickListener {
                if (selectedWeekIndex > 0) {
                    selectedWeekIndex--
                    selectedDayFilter = "ALL"
                    renderSchedule("lichhoc")
                }
            }
        }
        val btnWeekPick = TextView(this).apply {
            text = "$weekTitle  ▾"
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
            setTextColor(cInk())
            gravity = Gravity.CENTER
            setOnClickListener {
                val titles = Array(weeks.length()) { idx ->
                    weeks.getJSONObject(idx).optString("tuan", "Tuần ${idx + 1}")
                }
                AlertDialog.Builder(this@MainActivity)
                    .setTitle("Chọn tuần")
                    .setItems(titles) { _, which ->
                        selectedWeekIndex = which
                        selectedDayFilter = "ALL"
                        renderSchedule("lichhoc")
                    }
                    .show()
            }
        }
        val btnNext = TextView(this).apply {
            text = "›"
            textSize = 22f
            setTextColor(if (selectedWeekIndex < weeks.length() - 1) blue else cGray())
            gravity = Gravity.CENTER
            setPadding(dp(14), dp(2), dp(14), dp(4))
            setOnClickListener {
                if (selectedWeekIndex < weeks.length() - 1) {
                    selectedWeekIndex++
                    selectedDayFilter = "ALL"
                    renderSchedule("lichhoc")
                }
            }
        }
        weekSelector.addView(btnPrev)
        weekSelector.addView(btnWeekPick, LinearLayout.LayoutParams(0, wrap, 1f))
        weekSelector.addView(btnNext)
        listBox.addView(weekSelector, LinearLayout.LayoutParams(match, wrap).apply { bottomMargin = dp(10) })

        val rows = currentWeek.getJSONArray("rows")
        val dayMap = linkedMapOf<String, MutableList<JSONArray>>()
        for (r in 0 until rows.length()) {
            val c = rows.getJSONArray(r)
            val thuRaw = c.optString(0).trim().ifEmpty { "Khác" }
            val key = if (thuRaw.equals("8", true) || thuRaw.contains("CN", true)) "CN" else thuRaw
            dayMap.getOrPut(key) { mutableListOf() }.add(c)
        }

        val dayScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
        val dayRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 0, 0, dp(10))
        }
        val dayKeys = listOf("ALL" to "Cả tuần", "2" to "T2", "3" to "T3", "4" to "T4", "5" to "T5", "6" to "T6", "7" to "T7", "CN" to "CN")
        for ((k, label) in dayKeys) {
            val hasClass = k == "ALL" || dayMap.containsKey(k)
            val isSelected = selectedDayFilter == k
            val pill = TextView(this).apply {
                text = if (hasClass && k != "ALL") "$label •" else label
                textSize = 12f
                setTypeface(null, if (isSelected || hasClass) Typeface.BOLD else Typeface.NORMAL)
                setPadding(dp(12), dp(7), dp(12), dp(7))
                setTextColor(
                    when {
                        isSelected -> Color.WHITE
                        hasClass -> blue
                        else -> cGray()
                    }
                )
                background = GradientDrawable().apply {
                    cornerRadius = dp(18).toFloat()
                    setColor(if (isSelected) blue else cSurface())
                    if (!isSelected && hasClass) setStroke(dp(1), Color.parseColor("#661877F2"))
                }
                setOnClickListener {
                    selectedDayFilter = k
                    renderSchedule("lichhoc")
                }
            }
            dayRow.addView(pill, LinearLayout.LayoutParams(wrap, wrap).apply { rightMargin = dp(6) })
        }
        dayScroll.addView(dayRow)
        listBox.addView(dayScroll, LinearLayout.LayoutParams(match, wrap))

        val keysToShow = if (selectedDayFilter == "ALL") {
            dayMap.keys.toList()
        } else {
            if (dayMap.containsKey(selectedDayFilter)) listOf(selectedDayFilter) else emptyList()
        }

        if (keysToShow.isEmpty()) {
            listBox.addView(infoText("Không có lịch học trong ngày đã chọn."))
            return
        }

        for (dayKey in keysToShow) {
            val dayItems = dayMap[dayKey] ?: continue
            val dayCard = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(14), dp(12), dp(14), dp(8))
                background = GradientDrawable().apply {
                    cornerRadius = dp(14).toFloat()
                    setColor(cSurface())
                }
            }
            val dayLabel = if (dayKey == "CN") "Chủ nhật" else if (dayKey.all { it.isDigit() }) "Thứ $dayKey" else dayKey
            dayCard.addView(TextView(this).apply {
                text = dayLabel
                textSize = 15f
                setTypeface(null, Typeface.BOLD)
                setTextColor(blue)
                setPadding(0, 0, 0, dp(6))
            })

            for ((idx, c) in dayItems.withIndex()) {
                if (idx > 0) {
                    dayCard.addView(View(this).apply { setBackgroundColor(cDivider()) }, LinearLayout.LayoutParams(match, dp(1)))
                }
                val tiet = c.optString(1)
                val mon = c.optString(2)
                val phong = c.optString(3)
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(0, dp(8), 0, dp(8))
                }
                row.addView(TextView(this).apply {
                    text = if (tiet.isNotEmpty()) tiet else "•"
                    textSize = 11f
                    setTextColor(Color.WHITE)
                    setTypeface(null, Typeface.BOLD)
                    gravity = Gravity.CENTER
                    background = GradientDrawable().apply {
                        cornerRadius = dp(8).toFloat()
                        setColor(blue)
                    }
                }, LinearLayout.LayoutParams(dp(46), dp(28)))

                val mid = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(10), 0, 0, 0)
                }
                mid.addView(TextView(this).apply {
                    text = mon.ifEmpty { "Chưa rõ môn" }
                    textSize = 14f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(cInk())
                })
                if (phong.isNotEmpty()) {
                    mid.addView(TextView(this).apply {
                        text = "Phòng: $phong"
                        textSize = 12f
                        setTextColor(cGray())
                    })
                }
                row.addView(mid, LinearLayout.LayoutParams(0, wrap, 1f))
                dayCard.addView(row)
            }
            listBox.addView(dayCard, LinearLayout.LayoutParams(match, wrap).apply { bottomMargin = dp(10) })
        }
    }

    private fun renderScores() {
        val prefs = getSharedPreferences("app", MODE_PRIVATE)
        val raw = prefs.getString("diem_json", "{}") ?: "{}"
        val lastTime = prefs.getString("diem_time", "") ?: ""

        diemIsland.text = if (lastTime.isEmpty()) "Chưa đồng bộ" else lastTime
        diemListBox.removeAllViews()

        val rootObj = try { JSONObject(raw) } catch (e: Exception) { JSONObject() }
        val summary = rootObj.optJSONObject("summary") ?: JSONObject()
        val rows = rootObj.optJSONArray("rows") ?: JSONArray()

        if (rows.length() == 0 && summary.length() == 0) {
            diemListBox.addView(infoText("Chưa có dữ liệu điểm. Bấm nút 🔁 góc dưới phải để đồng bộ."))
            return
        }

        // Thẻ Tổng quan học tập (lấy trực tiếp từ cổng trường)
        val sumCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(14), dp(14), dp(12))
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(cSurface())
            }
        }
        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(8))
        }
        topRow.addView(TextView(this).apply {
            text = "Tổng quan học tập"
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            setTextColor(teal)
        }, LinearLayout.LayoutParams(0, wrap, 1f))

        topRow.addView(TextView(this).apply {
            text = "🔒 Đổi PIN"
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            setTextColor(teal)
            setPadding(dp(10), dp(4), dp(10), dp(4))
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setStroke(dp(1), teal)
            }
            setOnClickListener {
                showPinDialog(isCreating = true) {}
            }
        })
        sumCard.addView(topRow)

        fun addSumLine(label: String, value: String, highlight: Boolean = false) {
            if (value.isEmpty()) return
            val line = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, dp(3), 0, dp(3))
            }
            line.addView(TextView(this).apply {
                text = label
                textSize = 13f
                setTextColor(cGray())
            }, LinearLayout.LayoutParams(0, wrap, 1f))
            line.addView(TextView(this).apply {
                text = value
                textSize = 13f
                setTypeface(null, Typeface.BOLD)
                setTextColor(if (highlight) redAccent else cInk())
            })
            sumCard.addView(line)
        }

        addSumLine("Mã sinh viên", summary.optString("msv"), highlight = true)
        addSumLine("Xếp loại học tập (Hệ 4)", summary.optString("xl4"), highlight = true)
        addSumLine("Xếp loại học tập (Hệ 10)", summary.optString("xl10"), highlight = true)
        addSumLine("TBC học tập (Hệ 4)", summary.optString("tbcHt4"), highlight = true)
        addSumLine("TBC tích lũy (Hệ 4)", summary.optString("tbcTl4"), highlight = true)
        addSumLine("Số tín chỉ tích lũy", summary.optString("tcTl"), highlight = true)
        addSumLine("Số tín chỉ học tập", summary.optString("tcHt"), highlight = true)
        addSumLine("TBC tích lũy (Hệ 10)", summary.optString("tbcTl10"), highlight = false)

        diemListBox.addView(sumCard, LinearLayout.LayoutParams(match, wrap).apply { bottomMargin = dp(10) })

        // Tính lại tổng tín chỉ & TB hệ 10 (loại bỏ môn điều kiện / không tính TBC)
        var weightedSum = 0.0
        var totalTc = 0.0
        var countedSubjects = 0

        for (i in 0 until rows.length()) {
            val c = rows.getJSONArray(i)
            val monLower = c.optString(3).lowercase(Locale.getDefault())
            val isExcluded = monLower.contains("thể chất") ||
                    monLower.contains("quốc phòng") ||
                    monLower.contains("gdqp") ||
                    monLower.contains("gdtc") ||
                    monLower.contains("thể lực") ||
                    monLower.contains("tiếng anh tăng cường") ||
                    monLower.contains("tiếng anh đầu vào")
            if (isExcluded) continue

            val tcVal = c.optString(1).replace(",", ".").toDoubleOrNull() ?: 0.0
            val scoreVal = c.optString(5).replace(",", ".").toDoubleOrNull()
            if (scoreVal != null && tcVal > 0) {
                weightedSum += scoreVal * tcVal
                totalTc += tcVal
                countedSubjects++
            }
        }

        val calcAvg = if (totalTc > 0) String.format(Locale.US, "%.2f", weightedSum / totalTc) else "-"

        val calcCard = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(if (isDark) Color.parseColor("#1E3A34") else Color.parseColor("#E0F2F1"))
            }
        }
        calcCard.addView(TextView(this).apply {
            text = "Tính TBC · $countedSubjects môn (${totalTc.toInt()} TC)"
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
            setTextColor(if (isDark) Color.parseColor("#80CBC4") else Color.parseColor("#004D40"))
        }, LinearLayout.LayoutParams(0, wrap, 1f))
        calcCard.addView(TextView(this).apply {
            text = "TB: $calcAvg"
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
            setTextColor(if (isDark) Color.WHITE else Color.parseColor("#004D40"))
        })
        diemListBox.addView(calcCard, LinearLayout.LayoutParams(match, wrap).apply { bottomMargin = dp(10) })

        // Danh sách toàn bộ học phần đã học
        for (i in 0 until rows.length()) {
            val c = rows.getJSONArray(i)
            val tc = c.optString(1)
            val tp = c.optString(2)
            val mon = c.optString(3)
            val thi = c.optString(4)
            val tbchp = c.optString(5)
            val chu = c.optString(6)

            val card = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(12), dp(10), dp(12), dp(10))
                background = GradientDrawable().apply {
                    cornerRadius = dp(12).toFloat()
                    setColor(cSurface())
                }
            }

            val mid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            mid.addView(TextView(this).apply {
                text = mon
                textSize = 14f
                setTypeface(null, Typeface.BOLD)
                setTextColor(cInk())
            })
            val meta = listOfNotNull(
                if (tc.isNotEmpty()) "$tc TC" else null,
                if (thi.isNotEmpty()) "Thi: $thi" else null
            ).joinToString(" · ")
            if (meta.isNotEmpty()) {
                mid.addView(TextView(this).apply {
                    text = meta
                    textSize = 12f
                    setTextColor(cGray())
                    setPadding(0, dp(2), 0, 0)
                })
            }
            if (tp.isNotEmpty()) {
                mid.addView(TextView(this).apply {
                    text = tp
                    textSize = 11f
                    setTextColor(cGray())
                    setPadding(0, dp(2), 0, 0)
                })
            }
            card.addView(mid, LinearLayout.LayoutParams(0, wrap, 1f))

            val scoreLabel = listOf(tbchp, chu).filter { it.isNotEmpty() }.joinToString(" ").ifEmpty { "-" }
            card.addView(TextView(this).apply {
                text = scoreLabel
                textSize = 13f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                setPadding(dp(10), dp(6), dp(10), dp(6))
                background = GradientDrawable().apply {
                    cornerRadius = dp(10).toFloat()
                    setColor(teal)
                }
            })

            diemListBox.addView(card, LinearLayout.LayoutParams(match, wrap).apply { bottomMargin = dp(8) })
        }
    }

    private fun makeWeekCard(week: JSONObject, isExam: Boolean, accent: Int): LinearLayout {
        val weekCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(cSurface())
            }
            setPadding(dp(12), dp(10), dp(12), dp(6))
        }
        weekCard.addView(TextView(this).apply {
            text = week.optString("tuan", if (isExam) "Lịch thi" else "Tuần")
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
            setTextColor(accent)
            setPadding(0, 0, 0, dp(6))
        })

        val rows = week.getJSONArray("rows")
        for (r in 0 until rows.length()) {
            val c = rows.getJSONArray(r)
            val col0 = c.optString(0)
            val col1 = c.optString(1)
            val mon = c.optString(2)
            val phong = c.optString(3)
            if (r > 0) {
                weekCard.addView(View(this).apply { setBackgroundColor(cDivider()) }, LinearLayout.LayoutParams(match, dp(1)))
            }
            val rowView = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(8), 0, dp(8))
            }
            val badge = Regex("\\d{1,2}/\\d{1,2}").find(col0)?.value ?: "THI"
            rowView.addView(TextView(this).apply {
                text = badge
                textSize = 11f
                setTextColor(Color.WHITE)
                setTypeface(null, Typeface.BOLD)
                gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    cornerRadius = dp(8).toFloat()
                    setColor(accent)
                }
            }, LinearLayout.LayoutParams(dp(42), dp(28)))

            val mid = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(10), 0, dp(6), 0)
            }
            mid.addView(TextView(this).apply {
                text = mon.ifEmpty { "Chưa rõ môn" }
                textSize = 14f
                setTypeface(null, Typeface.BOLD)
                setTextColor(cInk())
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            })
            val sub = listOf(col1, phong).filter { it.isNotEmpty() }.joinToString(" · ")
            if (sub.isNotEmpty()) {
                mid.addView(TextView(this).apply {
                    text = sub
                    textSize = 12f
                    setTextColor(cGray())
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                })
            }
            rowView.addView(mid, LinearLayout.LayoutParams(0, wrap, 1f))
            weekCard.addView(rowView)
        }
        return weekCard
    }

    private fun checkAppUpdate(manual: Boolean = false) {
        val versionJsonUrl = "https://raw.githubusercontent.com/p2uiwy2/Applications-of-Utehy/main/version.json"

        if (manual) {
            Toast.makeText(this, "Đang kiểm tra cập nhật...", Toast.LENGTH_SHORT).show()
        }

        Thread {
            try {
                val conn = URL(versionJsonUrl).openConnection() as HttpURLConnection
                conn.connectTimeout = 5000
                conn.readTimeout = 5000
                conn.requestMethod = "GET"

                val text = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()

                val json = JSONObject(text)
                val latestCode = json.optInt("versionCode", 0)
                val latestName = json.optString("versionName", "")
                val note = json.optString("note", "Có phiên bản mới.")
                val downloadUrl = json.optString("url", "")

                val pInfo = packageManager.getPackageInfo(packageName, 0)
                val currentCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    pInfo.longVersionCode.toInt()
                } else {
                    @Suppress("DEPRECATION")
                    pInfo.versionCode
                }

                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    if (latestCode > currentCode && downloadUrl.isNotEmpty()) {
                        val dialog = AlertDialog.Builder(this)
                            .setTitle("Bắt buộc cập nhật ($latestName)")
                            .setMessage("Phiên bản hiện tại đã cũ. Vui lòng cập nhật để tiếp tục sử dụng.\n\n$note")
                            .setCancelable(false)
                            .setPositiveButton("Cập nhật ngay", null)
                            .create()

                        dialog.setOnShowListener {
                            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(downloadUrl))
                                startActivity(intent)
                            }
                        }
                        dialog.show()
                    } else if (manual) {
                        Toast.makeText(this, "Bạn đang dùng phiên bản mới nhất!", Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (_: Exception) {
                if (manual) {
                    runOnUiThread {
                        Toast.makeText(this, "Không kiểm tra được cập nhật, thử lại sau.", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }.start()
    }

    private fun openWeb(title: String, url: String, extract: Boolean, mode: String) {
        val i = Intent(this, WebActivity::class.java)
        i.putExtra("title", title)
        i.putExtra("url", url)
        i.putExtra("extract", extract)
        i.putExtra("mode", mode)
        startActivity(i)
    }
}
package com.example.myapplication

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.app.DatePickerDialog
import android.app.Dialog
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextUtils
import android.text.TextWatcher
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
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.view.WindowCompat
import com.google.android.material.bottomsheet.BottomSheetDialog
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.hypot

class MainActivity : AppCompatActivity() {

    private val sixHoursMs = 6L * 60L * 60L * 1000L
    private val base = "https://qldaotao.utehy.edu.vn"
    private val loginUrl = "$base/DangNhap/Login"
    private val profileUrl = "$base/SinhVien/ThongTinSinhVien"
    private val lichHocUrl = "$base/TraCuuLichHoc/Index"
    private val lichThiUrl = "$base/TraCuuLichThi/Index"
    private val diemUrl = "$base/TraCuuDiem/Index"

    private val match = LinearLayout.LayoutParams.MATCH_PARENT
    private val wrap = LinearLayout.LayoutParams.WRAP_CONTENT

    private val colorClassBlue = Color.parseColor("#2563EB")
    private val colorExamRed = Color.parseColor("#DC2626")

    private var isDark = false
    private var isAnimatingTheme = false
    private var isSyncingAll = false
    private var isScoreUnlocked = false
    private var lastBackPressMs = 0L

    private val categories = listOf("Tin mới" to 5, "Thông báo" to 2, "Văn bản" to 1)
    private val semesters = listOf("Hè 25-26", "HK1 26-27", "HK2 25-26", "HK1 25-26")
    private var selectedSemester = "Hè 25-26"

    // 0: Home, 1: Notifications, 2: Schedule, 3: AI Study, 4: Exams, 5: Grades, 6: Profile
    private var currentPage = 0
    private var currentCat = 0
    private var loadToken = 0
    private var lastFeedResult: String? = null
    private var selectedWeekIndex = 0
    private var selectedDayFilter = "ALL"

    // AI file picker callback
    private var pendingDocCallback: ((String, String) -> Unit)? = null
    private val docPickerLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@registerForActivityResult
        var name = "tai_lieu"
        try {
            contentResolver.query(uri, null, null, null, null)?.use { c ->
                val idx = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && c.moveToFirst()) name = c.getString(idx) ?: name
            }
        } catch (_: Exception) {
        }
        val text = try {
            if (name.lowercase(Locale.getDefault()).endsWith(".txt")) {
                contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: ""
            } else {
                ""
            }
        } catch (_: Exception) {
            ""
        }
        pendingDocCallback?.invoke(name, text)
    }

    private lateinit var rootFrame: FrameLayout
    private lateinit var revealOverlay: ImageView
    private lateinit var rootContent: FrameLayout
    private lateinit var pageHost: FrameLayout

    private lateinit var homePage: ScrollView
    private lateinit var notifPage: ScrollView
    private lateinit var schedulePage: ScrollView
    private lateinit var aiPage: ScrollView
    private lateinit var examPage: LinearLayout
    private lateinit var scorePage: LinearLayout
    private lateinit var profilePage: LinearLayout

    private lateinit var homeContainer: LinearLayout
    private var btnThemeRef: View? = null

    private lateinit var notifContainer: LinearLayout
    private lateinit var notifFeedBox: LinearLayout

    private lateinit var scheduleContainer: LinearLayout
    private lateinit var aiContainer: LinearLayout

    private lateinit var examListBox: LinearLayout
    private lateinit var examStatusTv: TextView
    private lateinit var examHeaderBar: LinearLayout

    private lateinit var scoreListBox: LinearLayout
    private lateinit var scoreStatusTv: TextView
    private lateinit var scoreHeaderBar: LinearLayout

    private lateinit var profileListBox: LinearLayout
    private lateinit var profileStatusTv: TextView
    private lateinit var profileHeaderBar: LinearLayout

    // Floating Liquid Glass bottom nav
    private lateinit var bottomNavRow: LinearLayout
    private lateinit var glassPillBar: LinearLayout
    private lateinit var btnSearchFab: FrameLayout
    private lateinit var searchIconIv: ImageView
    private val navTabViews = mutableListOf<LinearLayout>()
    private val navIcons = mutableListOf<ImageView>()
    private val navLabels = mutableListOf<TextView>()

    // Inline Evaluation WebView Overlay (Priority 1 for Back navigation)
    private var evalOverlay: FrameLayout? = null
    private var evalWebView: WebView? = null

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

    // Home item definitions for Pin/Hide
    private data class HomeItemDef(
        val id: String,
        val title: String,
        val iconRes: Int,
        val iconBg: Int,
        val defaultPinned: Boolean = false
    )

    private fun allHomeItems(): List<HomeItemDef> = listOf(
        HomeItemDef("personal_info", "Thông tin cá nhân", R.drawable.ic_id_badge, AttioTheme.sky, defaultPinned = true),
        HomeItemDef("grades", "Môn học & Điểm", R.drawable.ic_book_open, AttioTheme.blue),
        HomeItemDef("exams", "Lịch thi sắp tới", R.drawable.ic_calendar_filled, AttioTheme.orange),
        HomeItemDef("ai_study", "Kho đề Học tập AI", R.drawable.ic_sparkles_filled, AttioTheme.purple)
    )

    private fun openHomeItem(id: String) {
        when (id) {
            "personal_info" -> showPage(6)
            "grades" -> onScoreClicked()
            "exams" -> showPage(4)
            "ai_study" -> showPage(3)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences("app", MODE_PRIVATE)
        isDark = prefs.getBoolean("dark_mode", false)
        selectedSemester = prefs.getString("selected_semester", "Hè 25-26") ?: "Hè 25-26"

        buildLayout()
        registerBackHandler()
        applyThemeAndRender(reloadFeed = true)
        showPage(0, animate = false)

        val (u, p) = getSavedCredentials()
        if (u.isNotEmpty() && p.isNotEmpty()) {
            checkAutoSync()
        }
        checkAppUpdate(manual = false)
    }

    // ===================== 1. ANDROID BACK NAVIGATION =====================

    private fun registerBackHandler() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                // Priority 1: Close inline Evaluation WebView overlay if open
                if (evalOverlay != null) {
                    closeEvaluationOverlay()
                    return
                }
                // Priority 2: Return to HOME tab if on any other tab/sub-page
                if (currentPage != 0) {
                    showPage(0, animate = true)
                    return
                }
                // Priority 3: Double-press Back within 2s to exit app
                val now = System.currentTimeMillis()
                if (now - lastBackPressMs < 2000L) {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                } else {
                    lastBackPressMs = now
                    Toast.makeText(this@MainActivity, "Nhấn lại lần nữa để thoát", Toast.LENGTH_SHORT).show()
                }
            }
        })
    }

    private fun dp(v: Int): Int = AttioTheme.dp(this, v)

    // ===================== PREFERENCES (CREDENTIALS, PIN, PINNED/HIDDEN) =====================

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
        } catch (_: Exception) {
            "" to ""
        }
    }

    private fun getScorePin(): String =
        getSharedPreferences("auth_store", MODE_PRIVATE).getString("score_pin", "") ?: ""

    private fun saveScorePin(pin: String) {
        getSharedPreferences("auth_store", MODE_PRIVATE).edit().putString("score_pin", pin).apply()
    }

    private fun getPinnedItems(): MutableSet<String> {
        val sp = getSharedPreferences("app", MODE_PRIVATE)
        val saved = sp.getStringSet("pinned_items", null)
        return if (saved == null) {
            mutableSetOf("personal_info")
        } else {
            saved.toMutableSet()
        }
    }

    private fun savePinnedItems(set: Set<String>) {
        getSharedPreferences("app", MODE_PRIVATE).edit().putStringSet("pinned_items", set.toSet()).apply()
    }

    private fun getHiddenItems(): MutableSet<String> =
        (getSharedPreferences("app", MODE_PRIVATE).getStringSet("hidden_items", emptySet()) ?: emptySet()).toMutableSet()

    private fun saveHiddenItems(set: Set<String>) {
        getSharedPreferences("app", MODE_PRIVATE).edit().putStringSet("hidden_items", set.toSet()).apply()
    }

    private fun getDeletedExamIds(): MutableSet<String> =
        (getSharedPreferences("app", MODE_PRIVATE).getStringSet("deleted_exam_ids", emptySet()) ?: emptySet()).toMutableSet()

    private fun saveDeletedExamIds(set: Set<String>) {
        getSharedPreferences("app", MODE_PRIVATE).edit().putStringSet("deleted_exam_ids", set.toSet()).apply()
    }

    private fun getManualExams(): MutableList<ExamItem> =
        ExamItem.listFromJsonString(getSharedPreferences("app", MODE_PRIVATE).getString("manual_exams_json", "[]"))

    private fun saveManualExams(list: List<ExamItem>) {
        getSharedPreferences("app", MODE_PRIVATE).edit()
            .putString("manual_exams_json", ExamItem.listToJsonString(list)).apply()
    }

    private fun getAllVisibleExams(): List<ExamItem> {
        val deleted = getDeletedExamIds()
        val result = mutableListOf<ExamItem>()
        // Manual exams
        getManualExams().forEach { if (!deleted.contains(it.id)) result.add(it) }
        // Synced portal exams
        val raw = getSharedPreferences("app", MODE_PRIVATE).getString("lichthi_json", "[]") ?: "[]"
        val weeks = try { JSONArray(raw) } catch (_: Exception) { JSONArray() }
        for (w in 0 until weeks.length()) {
            val rows = weeks.getJSONObject(w).optJSONArray("rows") ?: continue
            for (r in 0 until rows.length()) {
                val c = rows.getJSONArray(r)
                val ngay = c.optString(0)
                val gio = c.optString(1)
                val mon = c.optString(2).ifEmpty { "Chưa rõ môn" }
                val phong = c.optString(3)
                val note = c.optString(4)
                val pid = ExamItem.portalId(ngay, gio, mon)
                if (!deleted.contains(pid)) {
                    result.add(
                        ExamItem(
                            id = pid,
                            subjectName = mon,
                            examDate = ngay,
                            examTime = gio,
                            room = listOf(phong, note).filter { it.isNotEmpty() }.joinToString(" · "),
                            examType = if (note.contains("giữa", ignoreCase = true)) "Giữa học phần" else "Cuối kỳ",
                            isManual = false
                        )
                    )
                }
            }
        }
        return result
    }

    // ===================== THEME SWITCHING =====================

    @Suppress("DEPRECATION")
    private fun updateSystemBars() {
        val bg = AttioTheme.bg(isDark)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        val ctrl = WindowCompat.getInsetsController(window, window.decorView)
        ctrl.isAppearanceLightStatusBars = !isDark
        ctrl.isAppearanceLightNavigationBars = !isDark
    }

    private fun toggleThemeWithReveal(anchorView: View? = null) {
        if (isAnimatingTheme) return
        val w = rootContent.width
        val h = rootContent.height
        val target = anchorView ?: btnThemeRef

        if (w <= 0 || h <= 0 || target == null) {
            isDark = !isDark
            getSharedPreferences("app", MODE_PRIVATE).edit().putBoolean("dark_mode", isDark).apply()
            applyThemeAndRender(reloadFeed = false)
            return
        }

        isAnimatingTheme = true
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        rootContent.draw(Canvas(bitmap))
        revealOverlay.setImageBitmap(bitmap)
        revealOverlay.visibility = View.VISIBLE

        val loc = IntArray(2)
        target.getLocationInWindow(loc)
        val rootLoc = IntArray(2)
        rootFrame.getLocationInWindow(rootLoc)
        val cx = (loc[0] - rootLoc[0]) + target.width / 2
        val cy = (loc[1] - rootLoc[1]) + target.height / 2
        val maxRadius = hypot(maxOf(cx, w - cx).toDouble(), maxOf(cy, h - cy).toDouble()).toFloat()

        isDark = !isDark
        getSharedPreferences("app", MODE_PRIVATE).edit().putBoolean("dark_mode", isDark).apply()
        applyThemeAndRender(reloadFeed = false)

        rootContent.bringToFront()
        val anim = ViewAnimationUtils.createCircularReveal(rootContent, cx, cy, 0f, maxRadius)
        anim.duration = 420L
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

    // ===================== ROOT LAYOUT =====================

    private fun buildLayout() {
        rootFrame = FrameLayout(this).apply { fitsSystemWindows = true }

        revealOverlay = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_XY
            visibility = View.GONE
        }
        rootFrame.addView(revealOverlay, FrameLayout.LayoutParams(match, match))

        rootContent = FrameLayout(this)
        rootFrame.addView(rootContent, FrameLayout.LayoutParams(match, match))

        pageHost = FrameLayout(this)
        rootContent.addView(pageHost, FrameLayout.LayoutParams(match, match))

        homeContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(14), dp(18), dp(112))
        }
        homePage = ScrollView(this).apply { isVerticalScrollBarEnabled = false; addView(homeContainer) }
        pageHost.addView(homePage, FrameLayout.LayoutParams(match, match))

        notifContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(20), dp(18), dp(112))
        }
        notifPage = ScrollView(this).apply { isVerticalScrollBarEnabled = false; addView(notifContainer) }
        pageHost.addView(notifPage, FrameLayout.LayoutParams(match, match))

        scheduleContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(20), dp(18), dp(112))
        }
        schedulePage = ScrollView(this).apply { isVerticalScrollBarEnabled = false; addView(scheduleContainer) }
        pageHost.addView(schedulePage, FrameLayout.LayoutParams(match, match))

        aiContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(20), dp(18), dp(112))
        }
        aiPage = ScrollView(this).apply { isVerticalScrollBarEnabled = false; addView(aiContainer) }
        pageHost.addView(aiPage, FrameLayout.LayoutParams(match, match))

        val examRefs = buildSubPage("Lịch thi sắp tới", addPlusButton = true, onPlusClick = { showAddExamSheet() }) { showPage(0) }
        examPage = examRefs.first
        examHeaderBar = examRefs.second
        examStatusTv = examRefs.third
        examListBox = examRefs.fourth
        pageHost.addView(examPage, FrameLayout.LayoutParams(match, match))

        val scoreRefs = buildSubPage("Môn học & Điểm") { showPage(0) }
        scorePage = scoreRefs.first
        scoreHeaderBar = scoreRefs.second
        scoreStatusTv = scoreRefs.third
        scoreListBox = scoreRefs.fourth
        pageHost.addView(scorePage, FrameLayout.LayoutParams(match, match))

        val profileRefs = buildSubPage("Thông tin cá nhân") { showPage(0) }
        profilePage = profileRefs.first
        profileHeaderBar = profileRefs.second
        profileStatusTv = profileRefs.third
        profileListBox = profileRefs.fourth
        pageHost.addView(profilePage, FrameLayout.LayoutParams(match, match))

        buildFloatingBottomNav()
        setContentView(rootFrame)
    }

    private data class SubPageRefs(
        val first: LinearLayout,
        val second: LinearLayout,
        val third: TextView,
        val fourth: LinearLayout
    )

    private fun buildSubPage(
        titleText: String,
        addPlusButton: Boolean = false,
        onPlusClick: (() -> Unit)? = null,
        onBack: () -> Unit
    ): SubPageRefs {
        val page = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(14), dp(16), dp(12))
        }
        val btnBack = TextView(this).apply {
            text = "‹"
            textSize = 26f
            gravity = Gravity.CENTER
            setPadding(dp(8), 0, dp(10), dp(2))
            setOnClickListener { onBack() }
        }
        header.addView(btnBack)

        val titleCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, wrap, 1f)
        }
        titleCol.addView(TextView(this).apply {
            text = titleText
            textSize = 19.5f
            setTypeface(null, Typeface.BOLD)
            tag = "sub_title"
        })
        val statusTv = TextView(this).apply {
            textSize = 11.5f
            text = "Chưa đồng bộ"
        }
        titleCol.addView(statusTv)
        header.addView(titleCol)

        if (addPlusButton && onPlusClick != null) {
            val btnAdd = TextView(this).apply {
                text = "+ Thêm"
                textSize = 12f
                setTypeface(null, Typeface.BOLD)
                setPadding(dp(12), dp(7), dp(12), dp(7))
                tag = "sub_add"
                setOnClickListener { onPlusClick() }
            }
            header.addView(btnAdd, LinearLayout.LayoutParams(wrap, wrap).apply { rightMargin = dp(8) })
        }

        val btnSync = TextView(this).apply {
            text = "Đồng bộ"
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            setPadding(dp(12), dp(7), dp(12), dp(7))
            tag = "sub_sync"
            setOnClickListener { startAutoLoginAndSync(showToast = true) }
        }
        header.addView(btnSync)
        page.addView(header)

        val listBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(6), dp(18), dp(112))
        }
        page.addView(ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            addView(listBox)
        }, LinearLayout.LayoutParams(match, 0, 1f))

        return SubPageRefs(page, header, statusTv, listBox)
    }

    private fun styleSubHeader(header: LinearLayout, statusTv: TextView) {
        header.setBackgroundColor(AttioTheme.bg(isDark))
        (header.getChildAt(0) as? TextView)?.setTextColor(AttioTheme.ink(isDark))
        header.findViewWithTag<TextView>("sub_title")?.setTextColor(AttioTheme.ink(isDark))
        statusTv.setTextColor(AttioTheme.muted(isDark))
        header.findViewWithTag<TextView>("sub_sync")?.apply {
            setTextColor(AttioTheme.ink(isDark))
            background = AttioTheme.pillDrawable(this@MainActivity, AttioTheme.surface(isDark), AttioTheme.border(isDark), 18)
        }
        header.findViewWithTag<TextView>("sub_add")?.apply {
            setTextColor(AttioTheme.logoInk(isDark))
            background = AttioTheme.pillDrawable(this@MainActivity, AttioTheme.logoBg(isDark), radiusDp = 18)
        }
    }

    // ===================== FLOATING LIQUID GLASS BOTTOM NAV =====================

    private fun buildFloatingBottomNav() {
        bottomNavRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), 0, dp(16), dp(16))
        }

        glassPillBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(6), dp(6), dp(6), dp(6))
            elevation = dp(10).toFloat()
        }

        val items = listOf(
            "Trang chủ", "Thông báo", "Lịch học", "Học tập AI"
        )
        items.forEachIndexed { idx, label ->
            val cell = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(6), dp(7), dp(6), dp(7))
                setOnClickListener { showPage(idx, animate = true) }
            }
            val iv = ImageView(this).apply { scaleType = ImageView.ScaleType.FIT_CENTER }
            cell.addView(iv, LinearLayout.LayoutParams(dp(20), dp(20)).apply { bottomMargin = dp(2) })
            val tv = TextView(this).apply {
                text = label
                textSize = 10.5f
                maxLines = 1
                gravity = Gravity.CENTER
                ellipsize = TextUtils.TruncateAt.END
            }
            cell.addView(tv)
            glassPillBar.addView(cell, LinearLayout.LayoutParams(0, wrap, 1f))
            navTabViews.add(cell)
            navIcons.add(iv)
            navLabels.add(tv)
        }

        bottomNavRow.addView(glassPillBar, LinearLayout.LayoutParams(0, wrap, 1f).apply { rightMargin = dp(10) })

        btnSearchFab = FrameLayout(this).apply {
            elevation = dp(10).toFloat()
            setOnClickListener { showSearchSheet() }
        }
        searchIconIv = ImageView(this).apply {
            setImageResource(R.drawable.ic_search)
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        btnSearchFab.addView(searchIconIv, FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER))
        bottomNavRow.addView(btnSearchFab, LinearLayout.LayoutParams(dp(58), dp(58)))

        rootContent.addView(bottomNavRow, FrameLayout.LayoutParams(match, wrap, Gravity.BOTTOM))
    }

    private fun updateBottomNavStyles() {
        glassPillBar.background = GradientDrawable().apply {
            cornerRadius = dp(32).toFloat()
            setColor(AttioTheme.glassBg(isDark))
            setStroke(dp(1).coerceAtLeast(1), AttioTheme.glassBorder(isDark))
        }
        btnSearchFab.background = RippleDrawable(
            ColorStateList.valueOf(AttioTheme.ripple(isDark)),
            GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(AttioTheme.glassBg(isDark))
                setStroke(dp(1).coerceAtLeast(1), AttioTheme.glassBorder(isDark))
            },
            GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.WHITE) }
        )
        searchIconIv.setColorFilter(AttioTheme.ink(isDark))

        val iconPairs = listOf(
            R.drawable.ic_home to R.drawable.ic_home_filled,
            R.drawable.ic_bell to R.drawable.ic_bell_filled,
            R.drawable.ic_calendar to R.drawable.ic_calendar_filled,
            R.drawable.ic_sparkles to R.drawable.ic_sparkles_filled
        )

        val activeTabIndex = if (currentPage in 0..3) currentPage else 0
        navTabViews.forEachIndexed { i, cell ->
            val active = i == activeTabIndex
            cell.background = if (active) AttioTheme.pillDrawable(this, AttioTheme.glassActivePill(isDark), radiusDp = 26) else null
            val color = if (active) AttioTheme.ink(isDark) else AttioTheme.muted(isDark)
            navIcons[i].setImageResource(if (active) iconPairs[i].second else iconPairs[i].first)
            navIcons[i].setColorFilter(color)
            navLabels[i].setTextColor(color)
            navLabels[i].setTypeface(null, if (active) Typeface.BOLD else Typeface.NORMAL)
        }
    }

    // ===================== PAGE SWITCHING =====================

    private fun getPageView(page: Int): View = when (page) {
        1 -> notifPage
        2 -> schedulePage
        3 -> aiPage
        4 -> examPage
        5 -> scorePage
        6 -> profilePage
        else -> homePage
    }

    private fun showPage(page: Int, animate: Boolean = true) {
        val oldPage = currentPage
        currentPage = page
        updateBottomNavStyles()

        val allPages = listOf(homePage, notifPage, schedulePage, aiPage, examPage, scorePage, profilePage)
        if (!animate || oldPage == page) {
            allPages.forEachIndexed { idx, v ->
                v.visibility = if (idx == page) View.VISIBLE else View.GONE
                v.alpha = 1f
                v.translationY = 0f
            }
            return
        }

        val oldView = getPageView(oldPage)
        val newView = getPageView(page)
        newView.visibility = View.VISIBLE
        newView.alpha = 0f
        newView.translationY = dp(10).toFloat()
        newView.animate().alpha(1f).translationY(0f).setDuration(200).start()

        oldView.animate().alpha(0f).setDuration(140).withEndAction {
            if (currentPage != oldPage) {
                oldView.visibility = View.GONE
                oldView.alpha = 1f
            }
        }.start()
    }

    // ===================== THEME & FULL RENDER =====================

    private fun applyThemeAndRender(reloadFeed: Boolean) {
        updateSystemBars()
        val bg = AttioTheme.bg(isDark)
        rootFrame.setBackgroundColor(bg)
        rootContent.setBackgroundColor(bg)
        pageHost.setBackgroundColor(bg)
        listOf(homePage, notifPage, schedulePage, aiPage, examPage, scorePage, profilePage).forEach {
            it.setBackgroundColor(bg)
        }

        styleSubHeader(examHeaderBar, examStatusTv)
        styleSubHeader(scoreHeaderBar, scoreStatusTv)
        styleSubHeader(profileHeaderBar, profileStatusTv)

        renderHome()
        renderNotifications(reloadFeed)
        renderScheduleTab()
        renderAiStudyTab()
        renderExamSubPage()
        renderScoreSubPage()
        renderProfileSubPage()
        updateBottomNavStyles()
    }

    private fun sectionLabel(text: String): TextView = TextView(this).apply {
        this.text = text
        textSize = 13.5f
        setTextColor(AttioTheme.muted(isDark))
        setPadding(dp(2), dp(18), 0, dp(10))
    }

    // ===================== LONG-PRESS CONTEXT MENU (PIN / HIDE) =====================

    private fun showItemContextSheet(item: HomeItemDef) {
        val (dialog, sheet) = createStyledBottomSheet()
        val pinned = getPinnedItems()
        val isPinned = pinned.contains(item.id)
        addSheetHeader(sheet, dialog, item.iconRes, item.iconBg, item.title, "Tùy chỉnh hiển thị trên Trang chủ")

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = AttioTheme.cardDrawable(this@MainActivity, isDark, 16)
        }
        card.addView(TextView(this).apply {
            text = if (isPinned) "Bỏ ghim khỏi Yêu thích" else "Ghim lên Yêu thích"
            textSize = 14.5f
            setTextColor(AttioTheme.ink(isDark))
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = AttioTheme.rowRipple(this@MainActivity, isDark, topRound = true, bottomRound = false, radiusDp = 16)
            setOnClickListener {
                val p = getPinnedItems()
                if (isPinned) p.remove(item.id) else p.add(item.id)
                savePinnedItems(p)
                dialog.dismiss()
                renderHome()
                Toast.makeText(this@MainActivity, if (isPinned) "Đã bỏ ghim" else "Đã ghim lên Yêu thích", Toast.LENGTH_SHORT).show()
            }
        })
        card.addView(AttioTheme.hairlineDivider(this, isDark, marginStartDp = 16))
        card.addView(TextView(this).apply {
            text = "Ẩn mục này"
            textSize = 14.5f
            setTextColor(AttioTheme.red)
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = AttioTheme.rowRipple(this@MainActivity, isDark, topRound = false, bottomRound = true, radiusDp = 16)
            setOnClickListener {
                val h = getHiddenItems()
                h.add(item.id)
                saveHiddenItems(h)
                val p = getPinnedItems()
                p.remove(item.id)
                savePinnedItems(p)
                dialog.dismiss()
                renderHome()
                renderProfileSubPage()
                Toast.makeText(this@MainActivity, "Đã ẩn \"${item.title}\". Có thể khôi phục trong Thông tin cá nhân.", Toast.LENGTH_SHORT).show()
            }
        })
        sheet.addView(card)
        dialog.show()
    }

    // ===================== 1. HOME TAB =====================

    private fun renderHome() {
        homeContainer.removeAllViews()

        // Header
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(6), 0, dp(6))
        }

        val brandRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setOnClickListener { showQuickMenuSheet() }
        }
        val logoBox = FrameLayout(this).apply {
            background = GradientDrawable().apply {
                cornerRadius = dp(9).toFloat()
                setColor(AttioTheme.logoBg(isDark))
            }
        }
        logoBox.addView(TextView(this).apply {
            text = "U"
            textSize = 17f
            setTypeface(null, Typeface.BOLD)
            setTextColor(AttioTheme.logoInk(isDark))
            gravity = Gravity.CENTER
        }, FrameLayout.LayoutParams(match, match))
        brandRow.addView(logoBox, LinearLayout.LayoutParams(dp(32), dp(32)).apply { rightMargin = dp(10) })

        brandRow.addView(TextView(this).apply {
            text = "UTEHY"
            textSize = 21f
            setTypeface(null, Typeface.BOLD)
            setTextColor(AttioTheme.ink(isDark))
            letterSpacing = -0.02f
        })
        brandRow.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_chevron_up_down)
            setColorFilter(AttioTheme.muted(isDark))
        }, LinearLayout.LayoutParams(dp(16), dp(16)).apply { leftMargin = dp(4) })
        header.addView(brandRow, LinearLayout.LayoutParams(0, wrap, 1f))

        val themeBtn = FrameLayout(this).apply {
            background = RippleDrawable(
                ColorStateList.valueOf(AttioTheme.ripple(isDark)),
                AttioTheme.pillDrawable(this@MainActivity, AttioTheme.surface(isDark), AttioTheme.border(isDark), 18),
                GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.WHITE) }
            )
            setOnClickListener { toggleThemeWithReveal(this) }
        }
        themeBtn.addView(ImageView(this).apply {
            setImageResource(if (isDark) R.drawable.ic_sun else R.drawable.ic_moon)
            setColorFilter(AttioTheme.ink(isDark))
        }, FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER))
        btnThemeRef = themeBtn
        header.addView(themeBtn, LinearLayout.LayoutParams(dp(34), dp(34)).apply { rightMargin = dp(8) })

        val semPill = TextView(this).apply {
            text = selectedSemester
            textSize = 12.5f
            setTypeface(null, Typeface.BOLD)
            setTextColor(AttioTheme.muted(isDark))
            setPadding(dp(12), dp(7), dp(12), dp(7))
            background = AttioTheme.cardRipple(this@MainActivity, isDark, 18)
            setOnClickListener {
                AlertDialog.Builder(this@MainActivity)
                    .setTitle("Chọn học kỳ")
                    .setItems(semesters.toTypedArray()) { _, which ->
                        selectedSemester = semesters[which]
                        getSharedPreferences("app", MODE_PRIVATE).edit()
                            .putString("selected_semester", selectedSemester).apply()
                        renderHome()
                        renderScheduleTab()
                    }
                    .show()
            }
        }
        header.addView(semPill)
        homeContainer.addView(header)

        // Gần đây (horizontal quick cards)
        homeContainer.addView(sectionLabel("Gần đây"))
        val recentScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
        val recentRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }

        val firstSyncedSubject = getFirstSyncedSubjectName()
        val recentItems = listOf(
            Triple(
                "Đề ôn thi",
                "Học tập AI · $selectedSemester",
                Triple(R.drawable.ic_sparkles_filled, AttioTheme.softTint(isDark, "#EEEBFF", "#251E40"), AttioTheme.purple)
            ) to { showPage(3) },
            Triple(
                firstSyncedSubject ?: "Lịch học hôm nay",
                if (firstSyncedSubject != null) "Môn học đã đồng bộ" else "Chưa đồng bộ",
                Triple(R.drawable.ic_pie_chart, AttioTheme.softTint(isDark, "#F1F2F4", "#232328"), AttioTheme.ink(isDark))
            ) to { showPage(2) },
            Triple(
                "Lịch thi sắp tới",
                "${getAllVisibleExams().size} bài thi",
                Triple(R.drawable.ic_calendar_filled, AttioTheme.softTint(isDark, "#FFF1E6", "#332114"), AttioTheme.orange)
            ) to { showPage(4) }
        )

        recentItems.forEachIndexed { idx, (data, onClick) ->
            val (title, sub, iconSpec) = data
            val (iconRes, iconBg, iconTint) = iconSpec
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(14), dp(14), dp(14), dp(14))
                background = AttioTheme.cardRipple(this@MainActivity, isDark, 16)
                setOnClickListener { onClick() }
            }
            card.addView(
                AttioTheme.squircleIcon(this, iconRes, iconBg, iconTint, sizeDp = 30, iconSizeDp = 16, radiusDp = 8),
                LinearLayout.LayoutParams(dp(30), dp(30)).apply { bottomMargin = dp(18) }
            )
            card.addView(TextView(this).apply {
                text = title
                textSize = 14.5f
                setTypeface(null, Typeface.BOLD)
                setTextColor(AttioTheme.ink(isDark))
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            })
            card.addView(TextView(this).apply {
                text = sub
                textSize = 12f
                setTextColor(AttioTheme.muted(isDark))
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setPadding(0, dp(3), 0, 0)
            })
            recentRow.addView(card, LinearLayout.LayoutParams(dp(162), wrap).apply {
                if (idx < recentItems.lastIndex) rightMargin = dp(10)
            })
        }
        recentScroll.addView(recentRow)
        homeContainer.addView(recentScroll)

        // Yêu thích (pinned items - long press to unpin/hide)
        val hiddenSet = getHiddenItems()
        val pinnedSet = getPinnedItems()
        val allItems = allHomeItems().filter { !hiddenSet.contains(it.id) }
        val pinnedList = allItems.filter { pinnedSet.contains(it.id) }
        val categoryList = allItems.filter { !pinnedSet.contains(it.id) }

        if (pinnedList.isNotEmpty()) {
            homeContainer.addView(sectionLabel("Yêu thích"))
            val favCard = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = AttioTheme.cardDrawable(this@MainActivity, isDark, 16)
            }
            pinnedList.forEachIndexed { idx, item ->
                if (idx > 0) favCard.addView(AttioTheme.hairlineDivider(this, isDark, marginStartDp = 56))
                val trailing = if (item.id == "personal_info") getDisplayStudentName() else ""
                favCard.addView(makeHomeRow(item, trailing, idx == 0, idx == pinnedList.lastIndex))
            }
            homeContainer.addView(favCard)
        }

        // Danh mục (merged: no duplicate Hồ sơ sinh viên, no separate Giảng viên & Lớp!)
        homeContainer.addView(sectionLabel("Danh mục"))
        if (categoryList.isEmpty()) {
            homeContainer.addView(TextView(this).apply {
                text = "Các mục đã được ghim hoặc ẩn. Nhấn giữ thẻ để chỉnh sửa."
                textSize = 13f
                setTextColor(AttioTheme.muted(isDark))
                setPadding(dp(4), dp(8), dp(4), dp(8))
            })
        } else {
            val catCard = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = AttioTheme.cardDrawable(this@MainActivity, isDark, 16)
            }
            categoryList.forEachIndexed { idx, item ->
                if (idx > 0) catCard.addView(AttioTheme.hairlineDivider(this, isDark, marginStartDp = 56))
                val trailing = if (item.id == "personal_info") getDisplayStudentName() else ""
                catCard.addView(makeHomeRow(item, trailing, idx == 0, idx == categoryList.lastIndex))
            }
            homeContainer.addView(catCard)
        }
    }

    private fun makeHomeRow(item: HomeItemDef, trailing: String, isFirst: Boolean, isLast: Boolean): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(14), dp(14), dp(14))
            background = AttioTheme.rowRipple(this@MainActivity, isDark, isFirst, isLast, 16)
            setOnClickListener { openHomeItem(item.id) }
            setOnLongClickListener {
                showItemContextSheet(item)
                true
            }
            addView(
                AttioTheme.squircleIcon(this@MainActivity, item.iconRes, item.iconBg, Color.WHITE, sizeDp = 30, iconSizeDp = 16, radiusDp = 8),
                LinearLayout.LayoutParams(dp(30), dp(30)).apply { rightMargin = dp(12) }
            )
            addView(TextView(this@MainActivity).apply {
                text = item.title
                textSize = 15f
                setTypeface(null, if (trailing.isNotEmpty()) Typeface.BOLD else Typeface.NORMAL)
                setTextColor(AttioTheme.ink(isDark))
                maxLines = 1
            })
            addView(TextView(this@MainActivity).apply {
                text = trailing
                textSize = 12.5f
                setTextColor(AttioTheme.muted(isDark))
                maxLines = 1
                gravity = Gravity.END
                ellipsize = TextUtils.TruncateAt.END
                setPadding(dp(8), 0, dp(6), 0)
            }, LinearLayout.LayoutParams(0, wrap, 1f))
            addView(ImageView(this@MainActivity).apply {
                setImageResource(R.drawable.ic_chevron_right)
                setColorFilter(AttioTheme.subtle(isDark))
            }, LinearLayout.LayoutParams(dp(16), dp(16)))
        }
    }

    private fun getFirstSyncedSubjectName(): String? {
        val raw = getSharedPreferences("app", MODE_PRIVATE).getString("lichhoc_json", "[]") ?: "[]"
        val weeks = try { JSONArray(raw) } catch (_: Exception) { return null }
        for (w in 0 until weeks.length()) {
            val rows = weeks.getJSONObject(w).optJSONArray("rows") ?: continue
            if (rows.length() > 0) {
                val mon = rows.getJSONArray(0).optString(2).trim()
                if (mon.isNotEmpty()) return mon
            }
        }
        return null
    }

    private fun getDisplayStudentName(): String {
        val sp = getSharedPreferences("app", MODE_PRIVATE)
        val name = sp.getString("student_name", "")?.trim().orEmpty()
        if (name.isNotEmpty()) return name
        val msv = sp.getString("student_msv", "")?.trim().orEmpty()
        if (msv.isNotEmpty()) return msv
        val (u, _) = getSavedCredentials()
        return if (u.isNotEmpty()) u else "Chưa đăng nhập"
    }

    private fun getScoreSummary(): JSONObject {
        val raw = getSharedPreferences("app", MODE_PRIVATE).getString("diem_json", "{}") ?: "{}"
        return try { JSONObject(raw).optJSONObject("summary") ?: JSONObject() } catch (_: Exception) { JSONObject() }
    }

    // ===================== 2. NOTIFICATIONS TAB =====================

    private fun renderNotifications(reloadFeed: Boolean) {
        notifContainer.removeAllViews()
        notifContainer.addView(TextView(this).apply {
            text = "Thông báo"
            textSize = 26f
            setTypeface(null, Typeface.BOLD)
            setTextColor(AttioTheme.ink(isDark))
        })

        val chipRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(12), 0, dp(6))
        }
        categories.forEachIndexed { idx, (label, _) ->
            val active = idx == currentCat
            val chip = TextView(this).apply {
                text = label
                textSize = 12.5f
                setTypeface(null, if (active) Typeface.BOLD else Typeface.NORMAL)
                setTextColor(if (active) AttioTheme.logoInk(isDark) else AttioTheme.muted(isDark))
                setPadding(dp(14), dp(7), dp(14), dp(7))
                background = AttioTheme.pillDrawable(
                    this@MainActivity,
                    if (active) AttioTheme.logoBg(isDark) else AttioTheme.surface(isDark),
                    if (active) Color.TRANSPARENT else AttioTheme.border(isDark),
                    18
                )
                setOnClickListener {
                    currentCat = idx
                    renderNotifications(reloadFeed = true)
                }
            }
            chipRow.addView(chip, LinearLayout.LayoutParams(wrap, wrap).apply { rightMargin = dp(8) })
        }
        notifContainer.addView(chipRow)
        notifContainer.addView(sectionLabel("Mới nhất"))

        notifFeedBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        notifContainer.addView(notifFeedBox)

        if (reloadFeed) {
            loadFeed("$base/ThongTin/ThongBao?CatID=${categories[currentCat].second}")
        } else {
            showFeedOrEmpty(lastFeedResult)
        }
    }

    private fun showFeedOrEmpty(result: String?) {
        lastFeedResult = result
        notifFeedBox.removeAllViews()
        val arr = try { JSONArray(result ?: "[]") } catch (_: Exception) { JSONArray() }
        if (arr.length() == 0) {
            val emptyCard = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(20), dp(30), dp(20), dp(30))
                background = AttioTheme.cardDrawable(this@MainActivity, isDark, 16)
            }
            emptyCard.addView(ImageView(this).apply {
                setImageResource(R.drawable.ic_bell)
                setColorFilter(AttioTheme.subtle(isDark))
            }, LinearLayout.LayoutParams(dp(32), dp(32)).apply { bottomMargin = dp(10) })
            emptyCard.addView(TextView(this).apply {
                text = "Chưa có thông báo mới từ cổng trường."
                textSize = 14f
                setTextColor(AttioTheme.muted(isDark))
                gravity = Gravity.CENTER
            })
            notifFeedBox.addView(emptyCard)
            return
        }

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = AttioTheme.cardDrawable(this@MainActivity, isDark, 16)
        }
        val palette = listOf(
            AttioTheme.orange to R.drawable.ic_calendar_filled,
            AttioTheme.purple to R.drawable.ic_sparkles_filled,
            AttioTheme.blue to R.drawable.ic_doc_text,
            AttioTheme.sky to R.drawable.ic_check_circle
        )
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val (bgCol, iconRes) = palette[i % palette.size]
            if (i > 0) card.addView(AttioTheme.hairlineDivider(this, isDark, marginStartDp = 56))
            val title = o.optString("title")
            val date = o.optString("date").ifEmpty { "Phòng Đào tạo UTEHY" }
            val url = o.optString("url")
            card.addView(makeNotifRow(iconRes, bgCol, title, date, unread = i < 2, isFirst = i == 0, isLast = i == arr.length() - 1) {
                if (url.isNotEmpty()) openWeb(title, url, false, "lichhoc")
            })
        }
        notifFeedBox.addView(card)
    }

    private fun makeNotifRow(
        iconRes: Int, iconBg: Int, title: String, time: String,
        unread: Boolean, isFirst: Boolean, isLast: Boolean, onClick: () -> Unit
    ): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.TOP
            setPadding(dp(14), dp(14), dp(14), dp(14))
            background = AttioTheme.rowRipple(this@MainActivity, isDark, isFirst, isLast, 16)
            setOnClickListener { onClick() }
        }
        row.addView(
            AttioTheme.squircleIcon(this, iconRes, iconBg, Color.WHITE, sizeDp = 30, iconSizeDp = 16, radiusDp = 8),
            LinearLayout.LayoutParams(dp(30), dp(30)).apply { rightMargin = dp(12); topMargin = dp(2) }
        )
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val titleRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        titleRow.addView(TextView(this).apply {
            text = title
            textSize = 14.5f
            setTypeface(null, Typeface.BOLD)
            setTextColor(AttioTheme.ink(isDark))
            maxLines = 3
            ellipsize = TextUtils.TruncateAt.END
        }, LinearLayout.LayoutParams(0, wrap, 1f))
        if (unread) {
            titleRow.addView(View(this).apply {
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(AttioTheme.blue) }
            }, LinearLayout.LayoutParams(dp(7), dp(7)).apply { leftMargin = dp(8) })
        }
        col.addView(titleRow)
        col.addView(TextView(this).apply {
            text = time
            textSize = 12f
            setTextColor(AttioTheme.subtle(isDark))
            setPadding(0, dp(4), 0, 0)
        })
        row.addView(col, LinearLayout.LayoutParams(0, wrap, 1f))
        return row
    }

    private fun loadFeed(url: String) {
        val token = ++loadToken
        showFeedOrEmpty(lastFeedResult)

        val w = WebView(this)
        w.settings.javaScriptEnabled = true
        w.settings.domStorageEnabled = true
        w.visibility = View.INVISIBLE
        rootContent.addView(w, FrameLayout.LayoutParams(1, 1))
        var done = false

        w.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, u: String?) {
                if (done) return
                done = true
                view?.evaluateJavascript(jsNews) { result ->
                    if (token == loadToken) showFeedOrEmpty(result)
                    rootContent.removeView(w)
                    w.destroy()
                }
            }

            override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
                if (done || request?.isForMainFrame != true) return
                done = true
                rootContent.removeView(w)
                w.destroy()
            }

            override fun onReceivedSslError(view: WebView?, handler: SslErrorHandler?, error: android.net.http.SslError?) {
                handler?.cancel()
                if (done) return
                done = true
                rootContent.removeView(w)
                w.destroy()
            }
        }
        w.loadUrl(url)
    }

    // ===================== 3. SCHEDULE TAB (SHARP COLOR SPLIT DAY INDICATORS) =====================

    private fun examDayKeys(): Set<String> {
        val out = mutableSetOf<String>()
        val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
        getAllVisibleExams().forEach { exam ->
            val raw = exam.examDate.trim()
            val matchDate = Regex("\\d{1,2}/\\d{1,2}/\\d{4}").find(raw)?.value
            if (matchDate != null) {
                try {
                    val d = sdf.parse(matchDate)
                    if (d != null) {
                        val cal = Calendar.getInstance().apply { time = d }
                        val key = when (cal.get(Calendar.DAY_OF_WEEK)) {
                            Calendar.MONDAY -> "2"
                            Calendar.TUESDAY -> "3"
                            Calendar.WEDNESDAY -> "4"
                            Calendar.THURSDAY -> "5"
                            Calendar.FRIDAY -> "6"
                            Calendar.SATURDAY -> "7"
                            Calendar.SUNDAY -> "CN"
                            else -> ""
                        }
                        if (key.isNotEmpty()) out.add(key)
                    }
                } catch (_: Exception) {
                }
            }
        }
        return out
    }

    private fun makeDayPillDrawable(hasClass: Boolean, hasExam: Boolean, selected: Boolean): Drawable {
        val radius = dp(16).toFloat()
        val strokeW = if (selected) dp(2).coerceAtLeast(2) else 0
        val strokeCol = if (isDark) Color.WHITE else Color.parseColor("#111114")

        if (hasClass && hasExam) {
            return SplitPillDrawable(colorClassBlue, colorExamRed, radius, strokeW, strokeCol)
        }
        val fill = when {
            hasClass -> colorClassBlue
            hasExam -> colorExamRed
            else -> AttioTheme.surface(isDark)
        }
        val border = if (selected) strokeCol else if (!hasClass && !hasExam) AttioTheme.border(isDark) else Color.TRANSPARENT
        return GradientDrawable().apply {
            cornerRadius = radius
            setColor(fill)
            if (selected) setStroke(strokeW, strokeCol) else if (border != Color.TRANSPARENT) setStroke(dp(1).coerceAtLeast(1), border)
        }
    }

    private class SplitPillDrawable(
        private val leftColor: Int,
        private val rightColor: Int,
        private val radius: Float,
        private val strokeWidth: Int,
        private val strokeColor: Int
    ) : Drawable() {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val clipPath = Path()
        private val rect = RectF()

        override fun draw(canvas: Canvas) {
            rect.set(bounds)
            val half = rect.left + rect.width() / 2f
            canvas.save()
            clipPath.reset()
            clipPath.addRoundRect(rect, radius, radius, Path.Direction.CW)
            canvas.clipPath(clipPath)

            paint.style = Paint.Style.FILL
            paint.color = leftColor
            canvas.drawRect(rect.left, rect.top, half, rect.bottom, paint)

            paint.color = rightColor
            canvas.drawRect(half, rect.top, rect.right, rect.bottom, paint)
            canvas.restore()

            if (strokeWidth > 0) {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = strokeWidth.toFloat()
                paint.color = strokeColor
                val inset = strokeWidth / 2f
                rect.inset(inset, inset)
                canvas.drawRoundRect(rect, radius, radius, paint)
            }
        }

        override fun setAlpha(alpha: Int) { paint.alpha = alpha }
        override fun setColorFilter(colorFilter: ColorFilter?) { paint.colorFilter = colorFilter }
        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }

    private fun renderScheduleTab() {
        scheduleContainer.removeAllViews()

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val titleCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        titleCol.addView(TextView(this).apply {
            text = "Lịch học"
            textSize = 26f
            setTypeface(null, Typeface.BOLD)
            setTextColor(AttioTheme.ink(isDark))
        })
        val lastTime = getSharedPreferences("app", MODE_PRIVATE).getString("lichhoc_time", "") ?: ""
        titleCol.addView(TextView(this).apply {
            text = if (lastTime.isNotEmpty()) "Học kỳ $selectedSemester · $lastTime" else "Học kỳ $selectedSemester"
            textSize = 13f
            setTextColor(AttioTheme.muted(isDark))
            setPadding(0, dp(3), 0, 0)
        })
        header.addView(titleCol, LinearLayout.LayoutParams(0, wrap, 1f))
        header.addView(TextView(this).apply {
            text = "Đồng bộ"
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            setTextColor(AttioTheme.ink(isDark))
            setPadding(dp(12), dp(6), dp(12), dp(6))
            background = AttioTheme.pillDrawable(this@MainActivity, AttioTheme.surface(isDark), AttioTheme.border(isDark), 18)
            setOnClickListener { startAutoLoginAndSync(showToast = true) }
        })
        scheduleContainer.addView(header, LinearLayout.LayoutParams(match, wrap).apply { bottomMargin = dp(12) })

        val raw = getSharedPreferences("app", MODE_PRIVATE).getString("lichhoc_json", "[]") ?: "[]"
        val weeks = try { JSONArray(raw) } catch (_: Exception) { JSONArray() }
        val examDays = examDayKeys()

        if (weeks.length() == 0) {
            val empty = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(20), dp(32), dp(20), dp(32))
                background = AttioTheme.cardDrawable(this@MainActivity, isDark, 16)
            }
            empty.addView(ImageView(this).apply {
                setImageResource(R.drawable.ic_calendar)
                setColorFilter(AttioTheme.subtle(isDark))
            }, LinearLayout.LayoutParams(dp(34), dp(34)).apply { bottomMargin = dp(10) })
            empty.addView(TextView(this).apply {
                text = "Chưa có dữ liệu lịch học. Nhấn Đồng bộ để tải từ cổng trường UTEHY."
                textSize = 14f
                setTextColor(AttioTheme.muted(isDark))
                gravity = Gravity.CENTER
            })
            scheduleContainer.addView(empty)
            return
        }

        if (selectedWeekIndex >= weeks.length()) selectedWeekIndex = 0
        val currentWeek = weeks.getJSONObject(selectedWeekIndex)
        val weekTitle = currentWeek.optString("tuan", "Tuần ${selectedWeekIndex + 1}")

        // Week selector
        val weekBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(6), dp(8), dp(6))
            background = AttioTheme.cardDrawable(this@MainActivity, isDark, 14)
        }
        weekBar.addView(TextView(this).apply {
            text = "‹"
            textSize = 22f
            setTextColor(if (selectedWeekIndex > 0) AttioTheme.ink(isDark) else AttioTheme.subtle(isDark))
            setPadding(dp(12), 0, dp(12), dp(2))
            setOnClickListener {
                if (selectedWeekIndex > 0) {
                    selectedWeekIndex--; selectedDayFilter = "ALL"; renderScheduleTab()
                }
            }
        })
        weekBar.addView(TextView(this).apply {
            text = "$weekTitle  ▾"
            textSize = 13.5f
            setTypeface(null, Typeface.BOLD)
            setTextColor(AttioTheme.ink(isDark))
            gravity = Gravity.CENTER
            setOnClickListener {
                val titles = Array(weeks.length()) { i -> weeks.getJSONObject(i).optString("tuan", "Tuần ${i + 1}") }
                AlertDialog.Builder(this@MainActivity).setTitle("Chọn tuần").setItems(titles) { _, which ->
                    selectedWeekIndex = which; selectedDayFilter = "ALL"; renderScheduleTab()
                }.show()
            }
        }, LinearLayout.LayoutParams(0, wrap, 1f))
        weekBar.addView(TextView(this).apply {
            text = "›"
            textSize = 22f
            setTextColor(if (selectedWeekIndex < weeks.length() - 1) AttioTheme.ink(isDark) else AttioTheme.subtle(isDark))
            setPadding(dp(12), 0, dp(12), dp(2))
            setOnClickListener {
                if (selectedWeekIndex < weeks.length() - 1) {
                    selectedWeekIndex++; selectedDayFilter = "ALL"; renderScheduleTab()
                }
            }
        })
        scheduleContainer.addView(weekBar, LinearLayout.LayoutParams(match, wrap).apply { bottomMargin = dp(10) })

        val rows = currentWeek.getJSONArray("rows")
        val dayMap = linkedMapOf<String, MutableList<JSONArray>>()
        for (r in 0 until rows.length()) {
            val c = rows.getJSONArray(r)
            val thuRaw = c.optString(0).trim().ifEmpty { "Khác" }
            val key = if (thuRaw.equals("8", true) || thuRaw.contains("CN", true)) "CN" else thuRaw
            dayMap.getOrPut(key) { mutableListOf() }.add(c)
        }

        // Color Legend
        val legend = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2), 0, 0, dp(8))
        }
        fun addLegendDot(color: Int, text: String) {
            legend.addView(View(this).apply {
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(color) }
            }, LinearLayout.LayoutParams(dp(8), dp(8)).apply { rightMargin = dp(5) })
            legend.addView(TextView(this).apply {
                this.text = text
                textSize = 11.5f
                setTextColor(AttioTheme.muted(isDark))
                setPadding(0, 0, dp(14), 0)
            })
        }
        addLegendDot(colorClassBlue, "Lịch học")
        addLegendDot(colorExamRed, "Lịch thi")
        scheduleContainer.addView(legend)

        // Day filter bar (T2 -> CN with blue / red / sharp 50-50 split!)
        val dayScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
        val dayRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val dayKeys = listOf("ALL" to "Tất cả", "2" to "T2", "3" to "T3", "4" to "T4", "5" to "T5", "6" to "T6", "7" to "T7", "CN" to "CN")
        dayKeys.forEach { (k, lbl) ->
            val selected = selectedDayFilter == k
            val hasClass = k != "ALL" && dayMap.containsKey(k)
            val hasExam = k != "ALL" && examDays.contains(k)
            val pill = TextView(this).apply {
                text = lbl
                textSize = 12.5f
                setTypeface(null, if (selected || hasClass || hasExam) Typeface.BOLD else Typeface.NORMAL)
                setTextColor(
                    when {
                        k == "ALL" -> if (selected) AttioTheme.logoInk(isDark) else AttioTheme.muted(isDark)
                        hasClass || hasExam -> Color.WHITE
                        else -> AttioTheme.muted(isDark)
                    }
                )
                setPadding(dp(14), dp(8), dp(14), dp(8))
                background = if (k == "ALL") {
                    AttioTheme.pillDrawable(
                        this@MainActivity,
                        if (selected) AttioTheme.logoBg(isDark) else AttioTheme.surface(isDark),
                        if (selected) Color.TRANSPARENT else AttioTheme.border(isDark),
                        16
                    )
                } else {
                    makeDayPillDrawable(hasClass, hasExam, selected)
                }
                setOnClickListener { selectedDayFilter = k; renderScheduleTab() }
            }
            dayRow.addView(pill, LinearLayout.LayoutParams(wrap, wrap).apply { rightMargin = dp(7) })
        }
        dayScroll.addView(dayRow)
        scheduleContainer.addView(dayScroll, LinearLayout.LayoutParams(match, wrap).apply { bottomMargin = dp(12) })

        val keysToShow = if (selectedDayFilter == "ALL") dayMap.keys.toList() else listOfNotNull(selectedDayFilter.takeIf { dayMap.containsKey(it) })
        if (keysToShow.isEmpty()) {
            scheduleContainer.addView(TextView(this).apply {
                text = "Không có lịch học trong ngày đã chọn."
                textSize = 13.5f
                setTextColor(AttioTheme.muted(isDark))
                setPadding(dp(4), dp(16), dp(4), dp(16))
            })
        } else {
            val accentColors = listOf(colorClassBlue, AttioTheme.purple, AttioTheme.orange, AttioTheme.teal)
            var colorIdx = 0
            for (dayKey in keysToShow) {
                val dayLabel = if (dayKey == "CN") "Chủ nhật" else if (dayKey.all { it.isDigit() }) "Thứ $dayKey" else dayKey
                scheduleContainer.addView(sectionLabel(dayLabel))
                dayMap[dayKey]?.forEach { c ->
                    val tiet = c.optString(1).ifEmpty { "Trong ngày" }
                    val mon = c.optString(2).ifEmpty { "Chưa rõ môn" }
                    val phong = c.optString(3)
                    val gv = c.optString(4)
                    val meta = listOf(phong, gv).filter { it.isNotEmpty() }.joinToString(" · ")
                    scheduleContainer.addView(
                        makeScheduleAccentCard(accentColors[colorIdx % accentColors.size], "Tiết $tiet", mon, meta),
                        LinearLayout.LayoutParams(match, wrap).apply { bottomMargin = dp(10) }
                    )
                    colorIdx++
                }
            }
        }
    }

    private fun makeScheduleAccentCard(accentColor: Int, time: String, title: String, meta: String): LinearLayout {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(14), dp(14), dp(16), dp(14))
            background = AttioTheme.cardDrawable(this@MainActivity, isDark, 16)
        }
        card.addView(View(this).apply {
            background = GradientDrawable().apply { cornerRadius = dp(3).toFloat(); setColor(accentColor) }
        }, LinearLayout.LayoutParams(dp(3), match).apply { rightMargin = dp(12) })

        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(TextView(this).apply {
            text = time
            textSize = 12.5f
            setTextColor(AttioTheme.muted(isDark))
        })
        col.addView(TextView(this).apply {
            text = title
            textSize = 15.5f
            setTypeface(null, Typeface.BOLD)
            setTextColor(AttioTheme.ink(isDark))
            setPadding(0, dp(3), 0, dp(3))
        })
        if (meta.isNotEmpty()) {
            col.addView(TextView(this).apply {
                text = meta
                textSize = 12.5f
                setTextColor(AttioTheme.muted(isDark))
                setLineSpacing(dp(2).toFloat(), 1f)
            })
        }
        card.addView(col, LinearLayout.LayoutParams(0, wrap, 1f))
        return card
    }

    // ===================== 4. AI STUDY TAB (ZERO FAKE DATA + EMPTY STATE) =====================

    private fun renderAiStudyTab() {
        aiContainer.removeAllViews()
        aiContainer.addView(TextView(this).apply {
            text = "Học tập AI"
            textSize = 26f
            setTypeface(null, Typeface.BOLD)
            setTextColor(AttioTheme.ink(isDark))
        })
        aiContainer.addView(TextView(this).apply {
            text = "Trợ lý luyện đề và tóm tắt bài giảng cho sinh viên UTEHY."
            textSize = 14f
            setTextColor(AttioTheme.muted(isDark))
            setPadding(0, dp(5), 0, dp(4))
        })

        aiContainer.addView(sectionLabel("Công cụ nhanh"))
        val toolsCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = AttioTheme.cardDrawable(this@MainActivity, isDark, 16)
        }
        val tools = listOf(
            Triple("Tạo đề trắc nghiệm tự động", R.drawable.ic_sparkles_filled, AttioTheme.purple) to { showAiInputToolSheet("Tạo đề trắc nghiệm tự động", R.drawable.ic_sparkles_filled, AttioTheme.purple, "Tạo đề") },
            Triple("Flashcard ôn tập ngắt quãng", R.drawable.ic_flashcards, AttioTheme.blue) to { showAiInputToolSheet("Flashcard ôn tập ngắt quãng", R.drawable.ic_flashcards, AttioTheme.blue, "Tạo Flashcard") },
            Triple("Tóm tắt slide bài giảng", R.drawable.ic_doc_text, AttioTheme.orange) to { showAiInputToolSheet("Tóm tắt slide bài giảng", R.drawable.ic_doc_text, AttioTheme.orange, "Tóm tắt ngay") }
        )
        tools.forEachIndexed { idx, (spec, onClick) ->
            val (label, iconRes, iconBg) = spec
            if (idx > 0) toolsCard.addView(AttioTheme.hairlineDivider(this, isDark, marginStartDp = 56))
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(14), dp(14), dp(14), dp(14))
                background = AttioTheme.rowRipple(this@MainActivity, isDark, idx == 0, idx == tools.lastIndex, 16)
                setOnClickListener { onClick() }
            }
            row.addView(
                AttioTheme.squircleIcon(this, iconRes, iconBg, Color.WHITE, sizeDp = 30, iconSizeDp = 16, radiusDp = 8),
                LinearLayout.LayoutParams(dp(30), dp(30)).apply { rightMargin = dp(12) }
            )
            row.addView(TextView(this).apply {
                text = label
                textSize = 15f
                setTextColor(AttioTheme.ink(isDark))
            }, LinearLayout.LayoutParams(0, wrap, 1f))
            row.addView(ImageView(this).apply {
                setImageResource(R.drawable.ic_chevron_right)
                setColorFilter(AttioTheme.subtle(isDark))
            }, LinearLayout.LayoutParams(dp(16), dp(16)))
            toolsCard.addView(row)
        }
        aiContainer.addView(toolsCard)
    }

    private fun showAiInputToolSheet(title: String, iconRes: Int, accent: Int, actionLabel: String) {
        val (dialog, sheet) = createStyledBottomSheet()
        addSheetHeader(sheet, dialog, iconRes, accent, title, "Tải file hoặc dán nội dung bài học")

        var attachedFileName = ""
        val emptyBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(18), dp(16), dp(18))
            background = AttioTheme.cardDrawable(this@MainActivity, isDark, 14)
        }
        emptyBox.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_doc_text)
            setColorFilter(AttioTheme.subtle(isDark))
        }, LinearLayout.LayoutParams(dp(28), dp(28)).apply { bottomMargin = dp(8) })
        val emptyTv = TextView(this).apply {
            text = "Chưa có tài liệu. Hãy tải file (.txt / .pdf) hoặc dán nội dung bài học vào để bắt đầu."
            textSize = 13f
            setTextColor(AttioTheme.muted(isDark))
            gravity = Gravity.CENTER
            setLineSpacing(dp(2).toFloat(), 1f)
        }
        emptyBox.addView(emptyTv)
        sheet.addView(emptyBox, LinearLayout.LayoutParams(match, wrap).apply { bottomMargin = dp(10) })

        val btnPick = TextView(this).apply {
            text = "Tải file (.txt / .pdf)"
            textSize = 13.5f
            setTypeface(null, Typeface.BOLD)
            setTextColor(AttioTheme.ink(isDark))
            gravity = Gravity.CENTER
            setPadding(0, dp(10), 0, dp(10))
            background = AttioTheme.cardRipple(this@MainActivity, isDark, 12)
        }
        sheet.addView(btnPick, LinearLayout.LayoutParams(match, wrap).apply { bottomMargin = dp(10) })

        val etInput = EditText(this).apply {
            hint = "Dán nội dung bài học / slide tại đây..."
            textSize = 14f
            minLines = 3
            gravity = Gravity.TOP
            setTextColor(AttioTheme.ink(isDark))
            setHintTextColor(AttioTheme.subtle(isDark))
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = AttioTheme.cardDrawable(this@MainActivity, isDark, 14)
        }
        sheet.addView(etInput, LinearLayout.LayoutParams(match, wrap).apply { bottomMargin = dp(10) })

        val btnRun = TextView(this).apply {
            text = actionLabel
            textSize = 14.5f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(0, dp(12), 0, dp(12))
            background = AttioTheme.pillDrawable(this@MainActivity, accent, radiusDp = 14)
            isEnabled = false
            alpha = 0.4f
        }
        val outputBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            setPadding(dp(14), dp(14), dp(14), dp(14))
            background = AttioTheme.cardDrawable(this@MainActivity, isDark, 14)
        }
        val outputTv = TextView(this).apply {
            textSize = 13.5f
            setTextColor(AttioTheme.ink(isDark))
            setLineSpacing(dp(3).toFloat(), 1f)
        }
        outputBox.addView(outputTv)

        fun updateActionState() {
            val ready = etInput.text.toString().isNotBlank() || attachedFileName.isNotEmpty()
            btnRun.isEnabled = ready
            btnRun.alpha = if (ready) 1f else 0.4f
        }

        etInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { updateActionState() }
            override fun afterTextChanged(s: Editable?) {}
        })

        btnPick.setOnClickListener {
            pendingDocCallback = { name, text ->
                attachedFileName = name
                emptyTv.text = "Đã đính kèm: $name"
                if (text.isNotBlank()) etInput.setText(text.take(4000))
                updateActionState()
            }
            docPickerLauncher.launch(arrayOf("text/plain", "application/pdf"))
        }

        btnRun.setOnClickListener {
            val raw = etInput.text.toString().trim()
            if (raw.isEmpty()) {
                outputBox.visibility = View.VISIBLE
                outputTv.text = "Đã nhận file $attachedFileName. Vui lòng dán đoạn nội dung văn bản từ file để xử lý trực tiếp trên thiết bị."
                return@setOnClickListener
            }
            val sentences = raw.split(Regex("[.\\n!?]+")).map { it.trim() }.filter { it.length > 8 }
            outputBox.visibility = View.VISIBLE
            outputTv.text = when (actionLabel) {
                "Tạo đề" -> sentences.take(5).mapIndexed { i, s -> "Câu ${i + 1}: Hãy giải thích ý chính sau?\n→ $s" }.joinToString("\n\n").ifEmpty { raw }
                "Tạo Flashcard" -> sentences.take(5).mapIndexed { i, s -> "Thẻ ${i + 1}:\n• Mặt trước: Ý chính #${i + 1}\n• Mặt sau: $s" }.joinToString("\n\n").ifEmpty { raw }
                else -> sentences.take(5).mapIndexed { i, s -> "• Ý chính ${i + 1}: $s" }.joinToString("\n").ifEmpty { "• $raw" }
            }
        }

        sheet.addView(btnRun, LinearLayout.LayoutParams(match, wrap).apply { bottomMargin = dp(10) })
        sheet.addView(outputBox)
        dialog.show()
    }

    // ===================== 5. PERSONAL INFO + CLASS & LECTURERS SUB-PAGE =====================

    private fun extractDistinctTeachersFromSchedule(): List<TeacherEntry> {
        val raw = getSharedPreferences("app", MODE_PRIVATE).getString("lichhoc_json", "[]") ?: "[]"
        val weeks = try { JSONArray(raw) } catch (_: Exception) { return emptyList() }
        val seen = linkedSetOf<String>()
        val out = mutableListOf<TeacherEntry>()
        for (w in 0 until weeks.length()) {
            val rows = weeks.getJSONObject(w).optJSONArray("rows") ?: continue
            for (r in 0 until rows.length()) {
                val c = rows.getJSONArray(r)
                val mon = c.optString(2).trim()
                val gv = c.optString(4).trim()
                if (gv.isEmpty()) continue
                val key = "${gv.lowercase()}|${mon.lowercase()}"
                if (seen.add(key)) {
                    out.add(TeacherEntry(teacherName = gv, subjectName = mon))
                }
            }
        }
        return out
    }

    private fun renderProfileSubPage() {
        val sp = getSharedPreferences("app", MODE_PRIVATE)
        val syncTime = sp.getString("profile_time", "") ?: ""
        profileStatusTv.text = if (syncTime.isEmpty()) "Chưa đồng bộ" else "Cập nhật: $syncTime"
        profileListBox.removeAllViews()

        val summary = getScoreSummary()
        val hoTen = sp.getString("student_name", "")?.trim().orEmpty().ifEmpty { "Chưa cập nhật" }
        val maSv = sp.getString("student_msv", "")?.trim().orEmpty()
            .ifEmpty { summary.optString("msv").trim() }
            .ifEmpty { getSavedCredentials().first }
            .ifEmpty { "Chưa cập nhật" }
        val maLop = sp.getString("student_class", "")?.trim().orEmpty().ifEmpty { "Chưa cập nhật" }
        val chucVu = sp.getString("student_role", "")?.trim().orEmpty().ifEmpty { "Chưa cập nhật" }
        val gpa = summary.optString("tbcTl4").trim().let { if (it.isNotEmpty()) "$it / 4.00" else "Chưa cập nhật" }
        val tc = summary.optString("tcTl").trim().let { if (it.isNotEmpty()) "$it TC" else "Chưa cập nhật" }

        // Main Profile Card
        val infoCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = AttioTheme.cardDrawable(this@MainActivity, isDark, 16)
        }
        val fields = listOf(
            Triple("Họ và tên", hoTen, false),
            Triple("Mã sinh viên", maSv, false),
            Triple("Mã lớp hành chính", maLop, false),
            Triple("Chức vụ (chạm để sửa)", chucVu, true),
            Triple("GPA tích lũy", gpa, false),
            Triple("Số tín chỉ tích lũy", tc, false)
        )
        fields.forEachIndexed { idx, (label, value, editable) ->
            if (idx > 0) infoCard.addView(AttioTheme.hairlineDivider(this, isDark, marginStartDp = 16))
            val r = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(16), dp(13), dp(16), dp(13))
                if (editable) {
                    background = AttioTheme.rowRipple(this@MainActivity, isDark, false, false, 16)
                    setOnClickListener { showEditRoleDialog() }
                }
            }
            r.addView(TextView(this).apply {
                text = label
                textSize = 13.5f
                setTextColor(AttioTheme.muted(isDark))
            }, LinearLayout.LayoutParams(0, wrap, 1f))
            r.addView(TextView(this).apply {
                text = value
                textSize = 14f
                setTypeface(null, Typeface.BOLD)
                setTextColor(if (editable) AttioTheme.blue else AttioTheme.ink(isDark))
                gravity = Gravity.END
            })
            infoCard.addView(r)
        }
        profileListBox.addView(infoCard, LinearLayout.LayoutParams(match, wrap).apply { bottomMargin = dp(12) })

        // Action Buttons (Account + Restore hidden items)
        val btnRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val (savedUser, _) = getSavedCredentials()
        btnRow.addView(TextView(this).apply {
            text = if (savedUser.isEmpty()) "Đăng nhập cổng SV" else "Đổi tài khoản"
            textSize = 13.5f
            setTypeface(null, Typeface.BOLD)
            setTextColor(AttioTheme.logoInk(isDark))
            gravity = Gravity.CENTER
            setPadding(0, dp(12), 0, dp(12))
            background = AttioTheme.pillDrawable(this@MainActivity, AttioTheme.logoBg(isDark), radiusDp = 14)
            setOnClickListener { askCredentials(firstRun = false) }
        }, LinearLayout.LayoutParams(0, wrap, 1f).apply { rightMargin = dp(8) })

        val hiddenCount = getHiddenItems().size
        btnRow.addView(TextView(this).apply {
            text = if (hiddenCount > 0) "Hiện lại mục đã ẩn ($hiddenCount)" else "Không có mục ẩn"
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
            setTextColor(if (hiddenCount > 0) AttioTheme.ink(isDark) else AttioTheme.subtle(isDark))
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(12), dp(8), dp(12))
            background = AttioTheme.cardRipple(this@MainActivity, isDark, 14)
            isEnabled = hiddenCount > 0
            setOnClickListener {
                saveHiddenItems(emptySet())
                renderHome()
                renderProfileSubPage()
                Toast.makeText(this@MainActivity, "Đã hiện lại tất cả các mục!", Toast.LENGTH_SHORT).show()
            }
        }, LinearLayout.LayoutParams(0, wrap, 1f))
        profileListBox.addView(btnRow, LinearLayout.LayoutParams(match, wrap).apply { bottomMargin = dp(6) })

        // Integrated Section: Lớp & Giảng viên phụ trách
        profileListBox.addView(sectionLabel("Lớp & Giảng viên phụ trách"))
        val classCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = AttioTheme.cardDrawable(this@MainActivity, isDark, 16)
        }
        val classRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(13), dp(16), dp(13))
        }
        classRow.addView(TextView(this).apply {
            text = "Mã lớp hành chính"
            textSize = 13.5f
            setTextColor(AttioTheme.muted(isDark))
        }, LinearLayout.LayoutParams(0, wrap, 1f))
        classRow.addView(TextView(this).apply {
            text = maLop
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
            setTextColor(AttioTheme.ink(isDark))
        })
        classCard.addView(classRow)

        val teachers = extractDistinctTeachersFromSchedule()
        if (teachers.isEmpty()) {
            classCard.addView(AttioTheme.hairlineDivider(this, isDark, marginStartDp = 16))
            classCard.addView(TextView(this).apply {
                text = "Chưa có dữ liệu giảng viên. Nhấn Đồng bộ để trích xuất từ Lịch học."
                textSize = 13f
                setTextColor(AttioTheme.muted(isDark))
                setPadding(dp(16), dp(13), dp(16), dp(13))
            })
        } else {
            teachers.forEach { t ->
                classCard.addView(AttioTheme.hairlineDivider(this, isDark, marginStartDp = 16))
                val r = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(16), dp(12), dp(16), dp(12))
                }
                r.addView(TextView(this).apply {
                    text = t.teacherName
                    textSize = 14.5f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(AttioTheme.ink(isDark))
                })
                if (t.subjectName.isNotEmpty()) {
                    r.addView(TextView(this).apply {
                        text = t.subjectName
                        textSize = 12.5f
                        setTextColor(AttioTheme.muted(isDark))
                    })
                }
                classCard.addView(r)
            }
        }
        profileListBox.addView(classCard)
    }

    private fun showEditRoleDialog() {
        val sp = getSharedPreferences("app", MODE_PRIVATE)
        val input = EditText(this).apply {
            hint = "Ví dụ: Sinh viên, Lớp trưởng, Bí thư..."
            setText(sp.getString("student_role", "") ?: "")
            setPadding(dp(16), dp(12), dp(16), dp(12))
        }
        val wrapBox = FrameLayout(this).apply {
            setPadding(dp(20), dp(8), dp(20), 0)
            addView(input)
        }
        AlertDialog.Builder(this)
            .setTitle("Chỉnh sửa chức vụ")
            .setView(wrapBox)
            .setPositiveButton("Lưu") { _, _ ->
                sp.edit().putString("student_role", input.text.toString().trim()).apply()
                renderProfileSubPage()
            }
            .setNegativeButton("Hủy", null)
            .show()
    }

    // ===================== 6. EXAMS SUB-PAGE (ADD / DELETE MANUAL & PORTAL EXAMS) =====================

    private fun renderExamSubPage() {
        val prefs = getSharedPreferences("app", MODE_PRIVATE)
        val lastTime = prefs.getString("lichthi_time", "") ?: ""
        examStatusTv.text = if (lastTime.isEmpty()) "Chưa đồng bộ cổng trường" else "Cập nhật: $lastTime"
        examListBox.removeAllViews()

        val exams = getAllVisibleExams()
        if (exams.isEmpty()) {
            val empty = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(20), dp(32), dp(20), dp(32))
                background = AttioTheme.cardDrawable(this@MainActivity, isDark, 16)
            }
            empty.addView(ImageView(this).apply {
                setImageResource(R.drawable.ic_calendar)
                setColorFilter(AttioTheme.subtle(isDark))
            }, LinearLayout.LayoutParams(dp(34), dp(34)).apply { bottomMargin = dp(10) })
            empty.addView(TextView(this).apply {
                text = "Chưa có lịch thi nào. Nhấn \"+ Thêm\" hoặc \"Đồng bộ\" ở góc trên."
                textSize = 14f
                setTextColor(AttioTheme.muted(isDark))
                gravity = Gravity.CENTER
            })
            examListBox.addView(empty)
            return
        }

        exams.forEach { exam ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(14), dp(14), dp(10), dp(14))
                background = AttioTheme.cardDrawable(this@MainActivity, isDark, 16)
            }
            val barColor = if (exam.examType.contains("Giữa", ignoreCase = true)) AttioTheme.orange else colorExamRed
            card.addView(View(this).apply {
                background = GradientDrawable().apply { cornerRadius = dp(3).toFloat(); setColor(barColor) }
            }, LinearLayout.LayoutParams(dp(3), dp(52)).apply { rightMargin = dp(12) })

            val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            val topMeta = listOf(exam.examDate, exam.examTime, exam.examType).filter { it.isNotEmpty() }.joinToString(" · ")
            col.addView(TextView(this).apply {
                text = topMeta
                textSize = 12f
                setTextColor(AttioTheme.muted(isDark))
            })
            col.addView(TextView(this).apply {
                text = exam.subjectName
                textSize = 15f
                setTypeface(null, Typeface.BOLD)
                setTextColor(AttioTheme.ink(isDark))
                setPadding(0, dp(2), 0, dp(2))
            })
            if (exam.room.isNotEmpty()) {
                col.addView(TextView(this).apply {
                    text = exam.room
                    textSize = 12.5f
                    setTextColor(AttioTheme.muted(isDark))
                })
            }
            card.addView(col, LinearLayout.LayoutParams(0, wrap, 1f))

            val btnDel = FrameLayout(this).apply {
                setPadding(dp(8), dp(8), dp(8), dp(8))
                setOnClickListener {
                    AlertDialog.Builder(this@MainActivity)
                        .setTitle("Xóa lịch thi")
                        .setMessage("Xóa môn \"${exam.subjectName}\" khỏi danh sách?")
                        .setPositiveButton("Xóa") { _, _ ->
                            if (exam.isManual) {
                                val updated = getManualExams().filter { it.id != exam.id }
                                saveManualExams(updated)
                            }
                            val del = getDeletedExamIds()
                            del.add(exam.id)
                            saveDeletedExamIds(del)
                            renderExamSubPage()
                            renderScheduleTab()
                            renderHome()
                            Toast.makeText(this@MainActivity, "Đã xóa lịch thi", Toast.LENGTH_SHORT).show()
                        }
                        .setNegativeButton("Hủy", null)
                        .show()
                }
            }
            btnDel.addView(ImageView(this).apply {
                setImageResource(R.drawable.ic_trash)
                setColorFilter(AttioTheme.subtle(isDark))
            }, FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER))
            card.addView(btnDel)

            examListBox.addView(card, LinearLayout.LayoutParams(match, wrap).apply { bottomMargin = dp(10) })
        }
    }

    private fun showAddExamSheet() {
        val (dialog, sheet) = createStyledBottomSheet()
        addSheetHeader(sheet, dialog, R.drawable.ic_plus, AttioTheme.orange, "Thêm lịch thi", "Lưu môn thi giữa kỳ hoặc cuối kỳ")

        fun makeField(hintText: String): EditText = EditText(this).apply {
            hint = hintText
            textSize = 14f
            setTextColor(AttioTheme.ink(isDark))
            setHintTextColor(AttioTheme.subtle(isDark))
            setPadding(dp(14), dp(11), dp(14), dp(11))
            background = AttioTheme.cardDrawable(this@MainActivity, isDark, 12)
        }

        val etSubject = makeField("Tên môn thi")
        val etRoom = makeField("Phòng thi (vd: A2-304)")
        var chosenDate = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date())
        var chosenTime = "07:30"
        var chosenType = "Giữa học phần"

        sheet.addView(etSubject, LinearLayout.LayoutParams(match, wrap).apply { bottomMargin = dp(8) })
        sheet.addView(etRoom, LinearLayout.LayoutParams(match, wrap).apply { bottomMargin = dp(8) })

        val pickRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val btnDate = TextView(this).apply {
            text = "Ngày: $chosenDate"
            textSize = 13.5f
            setTextColor(AttioTheme.ink(isDark))
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(11), dp(10), dp(11))
            background = AttioTheme.cardRipple(this@MainActivity, isDark, 12)
            setOnClickListener {
                val cal = Calendar.getInstance()
                DatePickerDialog(this@MainActivity, { _, y, m, d ->
                    chosenDate = String.format(Locale.US, "%02d/%02d/%04d", d, m + 1, y)
                    text = "Ngày: $chosenDate"
                }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
            }
        }
        val btnTime = TextView(this).apply {
            text = "Giờ: $chosenTime"
            textSize = 13.5f
            setTextColor(AttioTheme.ink(isDark))
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(11), dp(10), dp(11))
            background = AttioTheme.cardRipple(this@MainActivity, isDark, 12)
            setOnClickListener {
                TimePickerDialog(this@MainActivity, { _, h, min ->
                    chosenTime = String.format(Locale.US, "%02d:%02d", h, min)
                    text = "Giờ: $chosenTime"
                }, 7, 30, true).show()
            }
        }
        pickRow.addView(btnDate, LinearLayout.LayoutParams(0, wrap, 1f).apply { rightMargin = dp(8) })
        pickRow.addView(btnTime, LinearLayout.LayoutParams(0, wrap, 1f))
        sheet.addView(pickRow, LinearLayout.LayoutParams(match, wrap).apply { bottomMargin = dp(10) })

        val typeRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        lateinit var bMid: TextView
        lateinit var bFinal: TextView
        fun styleTypeBtns() {
            val midOn = chosenType == "Giữa học phần"
            bMid.setTextColor(if (midOn) Color.WHITE else AttioTheme.muted(isDark))
            bMid.background = AttioTheme.pillDrawable(this, if (midOn) AttioTheme.orange else AttioTheme.surface(isDark), if (midOn) Color.TRANSPARENT else AttioTheme.border(isDark), 12)
            bFinal.setTextColor(if (!midOn) Color.WHITE else AttioTheme.muted(isDark))
            bFinal.background = AttioTheme.pillDrawable(this, if (!midOn) colorExamRed else AttioTheme.surface(isDark), if (!midOn) Color.TRANSPARENT else AttioTheme.border(isDark), 12)
        }
        bMid = TextView(this).apply {
            text = "Giữa học phần"
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(0, dp(10), 0, dp(10))
            setOnClickListener { chosenType = "Giữa học phần"; styleTypeBtns() }
        }
        bFinal = TextView(this).apply {
            text = "Cuối kỳ"
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(0, dp(10), 0, dp(10))
            setOnClickListener { chosenType = "Cuối kỳ"; styleTypeBtns() }
        }
        styleTypeBtns()
        typeRow.addView(bMid, LinearLayout.LayoutParams(0, wrap, 1f).apply { rightMargin = dp(8) })
        typeRow.addView(bFinal, LinearLayout.LayoutParams(0, wrap, 1f))
        sheet.addView(typeRow, LinearLayout.LayoutParams(match, wrap).apply { bottomMargin = dp(14) })

        sheet.addView(TextView(this).apply {
            text = "Lưu lịch thi"
            textSize = 14.5f
            setTypeface(null, Typeface.BOLD)
            setTextColor(AttioTheme.logoInk(isDark))
            gravity = Gravity.CENTER
            setPadding(0, dp(13), 0, dp(13))
            background = AttioTheme.pillDrawable(this@MainActivity, AttioTheme.logoBg(isDark), radiusDp = 14)
            setOnClickListener {
                val subj = etSubject.text.toString().trim()
                if (subj.isEmpty()) {
                    Toast.makeText(this@MainActivity, "Vui lòng nhập tên môn thi", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                val items = getManualExams()
                items.add(
                    ExamItem(
                        id = UUID.randomUUID().toString(),
                        subjectName = subj,
                        examDate = chosenDate,
                        examTime = chosenTime,
                        room = etRoom.text.toString().trim(),
                        examType = chosenType,
                        isManual = true
                    )
                )
                saveManualExams(items)
                dialog.dismiss()
                renderExamSubPage()
                renderScheduleTab()
                renderHome()
                Toast.makeText(this@MainActivity, "Đã thêm lịch thi!", Toast.LENGTH_SHORT).show()
            }
        })
        dialog.show()
    }

    // ===================== 7. PIN & GRADES SUB-PAGE (WITH EVALUATION LOCK DETECTION) =====================

    private fun onScoreClicked() {
        if (isScoreUnlocked) {
            showPage(5)
            return
        }
        val savedPin = getScorePin()
        showPinDialog(isCreating = savedPin.isEmpty()) {
            isScoreUnlocked = true
            showPage(5)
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
            setPadding(dp(20), dp(10), dp(20), 0)
            addView(input)
        }
        AlertDialog.Builder(this)
            .setTitle(if (isCreating) "Tạo mã PIN xem điểm" else "Mở khóa bảng điểm")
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

    private fun renderScoreSubPage() {
        val prefs = getSharedPreferences("app", MODE_PRIVATE)
        val raw = prefs.getString("diem_json", "{}") ?: "{}"
        val lastTime = prefs.getString("diem_time", "") ?: ""
        scoreStatusTv.text = if (lastTime.isEmpty()) "Chưa đồng bộ" else "Cập nhật: $lastTime"
        scoreListBox.removeAllViews()

        val rootObj = try { JSONObject(raw) } catch (_: Exception) { JSONObject() }
        val summary = rootObj.optJSONObject("summary") ?: JSONObject()
        val rawRows = rootObj.optJSONArray("rows") ?: JSONArray()

        if (rawRows.length() == 0 && summary.length() == 0) {
            scoreListBox.addView(TextView(this).apply {
                text = "Chưa có dữ liệu điểm. Nhấn Đồng bộ ở góc trên để tải bảng điểm."
                textSize = 14f
                setTextColor(AttioTheme.muted(isDark))
                gravity = Gravity.CENTER
                setPadding(dp(16), dp(36), dp(16), dp(16))
            })
            return
        }

        val items = mutableListOf<GradeItem>()
        for (i in 0 until rawRows.length()) {
            val c = rawRows.getJSONArray(i)
            items.add(
                GradeItem(
                    ky = c.optString(0),
                    credits = c.optString(1),
                    componentScore = c.optString(2),
                    subjectName = c.optString(3),
                    examScore = c.optString(4),
                    finalScore = c.optString(5),
                    letterGrade = c.optString(6),
                    requiresEvaluation = c.optString(7) == "1",
                    evaluationUrl = c.optString(8)
                )
            )
        }

        // Warning banner if any subject requires evaluation
        val lockedCount = items.count { it.requiresEvaluation }
        if (lockedCount > 0) {
            val banner = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(14), dp(12), dp(14), dp(12))
                background = AttioTheme.pillDrawable(
                    this@MainActivity,
                    AttioTheme.softTint(isDark, "#FFF1E6", "#332114"),
                    AttioTheme.orange,
                    14
                )
            }
            banner.addView(TextView(this).apply {
                text = "Bạn có $lockedCount môn cần đánh giá học phần để xem điểm."
                textSize = 13f
                setTypeface(null, Typeface.BOLD)
                setTextColor(AttioTheme.orange)
            })
            scoreListBox.addView(banner, LinearLayout.LayoutParams(match, wrap).apply { bottomMargin = dp(12) })
        }

        // Summary Card
        val sumCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = AttioTheme.cardDrawable(this@MainActivity, isDark, 16)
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
            setTextColor(AttioTheme.ink(isDark))
        }, LinearLayout.LayoutParams(0, wrap, 1f))
        topRow.addView(TextView(this).apply {
            text = "Đổi PIN"
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            setTextColor(AttioTheme.teal)
            setPadding(dp(10), dp(4), dp(10), dp(4))
            background = AttioTheme.pillDrawable(this@MainActivity, Color.TRANSPARENT, AttioTheme.teal, 12)
            setOnClickListener { showPinDialog(isCreating = true) {} }
        })
        sumCard.addView(topRow)

        fun addLine(label: String, value: String) {
            if (value.isEmpty()) return
            val line = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, dp(3), 0, dp(3)) }
            line.addView(TextView(this).apply { text = label; textSize = 13f; setTextColor(AttioTheme.muted(isDark)) }, LinearLayout.LayoutParams(0, wrap, 1f))
            line.addView(TextView(this).apply { text = value; textSize = 13.5f; setTypeface(null, Typeface.BOLD); setTextColor(AttioTheme.ink(isDark)) })
            sumCard.addView(line)
        }
        addLine("Mã sinh viên", summary.optString("msv"))
        addLine("Xếp loại (Hệ 4)", summary.optString("xl4"))
        addLine("TBC học tập (Hệ 4)", summary.optString("tbcHt4"))
        addLine("TBC tích lũy (Hệ 4)", summary.optString("tbcTl4"))
        addLine("Số tín chỉ tích lũy", summary.optString("tcTl"))
        addLine("TBC tích lũy (Hệ 10)", summary.optString("tbcTl10"))
        scoreListBox.addView(sumCard, LinearLayout.LayoutParams(match, wrap).apply { bottomMargin = dp(12) })

        // Recompute TBC
        var weightedSum = 0.0
        var totalTc = 0.0
        var counted = 0
        items.forEach { item ->
            val m = item.subjectName.lowercase(Locale.getDefault())
            if (m.contains("thể chất") || m.contains("quốc phòng") || m.contains("gdqp") ||
                m.contains("gdtc") || m.contains("thể lực") ||
                m.contains("tiếng anh tăng cường") || m.contains("tiếng anh đầu vào")
            ) return@forEach
            val tcVal = item.credits.replace(",", ".").toDoubleOrNull() ?: 0.0
            val sVal = item.finalScore.replace(",", ".").toDoubleOrNull()
            if (sVal != null && tcVal > 0) {
                weightedSum += sVal * tcVal
                totalTc += tcVal
                counted++
            }
        }
        val calcAvg = if (totalTc > 0) String.format(Locale.US, "%.2f", weightedSum / totalTc) else "-"
        val calcCard = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(12))
            background = AttioTheme.pillDrawable(this@MainActivity, AttioTheme.softTint(isDark, "#E6F4F1", "#132926"), radiusDp = 14)
        }
        calcCard.addView(TextView(this).apply {
            text = "Tính TBC · $counted môn (${totalTc.toInt()} TC)"
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
            setTextColor(AttioTheme.teal)
        }, LinearLayout.LayoutParams(0, wrap, 1f))
        calcCard.addView(TextView(this).apply {
            text = "TB: $calcAvg"
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
            setTextColor(AttioTheme.teal)
        })
        scoreListBox.addView(calcCard, LinearLayout.LayoutParams(match, wrap).apply { bottomMargin = dp(12) })

        // Subject grade cards
        items.forEach { item ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(14), dp(12), dp(14), dp(12))
                background = AttioTheme.cardDrawable(this@MainActivity, isDark, 14)
            }
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            val mid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            mid.addView(TextView(this).apply {
                text = item.subjectName
                textSize = 14f
                setTypeface(null, Typeface.BOLD)
                setTextColor(AttioTheme.ink(isDark))
            })
            val meta = listOfNotNull(
                if (item.credits.isNotEmpty()) "${item.credits} TC" else null,
                if (item.examScore.isNotEmpty()) "Thi: ${item.examScore}" else null
            ).joinToString(" · ")
            if (meta.isNotEmpty()) {
                mid.addView(TextView(this).apply {
                    text = meta
                    textSize = 12f
                    setTextColor(AttioTheme.muted(isDark))
                    setPadding(0, dp(2), 0, 0)
                })
            }
            row.addView(mid, LinearLayout.LayoutParams(0, wrap, 1f))

            if (item.requiresEvaluation) {
                row.addView(TextView(this).apply {
                    text = "Cần đánh giá"
                    textSize = 11.5f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(Color.WHITE)
                    setPadding(dp(10), dp(5), dp(10), dp(5))
                    background = AttioTheme.pillDrawable(this@MainActivity, AttioTheme.orange, radiusDp = 10)
                })
                card.addView(row)
                val targetUrl = item.evaluationUrl.ifEmpty { diemUrl }
                card.addView(TextView(this).apply {
                    text = "Đánh giá ngay để mở khóa điểm"
                    textSize = 12.5f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(Color.WHITE)
                    gravity = Gravity.CENTER
                    setPadding(0, dp(9), 0, dp(9))
                    background = AttioTheme.pillDrawable(this@MainActivity, colorExamRed, radiusDp = 10)
                    setOnClickListener { openEvaluationOverlay(targetUrl) }
                }, LinearLayout.LayoutParams(match, wrap).apply { topMargin = dp(8) })
            } else {
                val scoreLabel = listOf(item.finalScore, item.letterGrade).filter { it.isNotEmpty() }.joinToString(" ").ifEmpty { "-" }
                row.addView(TextView(this).apply {
                    text = scoreLabel
                    textSize = 13f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(Color.WHITE)
                    setPadding(dp(10), dp(5), dp(10), dp(5))
                    background = AttioTheme.pillDrawable(this@MainActivity, AttioTheme.teal, radiusDp = 10)
                })
                card.addView(row)
            }
            scoreListBox.addView(card, LinearLayout.LayoutParams(match, wrap).apply { bottomMargin = dp(8) })
        }
    }

    // In-app Evaluation WebView Overlay (shares CookieManager session!)
    private fun openEvaluationOverlay(url: String) {
        closeEvaluationOverlay()
        val overlay = FrameLayout(this).apply {
            setBackgroundColor(AttioTheme.bg(isDark))
            isClickable = true
            isFocusable = true
        }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(AttioTheme.surface(isDark))
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        topBar.addView(TextView(this).apply {
            text = "Đóng"
            textSize = 13f
            setTextColor(AttioTheme.muted(isDark))
            setPadding(dp(10), dp(6), dp(12), dp(6))
            setOnClickListener { closeEvaluationOverlay() }
        })
        topBar.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        topBar.addView(TextView(this).apply {
            text = "Hoàn tất & Đồng bộ lại điểm"
            textSize = 12.5f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            setPadding(dp(14), dp(8), dp(14), dp(8))
            background = AttioTheme.pillDrawable(this@MainActivity, AttioTheme.teal, radiusDp = 16)
            setOnClickListener {
                closeEvaluationOverlay()
                startAutoLoginAndSync(showToast = true)
            }
        })
        col.addView(topBar)

        val wv = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.useWideViewPort = true
            settings.loadWithOverviewMode = true
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, u: String?) {
                    CookieManager.getInstance().flush()
                }
            }
        }
        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(wv, true)
        wv.loadUrl(url)
        col.addView(wv, LinearLayout.LayoutParams(match, 0, 1f))

        overlay.addView(col, FrameLayout.LayoutParams(match, match))
        rootContent.addView(overlay, FrameLayout.LayoutParams(match, match))
        evalOverlay = overlay
        evalWebView = wv
    }

    private fun closeEvaluationOverlay() {
        evalWebView?.destroy()
        evalWebView = null
        evalOverlay?.let { rootContent.removeView(it) }
        evalOverlay = null
    }

    // ===================== QUICK MENU & SEARCH SHEETS =====================

    private fun createStyledBottomSheet(): Pair<BottomSheetDialog, LinearLayout> {
        val dialog = BottomSheetDialog(this)
        val sheet = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(10), dp(20), dp(26))
            background = GradientDrawable().apply {
                cornerRadii = floatArrayOf(
                    dp(24).toFloat(), dp(24).toFloat(),
                    dp(24).toFloat(), dp(24).toFloat(),
                    0f, 0f, 0f, 0f
                )
                setColor(AttioTheme.bg(isDark))
            }
        }
        sheet.addView(View(this).apply {
            background = GradientDrawable().apply { cornerRadius = dp(3).toFloat(); setColor(AttioTheme.subtle(isDark)) }
            alpha = 0.45f
        }, LinearLayout.LayoutParams(dp(38), dp(4)).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            bottomMargin = dp(16)
        })
        dialog.setContentView(sheet)
        dialog.window?.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)
            ?.setBackgroundColor(Color.TRANSPARENT)
        return dialog to sheet
    }

    private fun addSheetHeader(sheet: LinearLayout, dialog: BottomSheetDialog, iconRes: Int, iconBg: Int, title: String, subtitle: String) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(12))
        }
        row.addView(
            AttioTheme.squircleIcon(this, iconRes, iconBg, Color.WHITE, sizeDp = 36, iconSizeDp = 20, radiusDp = 10),
            LinearLayout.LayoutParams(dp(36), dp(36)).apply { rightMargin = dp(12) }
        )
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(TextView(this).apply {
            text = title
            textSize = 18f
            setTypeface(null, Typeface.BOLD)
            setTextColor(AttioTheme.ink(isDark))
        })
        col.addView(TextView(this).apply {
            text = subtitle
            textSize = 12.5f
            setTextColor(AttioTheme.muted(isDark))
        })
        row.addView(col, LinearLayout.LayoutParams(0, wrap, 1f))

        val closeBtn = FrameLayout(this).apply {
            background = AttioTheme.pillDrawable(this@MainActivity, AttioTheme.pillBg(isDark), radiusDp = 18)
            setOnClickListener { dialog.dismiss() }
        }
        closeBtn.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_close)
            setColorFilter(AttioTheme.muted(isDark))
        }, FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER))
        row.addView(closeBtn, LinearLayout.LayoutParams(dp(32), dp(32)))
        sheet.addView(row)
    }

    private fun showQuickMenuSheet() {
        val (dialog, sheet) = createStyledBottomSheet()
        val versionName = try {
            packageManager.getPackageInfo(packageName, 0).versionName ?: "2.0"
        } catch (_: Exception) { "2.0" }
        addSheetHeader(sheet, dialog, R.drawable.ic_home_filled, AttioTheme.logoBg(isDark), "UTEHY Portal", "Phiên bản v$versionName · Attio Minimalist")

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = AttioTheme.cardDrawable(this@MainActivity, isDark, 16)
        }
        val actions = listOf(
            (if (isDark) "Chuyển sang giao diện Sáng" else "Chuyển sang giao diện Tối") to { dialog.dismiss(); toggleThemeWithReveal() },
            "Đồng bộ dữ liệu cổng SV" to { dialog.dismiss(); startAutoLoginAndSync(showToast = true) },
            "Đăng nhập / Ghi nhớ tài khoản" to { dialog.dismiss(); askCredentials(firstRun = false) },
            "Mở cổng sinh viên (Web)" to { dialog.dismiss(); openWeb("Cổng SV UTEHY", "$base/", false, "lichhoc") },
            "Kiểm tra cập nhật ứng dụng" to { dialog.dismiss(); checkAppUpdate(manual = true) }
        )
        actions.forEachIndexed { idx, (label, onClick) ->
            if (idx > 0) card.addView(AttioTheme.hairlineDivider(this, isDark, marginStartDp = 16))
            card.addView(TextView(this).apply {
                text = label
                textSize = 14.5f
                setTextColor(AttioTheme.ink(isDark))
                setPadding(dp(16), dp(14), dp(16), dp(14))
                background = AttioTheme.rowRipple(this@MainActivity, isDark, idx == 0, idx == actions.lastIndex, 16)
                setOnClickListener { onClick() }
            })
        }
        sheet.addView(card)
        dialog.show()
    }

    private fun showSearchSheet() {
        val (dialog, sheet) = createStyledBottomSheet()
        addSheetHeader(sheet, dialog, R.drawable.ic_search, AttioTheme.blue, "Tìm kiếm nhanh", "Môn học, lịch thi, thông báo, Học tập AI")

        val input = EditText(this).apply {
            hint = "Nhập từ khóa tìm kiếm..."
            textSize = 14.5f
            setTextColor(AttioTheme.ink(isDark))
            setHintTextColor(AttioTheme.subtle(isDark))
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = AttioTheme.cardDrawable(this@MainActivity, isDark, 14)
        }
        sheet.addView(input, LinearLayout.LayoutParams(match, wrap).apply { bottomMargin = dp(12) })

        val resultsBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        sheet.addView(resultsBox)

        val entries = listOf(
            "Thông tin cá nhân & Giảng viên" to { dialog.dismiss(); showPage(6) },
            "Môn học & Điểm (PIN)" to { dialog.dismiss(); onScoreClicked() },
            "Lịch học hôm nay" to { dialog.dismiss(); showPage(2) },
            "Lịch thi sắp tới" to { dialog.dismiss(); showPage(4) },
            "Thông báo mới nhất" to { dialog.dismiss(); showPage(1) },
            "Học tập AI" to { dialog.dismiss(); showPage(3) },
            "Cổng sinh viên UTEHY" to { dialog.dismiss(); openWeb("Cổng SV", "$base/", false, "lichhoc") }
        )

        fun filter(q: String) {
            resultsBox.removeAllViews()
            val matched = entries.filter { q.isEmpty() || it.first.contains(q, ignoreCase = true) }
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = AttioTheme.cardDrawable(this@MainActivity, isDark, 16)
            }
            matched.forEachIndexed { idx, (label, onClick) ->
                if (idx > 0) card.addView(AttioTheme.hairlineDivider(this, isDark, marginStartDp = 16))
                card.addView(TextView(this).apply {
                    text = label
                    textSize = 14.5f
                    setTextColor(AttioTheme.ink(isDark))
                    setPadding(dp(16), dp(13), dp(16), dp(13))
                    background = AttioTheme.rowRipple(this@MainActivity, isDark, idx == 0, idx == matched.lastIndex, 16)
                    setOnClickListener { onClick() }
                })
            }
            if (matched.isEmpty()) {
                card.addView(TextView(this).apply {
                    text = "Không tìm thấy kết quả phù hợp."
                    textSize = 13.5f
                    setTextColor(AttioTheme.muted(isDark))
                    setPadding(dp(16), dp(16), dp(16), dp(16))
                })
            }
            resultsBox.addView(card)
        }
        filter("")
        input.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { filter(s?.toString()?.trim() ?: "") }
            override fun afterTextChanged(s: Editable?) {}
        })
        dialog.show()
    }

    // ===================== LOGIN DIALOG (PERSISTENT LOGIN) =====================

    private fun askCredentials(firstRun: Boolean) {
        val (oldUser, _) = getSavedCredentials()
        val dialog = Dialog(this)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.setCancelable(!firstRun)

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(24), dp(22), dp(20))
            elevation = dp(12).toFloat()
            background = AttioTheme.cardDrawable(this@MainActivity, isDark, 24)
        }
        val badge = FrameLayout(this).apply {
            background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(AttioTheme.logoBg(isDark)) }
        }
        badge.addView(TextView(this).apply {
            text = "U"
            textSize = 22f
            setTypeface(null, Typeface.BOLD)
            setTextColor(AttioTheme.logoInk(isDark))
            gravity = Gravity.CENTER
        }, FrameLayout.LayoutParams(match, match))
        card.addView(badge, LinearLayout.LayoutParams(dp(48), dp(48)).apply {
            gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = dp(12)
        })
        card.addView(TextView(this).apply {
            text = "Đăng nhập cổng SV"
            textSize = 19f
            setTypeface(null, Typeface.BOLD)
            setTextColor(AttioTheme.ink(isDark))
            gravity = Gravity.CENTER
        })
        card.addView(TextView(this).apply {
            text = "Tự động ghi nhớ và đồng bộ thông tin, lịch học, lịch thi & điểm"
            textSize = 12.5f
            setTextColor(AttioTheme.muted(isDark))
            gravity = Gravity.CENTER
            setPadding(0, dp(4), 0, dp(16))
        })

        fun makeInput(hintText: String, prefill: String, isPass: Boolean): EditText = EditText(this).apply {
            hint = hintText
            setText(prefill)
            textSize = 14f
            setTextColor(AttioTheme.ink(isDark))
            setHintTextColor(AttioTheme.subtle(isDark))
            setPadding(dp(14), dp(12), dp(14), dp(12))
            inputType = if (isPass) InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD else InputType.TYPE_CLASS_TEXT
            background = AttioTheme.pillDrawable(this@MainActivity, AttioTheme.bg(isDark), AttioTheme.border(isDark), 14)
        }
        val etUser = makeInput("Mã sinh viên", oldUser, false)
        val etPass = makeInput("Mật khẩu cổng sinh viên", "", true)
        card.addView(etUser, LinearLayout.LayoutParams(match, wrap).apply { bottomMargin = dp(10) })
        card.addView(etPass, LinearLayout.LayoutParams(match, wrap).apply { bottomMargin = dp(16) })

        card.addView(TextView(this).apply {
            text = "Lưu & Đồng bộ"
            textSize = 14.5f
            setTypeface(null, Typeface.BOLD)
            setTextColor(AttioTheme.logoInk(isDark))
            gravity = Gravity.CENTER
            setPadding(0, dp(13), 0, dp(13))
            background = AttioTheme.pillDrawable(this@MainActivity, AttioTheme.logoBg(isDark), radiusDp = 14)
            setOnClickListener {
                val u = etUser.text.toString().trim()
                val p = etPass.text.toString()
                if (u.isEmpty() || p.isEmpty()) {
                    Toast.makeText(this@MainActivity, "Vui lòng nhập đủ tài khoản và mật khẩu", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                saveCredentials(u, p)
                dialog.dismiss()
                renderHome()
                startAutoLoginAndSync(showToast = true)
            }
        }, LinearLayout.LayoutParams(match, wrap))

        if (!firstRun) {
            card.addView(TextView(this).apply {
                text = "Đóng"
                textSize = 13f
                setTextColor(AttioTheme.muted(isDark))
                gravity = Gravity.CENTER
                setPadding(0, dp(12), 0, 0)
                setOnClickListener { dialog.dismiss() }
            })
        }
        val wrapper = FrameLayout(this).apply {
            setPadding(dp(22), 0, dp(22), 0)
            addView(card, FrameLayout.LayoutParams(match, wrap))
        }
        dialog.setContentView(wrapper)
        dialog.window?.setLayout(match, wrap)
        dialog.show()
    }

    // ===================== AUTO SYNC (INCLUDES REAL STUDENT PROFILE) =====================

    private fun checkAutoSync() {
        val prefs = getSharedPreferences("app", MODE_PRIVATE)
        val lastTs = prefs.getLong("last_sync_ts", 0L)
        if (isWifiConnected() && (System.currentTimeMillis() - lastTs >= sixHoursMs)) {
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
        examStatusTv.text = "Đang đồng bộ..."
        scoreStatusTv.text = "Đang đồng bộ..."
        profileStatusTv.text = "Đang đồng bộ..."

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
        rootContent.addView(w, FrameLayout.LayoutParams(1, 1))

        var step = 0
        var loginSubmitted = false

        fun doneAll(msg: String?) {
            isSyncingAll = false
            rootContent.removeView(w)
            w.destroy()
            renderHome()
            renderScheduleTab()
            renderExamSubPage()
            renderScoreSubPage()
            renderProfileSubPage()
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
                            w.loadUrl(profileUrl)
                        } else if (!loginSubmitted) {
                            view?.evaluateJavascript(jsLogin) { r ->
                                val status = (r ?: "").replace("\"", "")
                                if (status == "SUBMITTED") {
                                    loginSubmitted = true
                                } else {
                                    step = 1
                                    w.loadUrl(profileUrl)
                                }
                            }
                        }
                    }
                    1 -> {
                        // Sync real student profile from /SinhVien/ThongTinSinhVien
                        view?.evaluateJavascript(TableActivity.JS_EXTRACT_PROFILE) { result ->
                            val raw = result ?: "{}"
                            val obj = try { JSONObject(raw) } catch (_: Exception) { JSONObject() }
                            val sp = getSharedPreferences("app", MODE_PRIVATE)
                            val ed = sp.edit()
                            val hoTen = obj.optString("hoTen").trim()
                            val maSv = obj.optString("maSv").trim()
                            val maLop = obj.optString("maLop").trim()
                            val chucVu = obj.optString("chucVu").trim()
                            if (hoTen.isNotEmpty()) ed.putString("student_name", hoTen)
                            if (maSv.isNotEmpty()) ed.putString("student_msv", maSv)
                            if (maLop.isNotEmpty()) ed.putString("student_class", maLop)
                            if (chucVu.isNotEmpty() && sp.getString("student_role", "").isNullOrBlank()) {
                                ed.putString("student_role", chucVu)
                            }
                            val timeStr = SimpleDateFormat("HH:mm dd/MM", Locale.getDefault()).format(Date())
                            ed.putString("profile_time", timeStr).apply()
                            step = 2
                            w.loadUrl(lichHocUrl)
                        }
                    }
                    2 -> {
                        view?.evaluateJavascript(TableActivity.JS_EXTRACT) { result ->
                            val raw = result ?: "[]"
                            val arr = try { JSONArray(raw) } catch (_: Exception) { JSONArray() }
                            if (arr.length() > 0) {
                                val now = System.currentTimeMillis()
                                val timeStr = SimpleDateFormat("HH:mm dd/MM", Locale.getDefault()).format(Date(now))
                                getSharedPreferences("app", MODE_PRIVATE).edit()
                                    .putString("lichhoc_json", raw)
                                    .putString("lichhoc_time", timeStr)
                                    .putLong("last_sync_ts", now)
                                    .apply()
                            }
                            step = 3
                            w.loadUrl(lichThiUrl)
                        }
                    }
                    3 -> {
                        view?.evaluateJavascript(TableActivity.JS_EXTRACT_EXAM) { result ->
                            val raw = result ?: "[]"
                            val arr = try { JSONArray(raw) } catch (_: Exception) { JSONArray() }
                            if (arr.length() > 0) {
                                val now = System.currentTimeMillis()
                                val timeStr = SimpleDateFormat("HH:mm dd/MM", Locale.getDefault()).format(Date(now))
                                getSharedPreferences("app", MODE_PRIVATE).edit()
                                    .putString("lichthi_json", raw)
                                    .putString("lichthi_time", timeStr)
                                    .putLong("last_sync_ts", now)
                                    .apply()
                            }
                            step = 4
                            w.loadUrl(diemUrl)
                        }
                    }
                    4 -> {
                        view?.evaluateJavascript(TableActivity.JS_EXTRACT_SCORE) { result ->
                            val raw = result ?: "{}"
                            val obj = try { JSONObject(raw) } catch (_: Exception) { JSONObject() }
                            val rows = obj.optJSONArray("rows") ?: JSONArray()
                            if (rows.length() > 0 || obj.has("summary")) {
                                val now = System.currentTimeMillis()
                                val timeStr = SimpleDateFormat("HH:mm dd/MM", Locale.getDefault()).format(Date(now))
                                getSharedPreferences("app", MODE_PRIVATE).edit()
                                    .putString("diem_json", raw)
                                    .putString("diem_time", timeStr)
                                    .apply()
                            }
                            doneAll("Đã đồng bộ Thông tin, Lịch học, Lịch thi & Điểm!")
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

    // ===================== APP UPDATE CHECK =====================

    private fun checkAppUpdate(manual: Boolean = false) {
        val versionJsonUrl = "https://raw.githubusercontent.com/p2uiwy2/Applications-of-Utehy/main/version.json"
        if (manual) Toast.makeText(this, "Đang kiểm tra cập nhật...", Toast.LENGTH_SHORT).show()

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
                            .setTitle("Cập nhật phiên bản mới ($latestName)")
                            .setMessage("Phiên bản mới đã sẵn sàng.\n\n$note")
                            .setPositiveButton("Tải ngay", null)
                            .setNegativeButton("Để sau", null)
                            .create()
                        dialog.setOnShowListener {
                            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(downloadUrl)))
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
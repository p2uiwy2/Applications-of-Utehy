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
import java.util.Date
import java.util.Locale
import kotlin.math.hypot

class MainActivity : AppCompatActivity() {

    private val sixHoursMs = 6L * 60L * 60L * 1000L
    private val base = "https://qldaotao.utehy.edu.vn"
    private val loginUrl = "$base/DangNhap/Login"
    private val lichHocUrl = "$base/TraCuuLichHoc/Index"
    private val lichThiUrl = "$base/TraCuuLichThi/Index"
    private val diemUrl = "$base/TraCuuDiem/Index"

    private val match = LinearLayout.LayoutParams.MATCH_PARENT
    private val wrap = LinearLayout.LayoutParams.WRAP_CONTENT

    private var isDark = false
    private var isAnimatingTheme = false
    private var isSyncingAll = false
    private var isScoreUnlocked = false

    private val categories = listOf("Tin mới" to 5, "Thông báo" to 2, "Văn bản" to 1)
    private val semesters = listOf("Hè 25-26", "HK1 26-27", "HK2 25-26", "HK1 25-26")
    private var selectedSemester = "Hè 25-26"

    // 0: Home, 1: Notifications, 2: Schedule, 3: AI Study, 4: Exams (sub-view), 5: Grades (sub-view)
    private var currentPage = 0
    private var currentCat = 0
    private var loadToken = 0
    private var lastFeedResult: String? = null
    private var selectedWeekIndex = 0
    private var selectedDayFilter = "ALL"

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

    // Home dynamic containers
    private lateinit var homeContainer: LinearLayout
    private lateinit var btnThemeRef: View

    // Notifications dynamic containers
    private lateinit var notifContainer: LinearLayout
    private lateinit var notifFeedBox: LinearLayout
    private val notifChipViews = mutableListOf<TextView>()

    // Schedule dynamic containers
    private lateinit var scheduleContainer: LinearLayout

    // AI dynamic container
    private lateinit var aiContainer: LinearLayout

    // Sub-pages containers
    private lateinit var examListBox: LinearLayout
    private lateinit var examStatusTv: TextView
    private lateinit var examHeaderBar: LinearLayout
    private lateinit var scoreListBox: LinearLayout
    private lateinit var scoreStatusTv: TextView
    private lateinit var scoreHeaderBar: LinearLayout

    // Floating Liquid Glass bottom nav
    private lateinit var bottomNavRow: LinearLayout
    private lateinit var glassPillBar: LinearLayout
    private lateinit var btnSearchFab: FrameLayout
    private lateinit var searchIconIv: ImageView

    private val navTabViews = mutableListOf<LinearLayout>()
    private val navIcons = mutableListOf<ImageView>()
    private val navLabels = mutableListOf<TextView>()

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

        val prefs = getSharedPreferences("app", MODE_PRIVATE)
        isDark = prefs.getBoolean("dark_mode", false)
        selectedSemester = prefs.getString("selected_semester", "Hè 25-26") ?: "Hè 25-26"

        buildLayout()
        applyThemeAndRender(reloadFeed = true)
        showPage(0, animate = false)

        val (u, p) = getSavedCredentials()
        if (u.isEmpty() || p.isEmpty()) {
            // Keep UI visible and clean; user can tap profile/login anytime
        } else {
            checkAutoSync()
        }

        checkAppUpdate(manual = false)
    }

    private fun dp(v: Int): Int = AttioTheme.dp(this, v)

    // ===================== CREDENTIALS & PIN (PRESERVED) =====================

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

    // ===================== THEME SWITCHING =====================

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
        val target = anchorView ?: if (::btnThemeRef.isInitialized) btnThemeRef else null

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
        homePage = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            addView(homeContainer)
        }
        pageHost.addView(homePage, FrameLayout.LayoutParams(match, match))

        notifContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(20), dp(18), dp(112))
        }
        notifPage = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            addView(notifContainer)
        }
        pageHost.addView(notifPage, FrameLayout.LayoutParams(match, match))

        scheduleContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(20), dp(18), dp(112))
        }
        schedulePage = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            addView(scheduleContainer)
        }
        pageHost.addView(schedulePage, FrameLayout.LayoutParams(match, match))

        aiContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(20), dp(18), dp(112))
        }
        aiPage = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            addView(aiContainer)
        }
        pageHost.addView(aiPage, FrameLayout.LayoutParams(match, match))

        val examRefs = buildSubPage("Lịch thi sắp tới") { showPage(0) }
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

        buildFloatingBottomNav()
        setContentView(rootFrame)
    }

    private data class SubPageRefs(
        val first: LinearLayout,
        val second: LinearLayout,
        val third: TextView,
        val fourth: LinearLayout
    )

    private fun buildSubPage(titleText: String, onBack: () -> Unit): SubPageRefs {
        val page = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(12))
        }
        val btnBack = TextView(this).apply {
            text = "‹"
            textSize = 26f
            gravity = Gravity.CENTER
            setPadding(dp(8), 0, dp(12), dp(2))
            setOnClickListener { onBack() }
        }
        header.addView(btnBack)

        val titleCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, wrap, 1f)
        }
        titleCol.addView(TextView(this).apply {
            text = titleText
            textSize = 20f
            setTypeface(null, Typeface.BOLD)
            tag = "sub_title"
        })
        val statusTv = TextView(this).apply {
            textSize = 12f
            text = "Chưa đồng bộ"
        }
        titleCol.addView(statusTv)
        header.addView(titleCol)

        val btnSync = TextView(this).apply {
            text = "Đồng bộ"
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            setPadding(dp(14), dp(7), dp(14), dp(7))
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
            background = AttioTheme.pillDrawable(
                this@MainActivity,
                AttioTheme.surface(isDark),
                AttioTheme.border(isDark),
                20
            )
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
            Triple("Trang chủ", R.drawable.ic_home, R.drawable.ic_home_filled),
            Triple("Thông báo", R.drawable.ic_bell, R.drawable.ic_bell_filled),
            Triple("Lịch học", R.drawable.ic_calendar, R.drawable.ic_calendar_filled),
            Triple("Học tập AI", R.drawable.ic_sparkles, R.drawable.ic_sparkles_filled)
        )

        items.forEachIndexed { idx, (label, _, _) ->
            val cell = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(6), dp(7), dp(6), dp(7))
                setOnClickListener { showPage(idx, animate = true) }
            }
            val iv = ImageView(this).apply {
                scaleType = ImageView.ScaleType.FIT_CENTER
            }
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

        bottomNavRow.addView(glassPillBar, LinearLayout.LayoutParams(0, wrap, 1f).apply {
            rightMargin = dp(10)
        })

        // Detached circular Search button (right side)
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

        val navLp = FrameLayout.LayoutParams(match, wrap, Gravity.BOTTOM)
        rootContent.addView(bottomNavRow, navLp)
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
            GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.WHITE)
            }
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
            cell.background = if (active) {
                AttioTheme.pillDrawable(this, AttioTheme.glassActivePill(isDark), radiusDp = 26)
            } else {
                null
            }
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
        else -> homePage
    }

    private fun showPage(page: Int, animate: Boolean = true) {
        val oldPage = currentPage
        currentPage = page
        updateBottomNavStyles()

        val allPages = listOf(homePage, notifPage, schedulePage, aiPage, examPage, scorePage)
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
        homePage.setBackgroundColor(bg)
        notifPage.setBackgroundColor(bg)
        schedulePage.setBackgroundColor(bg)
        aiPage.setBackgroundColor(bg)
        examPage.setBackgroundColor(bg)
        scorePage.setBackgroundColor(bg)

        styleSubHeader(examHeaderBar, examStatusTv)
        styleSubHeader(scoreHeaderBar, scoreStatusTv)

        renderHome()
        renderNotifications(reloadFeed)
        renderScheduleTab()
        renderAiStudyTab()
        renderExamSubPage()
        renderScoreSubPage()
        updateBottomNavStyles()
    }

    // ===================== 1. HOME TAB (ATTIO MINIMALIST) =====================

    private fun sectionLabel(text: String): TextView = TextView(this).apply {
        this.text = text
        textSize = 13.5f
        setTypeface(null, Typeface.NORMAL)
        setTextColor(AttioTheme.muted(isDark))
        setPadding(dp(2), dp(18), 0, dp(10))
    }

    private fun renderHome() {
        homeContainer.removeAllViews()

        // Header: [U] UTEHY ↕            [Hè 25-26] [☾/☀]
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

        // Theme toggle pill button (subtle circular icon)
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

        // Semester pill button (e.g. "Hè 25-26")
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

        // Section: Gần đây
        homeContainer.addView(sectionLabel("Gần đây"))
        val recentScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            clipToPadding = false
        }
        val recentRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }

        val recentItems = listOf(
            Triple(
                "Đề ôn thi",
                "Học tập AI · $selectedSemester",
                Triple(R.drawable.ic_sparkles_filled, AttioTheme.softTint(isDark, "#EEEBFF", "#251E40"), AttioTheme.purple)
            ) to { showPage(3) },
            Triple(
                "Lập trình Flutter",
                "Môn học",
                Triple(R.drawable.ic_pie_chart, AttioTheme.softTint(isDark, "#F1F2F4", "#232328"), AttioTheme.ink(isDark))
            ) to { showPage(2) },
            Triple(
                "Lịch thi cuối kỳ",
                "Lịch thi · $selectedSemester",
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
            recentRow.addView(card, LinearLayout.LayoutParams(dp(158), wrap).apply {
                if (idx < recentItems.lastIndex) rightMargin = dp(10)
            })
        }
        recentScroll.addView(recentRow)
        homeContainer.addView(recentScroll)

        // Section: Yêu thích
        homeContainer.addView(sectionLabel("Yêu thích"))
        val studentName = getDisplayStudentName()
        val favCard = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(16), dp(14), dp(16))
            background = AttioTheme.cardRipple(this@MainActivity, isDark, 16)
            setOnClickListener { showProfileSheet() }
        }
        favCard.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_doc_text)
            setColorFilter(AttioTheme.ink(isDark))
        }, LinearLayout.LayoutParams(dp(19), dp(19)).apply { rightMargin = dp(12) })

        // Never truncate "Hồ sơ sinh viên"
        favCard.addView(TextView(this).apply {
            text = "Hồ sơ sinh viên"
            textSize = 14.5f
            setTypeface(null, Typeface.BOLD)
            setTextColor(AttioTheme.ink(isDark))
            maxLines = 1
        }, LinearLayout.LayoutParams(wrap, wrap))

        favCard.addView(TextView(this).apply {
            text = studentName
            textSize = 13f
            setTextColor(AttioTheme.muted(isDark))
            maxLines = 1
            gravity = Gravity.END
            ellipsize = TextUtils.TruncateAt.END
            setPadding(dp(10), 0, dp(6), 0)
        }, LinearLayout.LayoutParams(0, wrap, 1f))

        favCard.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_chevron_right)
            setColorFilter(AttioTheme.subtle(isDark))
        }, LinearLayout.LayoutParams(dp(16), dp(16)))
        homeContainer.addView(favCard)

        // Section: Danh mục
        homeContainer.addView(sectionLabel("Danh mục"))
        val catCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = AttioTheme.cardDrawable(this@MainActivity, isDark, 16)
        }

        val catRows = listOf(
            Triple("Môn học & Điểm", R.drawable.ic_book_open, AttioTheme.blue) to { onScoreClicked() },
            Triple("Giảng viên & Lớp", R.drawable.ic_users, AttioTheme.royalBlue) to { showTeachersOrPortalDialog() },
            Triple("Lịch thi sắp tới", R.drawable.ic_calendar_filled, AttioTheme.orange) to { showPage(4) },
            Triple("Thông tin cá nhân", R.drawable.ic_id_badge, AttioTheme.sky) to { showProfileSheet() },
            Triple("Kho đề Học tập AI", R.drawable.ic_sparkles_filled, AttioTheme.purple) to { showPage(3) }
        )

        catRows.forEachIndexed { idx, (spec, onClick) ->
            val (label, iconRes, iconBg) = spec
            if (idx > 0) catCard.addView(AttioTheme.hairlineDivider(this, isDark, marginStartDp = 56))
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(14), dp(13), dp(14), dp(13))
                background = AttioTheme.rowRipple(this@MainActivity, isDark, idx == 0, idx == catRows.lastIndex, 16)
                setOnClickListener { onClick() }
            }
            row.addView(
                AttioTheme.squircleIcon(this, iconRes, iconBg, Color.WHITE, sizeDp = 30, iconSizeDp = 16, radiusDp = 8),
                LinearLayout.LayoutParams(dp(30), dp(30)).apply { rightMargin = dp(12) }
            )
            row.addView(TextView(this).apply {
                text = label
                textSize = 15f
                setTypeface(null, Typeface.NORMAL)
                setTextColor(AttioTheme.ink(isDark))
            }, LinearLayout.LayoutParams(0, wrap, 1f))
            row.addView(ImageView(this).apply {
                setImageResource(R.drawable.ic_chevron_right)
                setColorFilter(AttioTheme.subtle(isDark))
            }, LinearLayout.LayoutParams(dp(16), dp(16)))
            catCard.addView(row)
        }
        homeContainer.addView(catCard)
    }

    private fun getDisplayStudentName(): String {
        val (u, _) = getSavedCredentials()
        if (u.isNotEmpty()) return u
        val summary = getScoreSummary()
        val msv = summary.optString("msv")
        return if (msv.isNotEmpty()) msv else "Đăng nhập"
    }

    private fun getScoreSummary(): JSONObject {
        val raw = getSharedPreferences("app", MODE_PRIVATE).getString("diem_json", "{}") ?: "{}"
        return try { JSONObject(raw).optJSONObject("summary") ?: JSONObject() } catch (_: Exception) { JSONObject() }
    }

    // ===================== 2. NOTIFICATIONS TAB =====================

    private fun renderNotifications(reloadFeed: Boolean) {
        notifContainer.removeAllViews()
        notifChipViews.clear()

        notifContainer.addView(TextView(this).apply {
            text = "Thông báo"
            textSize = 26f
            setTypeface(null, Typeface.BOLD)
            setTextColor(AttioTheme.ink(isDark))
        })

        // Category pills ("Tin mới", "Thông báo", "Văn bản")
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
            notifChipViews.add(chip)
        }
        notifContainer.addView(chipRow)
        notifContainer.addView(sectionLabel("Mới nhất"))

        notifFeedBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        notifContainer.addView(notifFeedBox)

        if (reloadFeed) {
            loadFeed("$base/ThongTin/ThongBao?CatID=${categories[currentCat].second}")
        } else {
            showFeedOrMock(lastFeedResult)
        }
    }

    private fun showFeedOrMock(result: String?) {
        lastFeedResult = result
        notifFeedBox.removeAllViews()

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = AttioTheme.cardDrawable(this@MainActivity, isDark, 16)
        }

        val arr = try { JSONArray(result ?: "[]") } catch (_: Exception) { JSONArray() }
        if (arr.length() > 0) {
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
                card.addView(makeNotifRow(iconRes, bgCol, title, "Nhấn để xem chi tiết thông báo từ cổng trường.", date, unread = i < 2, isFirst = i == 0, isLast = i == arr.length() - 1) {
                    if (url.isNotEmpty()) openWeb(title, url, false, "lichhoc")
                })
            }
        } else {
            val samples = listOf(
                listOf(R.drawable.ic_calendar_filled, AttioTheme.orange, "Cập nhật lịch thi cuối kỳ HK1", "Phòng Đào tạo đã công bố phòng thi và số báo danh đợt 1.", "15 phút trước", true),
                listOf(R.drawable.ic_sparkles_filled, AttioTheme.purple, "Bộ đề AI mới: Lập trình Flutter", "30 câu trắc nghiệm kèm giải thích chi tiết vừa sẵn sàng.", "2 giờ trước", true),
                listOf(R.drawable.ic_doc_text, AttioTheme.blue, "Thông báo nộp báo cáo đồ án", "Nhóm trưởng vui lòng tải file PDF lên hệ thống trước 17:00 ngày 15/01.", "Hôm qua", false),
                listOf(R.drawable.ic_check_circle, AttioTheme.sky, "Xác nhận hoàn thành học phí", "Học phí HK1 năm học 2026–2027 đã được đối soát thành công.", "3 ngày trước", false)
            )
            samples.forEachIndexed { i, item ->
                if (i > 0) card.addView(AttioTheme.hairlineDivider(this, isDark, marginStartDp = 56))
                card.addView(
                    makeNotifRow(
                        item[0] as Int,
                        item[1] as Int,
                        item[2] as String,
                        item[3] as String,
                        item[4] as String,
                        item[5] as Boolean,
                        isFirst = i == 0,
                        isLast = i == samples.lastIndex
                    ) {
                        if (i == 1) showPage(3) else if (i == 0) showPage(4)
                    }
                )
            }
        }
        notifFeedBox.addView(card)
    }

    private fun makeNotifRow(
        iconRes: Int,
        iconBg: Int,
        title: String,
        body: String,
        time: String,
        unread: Boolean,
        isFirst: Boolean,
        isLast: Boolean,
        onClick: () -> Unit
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
        val titleRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        titleRow.addView(TextView(this).apply {
            text = title
            textSize = 14.5f
            setTypeface(null, Typeface.BOLD)
            setTextColor(AttioTheme.ink(isDark))
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
        }, LinearLayout.LayoutParams(0, wrap, 1f))
        if (unread) {
            titleRow.addView(View(this).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(AttioTheme.blue)
                }
            }, LinearLayout.LayoutParams(dp(7), dp(7)).apply { leftMargin = dp(8) })
        }
        col.addView(titleRow)
        col.addView(TextView(this).apply {
            text = body
            textSize = 13f
            setTextColor(AttioTheme.muted(isDark))
            setPadding(0, dp(3), 0, dp(5))
            setLineSpacing(dp(2).toFloat(), 1f)
        })
        col.addView(TextView(this).apply {
            text = time
            textSize = 11.5f
            setTextColor(AttioTheme.subtle(isDark))
        })
        row.addView(col, LinearLayout.LayoutParams(0, wrap, 1f))
        return row
    }

    private fun loadFeed(url: String) {
        val token = ++loadToken
        showFeedOrMock(lastFeedResult)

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
                    if (token == loadToken) showFeedOrMock(result)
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

            override fun onReceivedSslError(view: WebView?, handler: SslErrorHandler?, error: SslError?) {
                handler?.cancel()
                if (done) return
                done = true
                rootContent.removeView(w)
                w.destroy()
            }
        }
        w.loadUrl(url)
    }

    // ===================== 3. SCHEDULE TAB =====================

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
            text = if (lastTime.isNotEmpty()) "Hôm nay · Học kỳ $selectedSemester · $lastTime" else "Hôm nay · Học kỳ $selectedSemester"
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
            background = AttioTheme.pillDrawable(
                this@MainActivity,
                AttioTheme.surface(isDark),
                AttioTheme.border(isDark),
                18
            )
            setOnClickListener { startAutoLoginAndSync(showToast = true) }
        })
        scheduleContainer.addView(header, LinearLayout.LayoutParams(match, wrap).apply { bottomMargin = dp(16) })

        val raw = getSharedPreferences("app", MODE_PRIVATE).getString("lichhoc_json", "[]") ?: "[]"
        val weeks = try { JSONArray(raw) } catch (_: Exception) { JSONArray() }
        val accentColors = listOf(AttioTheme.blue, AttioTheme.purple, AttioTheme.orange, AttioTheme.teal)

        if (weeks.length() == 0) {
            val samples = listOf(
                Triple("07:00 – 09:30", "Lập trình Flutter nâng cao", "A2-304 · Khoái Châu · ThS. Nguyễn Đức Minh"),
                Triple("09:45 – 11:30", "Kiến trúc phần mềm", "B1-108 · Khoái Châu · TS. Trần Quốc Bảo"),
                Triple("13:30 – 16:00", "Thực hành An toàn thông tin", "Lab 03 · Tầng 3 · ThS. Lê Hoàng Nam")
            )
            samples.forEachIndexed { idx, (time, title, meta) ->
                scheduleContainer.addView(
                    makeScheduleAccentCard(accentColors[idx % accentColors.size], time, title, meta),
                    LinearLayout.LayoutParams(match, wrap).apply { bottomMargin = dp(12) }
                )
            }
            return
        }

        if (selectedWeekIndex >= weeks.length()) selectedWeekIndex = 0
        val currentWeek = weeks.getJSONObject(selectedWeekIndex)
        val weekTitle = currentWeek.optString("tuan", "Tuần ${selectedWeekIndex + 1}")

        // Minimal week selector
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

        // Day filter pills
        val dayScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
        val dayRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val dayKeys = listOf("ALL" to "Tất cả", "2" to "T2", "3" to "T3", "4" to "T4", "5" to "T5", "6" to "T6", "7" to "T7", "CN" to "CN")
        dayKeys.forEach { (k, lbl) ->
            val selected = selectedDayFilter == k
            val hasClass = k == "ALL" || dayMap.containsKey(k)
            val pill = TextView(this).apply {
                text = if (hasClass && k != "ALL") "$lbl •" else lbl
                textSize = 12f
                setTypeface(null, if (selected) Typeface.BOLD else Typeface.NORMAL)
                setTextColor(if (selected) AttioTheme.logoInk(isDark) else if (hasClass) AttioTheme.ink(isDark) else AttioTheme.subtle(isDark))
                setPadding(dp(12), dp(6), dp(12), dp(6))
                background = AttioTheme.pillDrawable(
                    this@MainActivity,
                    if (selected) AttioTheme.logoBg(isDark) else AttioTheme.surface(isDark),
                    if (selected) Color.TRANSPARENT else AttioTheme.border(isDark),
                    16
                )
                setOnClickListener { selectedDayFilter = k; renderScheduleTab() }
            }
            dayRow.addView(pill, LinearLayout.LayoutParams(wrap, wrap).apply { rightMargin = dp(6) })
        }
        dayScroll.addView(dayRow)
        scheduleContainer.addView(dayScroll, LinearLayout.LayoutParams(match, wrap).apply { bottomMargin = dp(12) })

        val keysToShow = if (selectedDayFilter == "ALL") dayMap.keys.toList() else listOfNotNull(selectedDayFilter.takeIf { dayMap.containsKey(it) })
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

    private fun makeScheduleAccentCard(accentColor: Int, time: String, title: String, meta: String): LinearLayout {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(14), dp(14), dp(16), dp(14))
            background = AttioTheme.cardDrawable(this@MainActivity, isDark, 16)
        }
        card.addView(View(this).apply {
            background = GradientDrawable().apply {
                cornerRadius = dp(3).toFloat()
                setColor(accentColor)
            }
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

    // ===================== 4. AI STUDY TAB =====================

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
            setLineSpacing(dp(2).toFloat(), 1f)
        })

        aiContainer.addView(sectionLabel("Công cụ nhanh"))

        val toolsCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = AttioTheme.cardDrawable(this@MainActivity, isDark, 16)
        }

        val tools = listOf(
            Triple("Tạo đề trắc nghiệm tự động", R.drawable.ic_sparkles_filled, AttioTheme.purple) to { showQuizSheet() },
            Triple("Flashcard ôn tập ngắt quãng", R.drawable.ic_flashcards, AttioTheme.blue) to { showFlashcardSheet() },
            Triple("Tóm tắt slide bài giảng", R.drawable.ic_doc_text, AttioTheme.orange) to { showSummarySheet() }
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

    // ===================== AI STUDY INTERACTIVE SHEETS =====================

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
        // Drag handle
        sheet.addView(View(this).apply {
            background = GradientDrawable().apply {
                cornerRadius = dp(3).toFloat()
                setColor(AttioTheme.subtle(isDark))
            }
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

    private fun showQuizSheet() {
        val (dialog, sheet) = createStyledBottomSheet()
        addSheetHeader(sheet, dialog, R.drawable.ic_sparkles_filled, AttioTheme.purple, "Đề trắc nghiệm tự động", "Lập trình Flutter · 3 câu mẫu")

        data class QuizQ(val q: String, val opts: List<String>, val ans: Int, val explain: String)
        val questions = listOf(
            QuizQ(
                "Trong Flutter, Widget nào có thể thay đổi trạng thái trong vòng đời?",
                listOf("StatelessWidget", "StatefulWidget", "InheritedTheme", "ConstWidget"),
                1,
                "StatefulWidget đi kèm đối tượng State cho phép gọi setState() để cập nhật giao diện."
            ),
            QuizQ(
                "Hàm nào được dùng để kích hoạt build lại UI trong StatefulWidget?",
                listOf("refresh()", "updateUI()", "setState()", "rebuild()"),
                2,
                "setState() báo cho Flutter framework biết trạng thái nội bộ đã thay đổi và cần vẽ lại."
            ),
            QuizQ(
                "Trong Kotlin, từ khóa nào dùng để khai báo biến chỉ gán một lần?",
                listOf("var", "val", "let", "final"),
                1,
                "val (value) tạo biến immutable reference, còn var có thể gán lại giá trị."
            )
        )
        var qIdx = 0
        val body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        sheet.addView(body)

        fun renderQ() {
            body.removeAllViews()
            val item = questions[qIdx]
            val qCard = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(16), dp(16), dp(16), dp(16))
                background = AttioTheme.cardDrawable(this@MainActivity, isDark, 16)
            }
            qCard.addView(TextView(this).apply {
                text = "Câu ${qIdx + 1}/${questions.size}"
                textSize = 12f
                setTypeface(null, Typeface.BOLD)
                setTextColor(AttioTheme.purple)
            })
            qCard.addView(TextView(this).apply {
                text = item.q
                textSize = 15f
                setTypeface(null, Typeface.BOLD)
                setTextColor(AttioTheme.ink(isDark))
                setPadding(0, dp(6), 0, dp(12))
            })
            val feedbackTv = TextView(this).apply {
                textSize = 13f
                visibility = View.GONE
                setPadding(0, dp(10), 0, 0)
            }
            item.opts.forEachIndexed { i, opt ->
                val optBtn = TextView(this).apply {
                    text = "${('A' + i)}. $opt"
                    textSize = 14f
                    setTextColor(AttioTheme.ink(isDark))
                    setPadding(dp(14), dp(11), dp(14), dp(11))
                    background = AttioTheme.cardRipple(this@MainActivity, isDark, 12)
                    setOnClickListener {
                        val correct = i == item.ans
                        feedbackTv.visibility = View.VISIBLE
                        feedbackTv.setTextColor(if (correct) AttioTheme.teal else AttioTheme.red)
                        feedbackTv.text = if (correct) "Chính xác! ${item.explain}" else "Chưa đúng. Đáp án đúng là ${'A' + item.ans}. ${item.explain}"
                    }
                }
                qCard.addView(optBtn, LinearLayout.LayoutParams(match, wrap).apply { bottomMargin = dp(8) })
            }
            qCard.addView(feedbackTv)
            body.addView(qCard)

            val nextBtn = TextView(this).apply {
                text = if (qIdx < questions.lastIndex) "Câu tiếp theo" else "Làm lại từ đầu"
                textSize = 14.5f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                setPadding(0, dp(13), 0, dp(13))
                background = AttioTheme.pillDrawable(this@MainActivity, AttioTheme.purple, radiusDp = 14)
                setOnClickListener { qIdx = (qIdx + 1) % questions.size; renderQ() }
            }
            body.addView(nextBtn, LinearLayout.LayoutParams(match, wrap).apply { topMargin = dp(12) })
        }
        renderQ()
        dialog.show()
    }

    private fun showFlashcardSheet() {
        val (dialog, sheet) = createStyledBottomSheet()
        addSheetHeader(sheet, dialog, R.drawable.ic_flashcards, AttioTheme.blue, "Flashcard ngắt quãng", "Chạm vào thẻ để lật mặt sau")

        val deck = listOf(
            "R8 & ProGuard" to "Thu gọn mã nguồn, xóa lớp/tài nguyên không dùng giúp giảm mạnh dung lượng APK release.",
            "SharedPreferences" to "Lưu trữ dữ liệu dạng key-value cục bộ như chế độ Sáng/Tối và cấu hình học kỳ.",
            "Kiến trúc Clean" to "Tách biệt Domain, Data và Presentation giúp mã nguồn dễ kiểm thử và bảo trì.",
            "Spaced Repetition" to "Phương pháp lặp lại ngắt quãng giúp tối ưu hóa trí nhớ dài hạn trước kỳ thi."
        )
        var idx = 0
        var flipped = false

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(20), dp(36), dp(20), dp(36))
            background = AttioTheme.cardRipple(this@MainActivity, isDark, 16)
        }
        val tagTv = TextView(this).apply {
            textSize = 11.5f
            setTypeface(null, Typeface.BOLD)
            setTextColor(AttioTheme.blue)
        }
        val mainTv = TextView(this).apply {
            textSize = 18f
            setTypeface(null, Typeface.BOLD)
            setTextColor(AttioTheme.ink(isDark))
            gravity = Gravity.CENTER
            setPadding(0, dp(10), 0, 0)
        }
        card.addView(tagTv)
        card.addView(mainTv)

        fun updateCard() {
            val (front, back) = deck[idx]
            tagTv.text = if (flipped) "ĐÁP ÁN · ${idx + 1}/${deck.size}" else "THUẬT NGỮ · ${idx + 1}/${deck.size}"
            mainTv.text = if (flipped) back else front
            mainTv.textSize = if (flipped) 14.5f else 19f
            mainTv.setTypeface(null, if (flipped) Typeface.NORMAL else Typeface.BOLD)
        }
        card.setOnClickListener { flipped = !flipped; updateCard() }
        updateCard()
        sheet.addView(card, LinearLayout.LayoutParams(match, wrap).apply { bottomMargin = dp(14) })

        val btnRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf("Khó" to AttioTheme.orange, "Bình thường" to AttioTheme.blue, "Dễ" to AttioTheme.teal).forEachIndexed { i, (label, col) ->
            val b = TextView(this).apply {
                text = label
                textSize = 13.5f
                setTypeface(null, Typeface.BOLD)
                setTextColor(col)
                gravity = Gravity.CENTER
                setPadding(0, dp(11), 0, dp(11))
                background = AttioTheme.cardRipple(this@MainActivity, isDark, 12)
                setOnClickListener {
                    idx = (idx + 1) % deck.size
                    flipped = false
                    updateCard()
                }
            }
            btnRow.addView(b, LinearLayout.LayoutParams(0, wrap, 1f).apply { if (i < 2) rightMargin = dp(8) })
        }
        sheet.addView(btnRow)
        dialog.show()
    }

    private fun showSummarySheet() {
        val (dialog, sheet) = createStyledBottomSheet()
        addSheetHeader(sheet, dialog, R.drawable.ic_doc_text, AttioTheme.orange, "Tóm tắt slide bài giảng", "Dán nội dung hoặc chọn bài học mẫu")

        val et = EditText(this).apply {
            hint = "Dán nội dung slide cần tóm tắt..."
            setTextColor(AttioTheme.ink(isDark))
            setHintTextColor(AttioTheme.subtle(isDark))
            textSize = 14f
            minLines = 3
            gravity = Gravity.TOP
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = AttioTheme.cardDrawable(this@MainActivity, isDark, 14)
        }
        sheet.addView(et, LinearLayout.LayoutParams(match, wrap).apply { bottomMargin = dp(10) })

        val resultCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(14), dp(14), dp(14))
            background = AttioTheme.cardDrawable(this@MainActivity, isDark, 14)
        }
        val resultTv = TextView(this).apply {
            text = "• Ý chính 1: Thiết kế tối giản giảm tải nhận thức khi tra cứu lịch học.\n• Ý chính 2: Tách biệt dữ liệu cục bộ bằng SharedPreferences giúp mở app nhanh hơn.\n• Ý chính 3: Kích hoạt R8 Minify & ShrinkResources giúp APK nhẹ tối đa."
            textSize = 13.5f
            setTextColor(AttioTheme.ink(isDark))
            setLineSpacing(dp(4).toFloat(), 1f)
        }
        resultCard.addView(resultTv)

        val btnRun = TextView(this).apply {
            text = "Tóm tắt ngay"
            textSize = 14.5f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(0, dp(12), 0, dp(12))
            background = AttioTheme.pillDrawable(this@MainActivity, AttioTheme.orange, radiusDp = 14)
            setOnClickListener {
                val input = et.text.toString().trim()
                if (input.isEmpty()) {
                    Toast.makeText(this@MainActivity, "Đã hiển thị bản tóm tắt mẫu.", Toast.LENGTH_SHORT).show()
                } else {
                    val sentences = input.split(Regex("[.\\n]+")).map { it.trim() }.filter { it.length > 6 }.take(4)
                    resultTv.text = if (sentences.isEmpty()) "• $input" else sentences.mapIndexed { i, s -> "• Ý chính ${i + 1}: $s" }.joinToString("\n")
                }
            }
        }
        sheet.addView(btnRun, LinearLayout.LayoutParams(match, wrap).apply { bottomMargin = dp(12) })
        sheet.addView(resultCard)
        dialog.show()
    }

    // ===================== PROFILE BOTTOM SHEET (MATCHES MOCKUP c31h5o) =====================

    private fun showProfileSheet() {
        val (dialog, sheet) = createStyledBottomSheet()
        addSheetHeader(
            sheet, dialog,
            R.drawable.ic_id_badge, AttioTheme.sky,
            "Hồ sơ sinh viên",
            "Học kỳ $selectedSemester · 2025–2026"
        )

        sheet.addView(TextView(this).apply {
            text = "Thẻ sinh viên điện tử trường Đại học Sư phạm Kỹ thuật Hưng Yên."
            textSize = 13.5f
            setTextColor(AttioTheme.muted(isDark))
            setPadding(0, 0, 0, dp(14))
            setLineSpacing(dp(2).toFloat(), 1f)
        })

        val summary = getScoreSummary()
        val (savedUser, _) = getSavedCredentials()
        val nameVal = if (savedUser.isNotEmpty()) savedUser else "Nguyễn Minh Anh"
        val msvVal = summary.optString("msv").ifEmpty { savedUser.ifEmpty { "10122048" } }
        val gpaVal = summary.optString("tbcTl4").let { if (it.isNotEmpty()) "$it / 4.00" else "3.80 / 4.00" }
        val tcVal = summary.optString("tcTl").let { if (it.isNotEmpty()) "$it TC" else "6 TC" }

        val infoCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = AttioTheme.cardDrawable(this@MainActivity, isDark, 16)
        }
        val pairs = listOf(
            "Họ và tên" to nameVal,
            "Mã sinh viên" to msvVal,
            "Lớp hành chính" to "125221.1 · CNTT",
            "GPA ($selectedSemester)" to gpaVal,
            "Tín chỉ" to tcVal
        )
        pairs.forEachIndexed { i, (k, v) ->
            if (i > 0) infoCard.addView(AttioTheme.hairlineDivider(this, isDark, marginStartDp = 16))
            val r = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(16), dp(13), dp(16), dp(13))
            }
            r.addView(TextView(this).apply {
                text = k
                textSize = 13.5f
                setTextColor(AttioTheme.muted(isDark))
            }, LinearLayout.LayoutParams(0, wrap, 1f))
            r.addView(TextView(this).apply {
                text = v
                textSize = 14f
                setTypeface(null, Typeface.BOLD)
                setTextColor(AttioTheme.ink(isDark))
                gravity = Gravity.END
            })
            infoCard.addView(r)
        }
        sheet.addView(infoCard, LinearLayout.LayoutParams(match, wrap).apply { bottomMargin = dp(14) })

        val actionRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val btnLogin = TextView(this).apply {
            text = if (savedUser.isEmpty()) "Đăng nhập cổng SV" else "Đổi tài khoản"
            textSize = 13.5f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(0, dp(12), 0, dp(12))
            background = AttioTheme.pillDrawable(this@MainActivity, AttioTheme.logoBg(isDark), radiusDp = 14)
            setTextColor(AttioTheme.logoInk(isDark))
            setOnClickListener { dialog.dismiss(); askCredentials(firstRun = false) }
        }
        val btnGrades = TextView(this).apply {
            text = "Xem điểm (PIN)"
            textSize = 13.5f
            setTypeface(null, Typeface.BOLD)
            setTextColor(AttioTheme.ink(isDark))
            gravity = Gravity.CENTER
            setPadding(0, dp(12), 0, dp(12))
            background = AttioTheme.cardRipple(this@MainActivity, isDark, 14)
            setOnClickListener { dialog.dismiss(); onScoreClicked() }
        }
        actionRow.addView(btnLogin, LinearLayout.LayoutParams(0, wrap, 1f).apply { rightMargin = dp(8) })
        actionRow.addView(btnGrades, LinearLayout.LayoutParams(0, wrap, 1f))
        sheet.addView(actionRow)
        dialog.show()
    }

    // ===================== QUICK MENU & SEARCH SHEETS =====================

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
            "Môn học & Điểm (PIN)" to { dialog.dismiss(); onScoreClicked() },
            "Lịch học hôm nay" to { dialog.dismiss(); showPage(2) },
            "Lịch thi sắp tới" to { dialog.dismiss(); showPage(4) },
            "Hồ sơ sinh viên" to { dialog.dismiss(); showProfileSheet() },
            "Thông báo mới nhất" to { dialog.dismiss(); showPage(1) },
            "Tạo đề trắc nghiệm AI" to { dialog.dismiss(); showPage(3); showQuizSheet() },
            "Flashcard ôn tập ngắt quãng" to { dialog.dismiss(); showPage(3); showFlashcardSheet() },
            "Tóm tắt slide bài giảng" to { dialog.dismiss(); showPage(3); showSummarySheet() },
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

    private fun showTeachersOrPortalDialog() {
        val (dialog, sheet) = createStyledBottomSheet()
        addSheetHeader(sheet, dialog, R.drawable.ic_users, AttioTheme.royalBlue, "Giảng viên & Lớp", "Danh sách giảng viên phụ trách")

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = AttioTheme.cardDrawable(this@MainActivity, isDark, 16)
        }
        val list = listOf(
            "ThS. Nguyễn Đức Minh" to "Lập trình Flutter nâng cao",
            "TS. Trần Quốc Bảo" to "Kiến trúc phần mềm",
            "ThS. Lê Hoàng Nam" to "An toàn thông tin"
        )
        list.forEachIndexed { i, (gv, mon) ->
            if (i > 0) card.addView(AttioTheme.hairlineDivider(this, isDark, marginStartDp = 16))
            val r = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(16), dp(13), dp(16), dp(13))
            }
            r.addView(TextView(this).apply {
                text = gv
                textSize = 14.5f
                setTypeface(null, Typeface.BOLD)
                setTextColor(AttioTheme.ink(isDark))
            })
            r.addView(TextView(this).apply {
                text = mon
                textSize = 12.5f
                setTextColor(AttioTheme.muted(isDark))
            })
            card.addView(r)
        }
        sheet.addView(card, LinearLayout.LayoutParams(match, wrap).apply { bottomMargin = dp(12) })
        sheet.addView(TextView(this).apply {
            text = "Mở Cổng SV trực tuyến"
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
            setTextColor(AttioTheme.logoInk(isDark))
            gravity = Gravity.CENTER
            setPadding(0, dp(12), 0, dp(12))
            background = AttioTheme.pillDrawable(this@MainActivity, AttioTheme.logoBg(isDark), radiusDp = 14)
            setOnClickListener { dialog.dismiss(); openWeb("Cổng SV UTEHY", "$base/", false, "lichhoc") }
        })
        dialog.show()
    }

    // ===================== PIN & GRADES SUB-PAGE (PRESERVED) =====================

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

    private fun renderExamSubPage() {
        val prefs = getSharedPreferences("app", MODE_PRIVATE)
        val raw = prefs.getString("lichthi_json", "[]") ?: "[]"
        val lastTime = prefs.getString("lichthi_time", "") ?: ""
        examStatusTv.text = if (lastTime.isEmpty()) "Chưa đồng bộ" else "Cập nhật: $lastTime"
        examListBox.removeAllViews()

        val weeks = try { JSONArray(raw) } catch (_: Exception) { JSONArray() }
        if (weeks.length() == 0) {
            examListBox.addView(TextView(this).apply {
                text = "Chưa có dữ liệu lịch thi. Nhấn Đồng bộ ở góc trên để tải từ cổng trường."
                textSize = 14f
                setTextColor(AttioTheme.muted(isDark))
                gravity = Gravity.CENTER
                setPadding(dp(16), dp(36), dp(16), dp(16))
            })
            return
        }

        for (w in 0 until weeks.length()) {
            val week = weeks.getJSONObject(w)
            examListBox.addView(sectionLabel(week.optString("tuan", "Lịch thi")))
            val rows = week.getJSONArray("rows")
            for (r in 0 until rows.length()) {
                val c = rows.getJSONArray(r)
                val ngay = c.optString(0)
                val gio = c.optString(1)
                val mon = c.optString(2).ifEmpty { "Chưa rõ môn" }
                val phong = c.optString(3)
                val note = c.optString(4)
                val meta = listOf(phong, note).filter { it.isNotEmpty() }.joinToString(" · ")
                examListBox.addView(
                    makeScheduleAccentCard(AttioTheme.orange, listOf(ngay, gio).filter { it.isNotEmpty() }.joinToString(" · "), mon, meta),
                    LinearLayout.LayoutParams(match, wrap).apply { bottomMargin = dp(10) }
                )
            }
        }
    }

    private fun renderScoreSubPage() {
        val prefs = getSharedPreferences("app", MODE_PRIVATE)
        val raw = prefs.getString("diem_json", "{}") ?: "{}"
        val lastTime = prefs.getString("diem_time", "") ?: ""
        scoreStatusTv.text = if (lastTime.isEmpty()) "Chưa đồng bộ" else "Cập nhật: $lastTime"
        scoreListBox.removeAllViews()

        val rootObj = try { JSONObject(raw) } catch (_: Exception) { JSONObject() }
        val summary = rootObj.optJSONObject("summary") ?: JSONObject()
        val rows = rootObj.optJSONArray("rows") ?: JSONArray()

        if (rows.length() == 0 && summary.length() == 0) {
            scoreListBox.addView(TextView(this).apply {
                text = "Chưa có dữ liệu điểm. Nhấn Đồng bộ ở góc trên để tải bảng điểm."
                textSize = 14f
                setTextColor(AttioTheme.muted(isDark))
                gravity = Gravity.CENTER
                setPadding(dp(16), dp(36), dp(16), dp(16))
            })
            return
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
            val line = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, dp(3), 0, dp(3))
            }
            line.addView(TextView(this).apply {
                text = label
                textSize = 13f
                setTextColor(AttioTheme.muted(isDark))
            }, LinearLayout.LayoutParams(0, wrap, 1f))
            line.addView(TextView(this).apply {
                text = value
                textSize = 13.5f
                setTypeface(null, Typeface.BOLD)
                setTextColor(AttioTheme.ink(isDark))
            })
            sumCard.addView(line)
        }

        addLine("Mã sinh viên", summary.optString("msv"))
        addLine("Xếp loại (Hệ 4)", summary.optString("xl4"))
        addLine("TBC học tập (Hệ 4)", summary.optString("tbcHt4"))
        addLine("TBC tích lũy (Hệ 4)", summary.optString("tbcTl4"))
        addLine("Số tín chỉ tích lũy", summary.optString("tcTl"))
        addLine("TBC tích lũy (Hệ 10)", summary.optString("tbcTl10"))
        scoreListBox.addView(sumCard, LinearLayout.LayoutParams(match, wrap).apply { bottomMargin = dp(12) })

        // Recompute TBC (excluding GDTC, GDQP, etc.)
        var weightedSum = 0.0
        var totalTc = 0.0
        var counted = 0
        for (i in 0 until rows.length()) {
            val c = rows.getJSONArray(i)
            val m = c.optString(3).lowercase(Locale.getDefault())
            if (m.contains("thể chất") || m.contains("quốc phòng") || m.contains("gdqp") ||
                m.contains("gdtc") || m.contains("thể lực") ||
                m.contains("tiếng anh tăng cường") || m.contains("tiếng anh đầu vào")
            ) continue
            val tcVal = c.optString(1).replace(",", ".").toDoubleOrNull() ?: 0.0
            val sVal = c.optString(5).replace(",", ".").toDoubleOrNull()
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
            background = AttioTheme.pillDrawable(
                this@MainActivity,
                AttioTheme.softTint(isDark, "#E6F4F1", "#132926"),
                radiusDp = 14
            )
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

        for (i in 0 until rows.length()) {
            val c = rows.getJSONArray(i)
            val tc = c.optString(1)
            val mon = c.optString(3)
            val thi = c.optString(4)
            val tbchp = c.optString(5)
            val chu = c.optString(6)

            val card = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(14), dp(12), dp(14), dp(12))
                background = AttioTheme.cardDrawable(this@MainActivity, isDark, 14)
            }
            val mid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            mid.addView(TextView(this).apply {
                text = mon
                textSize = 14f
                setTypeface(null, Typeface.BOLD)
                setTextColor(AttioTheme.ink(isDark))
            })
            val meta = listOfNotNull(
                if (tc.isNotEmpty()) "$tc TC" else null,
                if (thi.isNotEmpty()) "Thi: $thi" else null
            ).joinToString(" · ")
            if (meta.isNotEmpty()) {
                mid.addView(TextView(this).apply {
                    text = meta
                    textSize = 12f
                    setTextColor(AttioTheme.muted(isDark))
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
                setPadding(dp(10), dp(5), dp(10), dp(5))
                background = AttioTheme.pillDrawable(this@MainActivity, AttioTheme.teal, radiusDp = 10)
            })
            scoreListBox.addView(card, LinearLayout.LayoutParams(match, wrap).apply { bottomMargin = dp(8) })
        }
    }

    // ===================== LOGIN DIALOG (ATTIO MINIMALIST + PERSISTENT LOGIN) =====================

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
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(AttioTheme.logoBg(isDark))
            }
        }
        badge.addView(TextView(this).apply {
            text = "U"
            textSize = 22f
            setTypeface(null, Typeface.BOLD)
            setTextColor(AttioTheme.logoInk(isDark))
            gravity = Gravity.CENTER
        }, FrameLayout.LayoutParams(match, match))
        card.addView(badge, LinearLayout.LayoutParams(dp(48), dp(48)).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            bottomMargin = dp(12)
        })

        card.addView(TextView(this).apply {
            text = "Đăng nhập cổng SV"
            textSize = 19f
            setTypeface(null, Typeface.BOLD)
            setTextColor(AttioTheme.ink(isDark))
            gravity = Gravity.CENTER
        })
        card.addView(TextView(this).apply {
            text = "Tự động ghi nhớ và đồng bộ lịch học, lịch thi & điểm"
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

        val btnLogin = TextView(this).apply {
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
        }
        card.addView(btnLogin, LinearLayout.LayoutParams(match, wrap))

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

    // ===================== AUTO SYNC (PRESERVED) =====================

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
                            step = 2
                            w.loadUrl(lichThiUrl)
                        }
                    }
                    2 -> {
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
                            step = 3
                            w.loadUrl(diemUrl)
                        }
                    }
                    3 -> {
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

    // ===================== APP UPDATE CHECK (PRESERVED) =====================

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
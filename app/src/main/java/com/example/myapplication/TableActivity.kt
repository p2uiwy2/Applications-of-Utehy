package com.example.myapplication

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.webkit.CookieManager
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONArray
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class TableActivity : AppCompatActivity() {

    companion object {
        private const val SIX_HOURS_MS = 6L * 60L * 60L * 1000L

        val JS_EXTRACT = """
            (function() {
                var tuanChon = '';
                document.querySelectorAll('select').forEach(function(s) {
                    var o = s.options[s.selectedIndex];
                    if (o && /Tuần\s*\d+/i.test(o.text)) {
                        tuanChon = o.text.trim().replace(/\s+/g, ' ');
                    }
                });

                function tim(header, tu) {
                    for (var i = 0; i < header.length; i++) {
                        if (header[i].toLowerCase().indexOf(tu) >= 0) return i;
                    }
                    return -1;
                }

                function tieuDe(t) {
                    var el = t;
                    for (var d = 0; d < 4 && el; d++) {
                        var p = el.previousElementSibling;
                        while (p) {
                            var m = (p.innerText || '').normalize('NFC').match(/Lịch tuần thứ\s*\d+/i);
                            if (m) return m[0];
                            p = p.previousElementSibling;
                        }
                        el = el.parentElement;
                    }
                    return null;
                }

                var out = [];
                document.querySelectorAll('table').forEach(function(t) {
                    if (t.querySelector('table')) return;
                    var trs = t.querySelectorAll('tr');
                    if (!trs.length) return;

                    var header = [];
                    trs[0].querySelectorAll('th,td').forEach(function(c) {
                        header.push(c.innerText.trim().replace(/\s+/g, ' ').normalize('NFC'));
                    });
                    var iThu = tim(header, 'thứ');
                    var iTiet = tim(header, 'tiết');
                    var iMon = tim(header, 'tên môn');
                    var iPhong = tim(header, 'phòng');
                    var iGv = tim(header, 'giảng viên');
                    if (iThu < 0 || iMon < 0) return;

                    var rows = [];
                    for (var r = 1; r < trs.length; r++) {
                        var cs = trs[r].querySelectorAll('td');
                        if (!cs.length) continue;
                        var g = function(i) {
                            return (i >= 0 && cs[i]) ? cs[i].innerText.trim().replace(/\s+/g, ' ') : '';
                        };
                        rows.push([g(iThu), g(iTiet), g(iMon), g(iPhong), g(iGv)]);
                    }
                    if (rows.length) {
                        out.push({ tuan: tieuDe(t) || tuanChon || '', rows: rows });
                    }
                });

                if (out.length >= 2 && !/Tuần\s*\d+/i.test(out[0].tuan)) {
                    var mNext = (out[1].tuan || '').match(/(\d+)/);
                    if (mNext) {
                        var curNum = parseInt(mNext[1], 10) - 1;
                        if (curNum > 0) out[0].tuan = 'Lịch tuần thứ ' + curNum;
                    }
                }
                for (var k = 0; k < out.length; k++) {
                    if (!out[k].tuan) out[k].tuan = 'Thời khóa biểu';
                }
                return out;
            })();
        """.trimIndent()

        val JS_EXTRACT_EXAM = """
            (function() {
                var kyThi = '';
                document.querySelectorAll('select').forEach(function(s) {
                    var o = s.options[s.selectedIndex];
                    if (o && /(Học kỳ|Đợt|Năm học)/i.test(o.text)) {
                        var t = o.text.trim().replace(/\s+/g, ' ');
                        if (t) kyThi = kyThi ? (kyThi + ' · ' + t) : t;
                    }
                });

                function timNhieu(header, arr, loaiTru) {
                    for (var i = 0; i < header.length; i++) {
                        var h = header[i].toLowerCase();
                        if (loaiTru) {
                            var skip = false;
                            for (var j = 0; j < loaiTru.length; j++) {
                                if (h.indexOf(loaiTru[j]) >= 0) { skip = true; break; }
                            }
                            if (skip) continue;
                        }
                        for (var k = 0; k < arr.length; k++) {
                            if (h.indexOf(arr[k]) >= 0) return i;
                        }
                    }
                    return -1;
                }

                var out = [];
                document.querySelectorAll('table').forEach(function(t) {
                    if (t.querySelector('table')) return;
                    var trs = t.querySelectorAll('tr');
                    if (trs.length < 2) return;

                    var header = [];
                    trs[0].querySelectorAll('th,td').forEach(function(c) {
                        header.push(c.innerText.trim().replace(/\s+/g, ' ').normalize('NFC'));
                    });

                    var iMon = timNhieu(header, ['tên học phần', 'tên môn', 'tên hp', 'tên lớp'], ['mã']);
                    if (iMon < 0) {
                        iMon = timNhieu(header, ['học phần', 'môn thi', 'môn học'], ['mã']);
                    }
                    var iNgay = timNhieu(header, ['ngày thi', 'ngày'], null);
                    var iGio = timNhieu(header, ['giờ thi', 'ca thi', 'giờ', 'tiết', 'thời gian'], null);
                    var iPhong = timNhieu(header, ['phòng thi', 'phòng', 'địa điểm'], null);
                    var iNote = timNhieu(header, ['sbd', 'số báo danh', 'hình thức', 'ghi chú', 'nhóm'], null);
                    if (iMon < 0 || (iNgay < 0 && iGio < 0 && iPhong < 0)) return;

                    var rows = [];
                    for (var r = 1; r < trs.length; r++) {
                        var cs = trs[r].querySelectorAll('td');
                        if (!cs.length) continue;
                        var g = function(i) {
                            return (i >= 0 && cs[i]) ? cs[i].innerText.trim().replace(/\s+/g, ' ') : '';
                        };
                        var mon = g(iMon);
                        if (/^\d+$/.test(mon) && cs[iMon + 1]) {
                            var nextTxt = cs[iMon + 1].innerText.trim().replace(/\s+/g, ' ');
                            if (nextTxt && !/^\d+$/.test(nextTxt)) mon = nextTxt;
                        }
                        if (!mon) continue;
                        rows.push([g(iNgay), g(iGio), mon, g(iPhong), g(iNote)]);
                    }
                    if (rows.length) {
                        out.push({ tuan: kyThi || 'Lịch thi', rows: rows });
                    }
                });
                return out;
            })();
        """.trimIndent()

        // Bộ trích xuất đầy đủ cho trang điểm UTEHY (bắt chuẩn cột Kỳ thứ + tổng quan)
        val JS_EXTRACT_SCORE = """
            (function() {
                var bodyText = (document.body.innerText || '').normalize('NFC');
                function grab(re) {
                    var m = bodyText.match(re);
                    return m ? m[1].trim() : '';
                }
                var summary = {
                    msv: grab(/Mã sinh viên\s*:\s*([A-Za-z0-9]+)/i),
                    xl4: grab(/Xếp loại học tập\s*\(Hệ 4\)\s*:\s*([^\n\r]+)/i),
                    xl10: grab(/Xếp loại học tập\s*\(Hệ 10\)\s*:\s*([^\n\r]+)/i),
                    tbcHt4: grab(/TBC học tập\s*\(Hệ 4\)\s*:\s*([0-9.,]+)/i),
                    tbcTl4: grab(/TBC tích lũy\s*\(Hệ 4\)\s*:\s*([0-9.,]+)/i),
                    tcTl: grab(/Số tín chỉ tích lũy\s*:\s*([0-9\s\/]+)/i),
                    tcHt: grab(/Số tín chỉ học tập\s*:\s*([0-9]+)/i),
                    tbcTl10: grab(/TBC tích lũy\s*\(Hệ 10\)\s*:\s*([0-9.,]+)/i)
                };

                function timNhieu(header, arr, loaiTru) {
                    for (var i = 0; i < header.length; i++) {
                        var h = header[i].toLowerCase();
                        if (loaiTru) {
                            var skip = false;
                            for (var j = 0; j < loaiTru.length; j++) {
                                if (h.indexOf(loaiTru[j]) >= 0) { skip = true; break; }
                            }
                            if (skip) continue;
                        }
                        for (var k = 0; k < arr.length; k++) {
                            if (h.indexOf(arr[k]) >= 0) return i;
                        }
                    }
                    return -1;
                }

                var rows = [];
                document.querySelectorAll('table').forEach(function(t) {
                    if (t.querySelector('table')) return;
                    var trs = t.querySelectorAll('tr');
                    if (trs.length < 2) return;

                    var header = [];
                    trs[0].querySelectorAll('th,td').forEach(function(c) {
                        header.push(c.innerText.trim().replace(/\s+/g, ' ').normalize('NFC'));
                    });

                    var iKy = timNhieu(header, ['kỳ thứ', 'học kỳ', 'kỳ học', 'kỳ'], ['đăng ký']);
                    var iMon = timNhieu(header, ['tên học phần', 'tên môn', 'tên hp'], ['mã']);
                    if (iMon < 0) iMon = timNhieu(header, ['học phần', 'môn học'], ['mã']);
                    var iTc = timNhieu(header, ['số tc', 'tín chỉ', 'tc', 'đvht'], null);
                    var iTp = timNhieu(header, ['điểm thành phần', 'thành phần', 'quá trình', 'đqt', 'tp1'], null);
                    var iThi = timNhieu(header, ['điểm thi', 'thi lần 1', 'thi'], ['phòng', 'ngày', 'giờ']);
                    var iTbchp = timNhieu(header, ['tbchp', 'tổng kết', 'tk hp', 'điểm tk', 'tk10', 'hệ 10'], null);
                    var iChu = timNhieu(header, ['điểm chữ', 'chữ'], null);

                    if (iMon < 0 || (iTbchp < 0 && iThi < 0 && iTp < 0)) return;

                    for (var r = 1; r < trs.length; r++) {
                        var cs = trs[r].querySelectorAll('td');
                        if (!cs.length) continue;
                        var g = function(i) {
                            return (i >= 0 && cs[i]) ? cs[i].innerText.trim().replace(/\s+/g, ' ') : '';
                        };
                        var mon = g(iMon);
                        if (!mon || /^(\d+|stt)$/i.test(mon)) continue;
                        var ky = g(iKy);
                        if (!ky && cs.length > 1) {
                            var c1 = (cs[1].innerText || '').trim();
                            if (/^[1-9]\d?$/.test(c1)) ky = c1;
                        }
                        var rowText = (trs[r].innerText || '').normalize('NFC').toLowerCase();
                        var evalLink = '';
                        var links = trs[r].querySelectorAll('a[href]');
                        for (var li = 0; li < links.length; li++) {
                            var href = links[li].getAttribute('href') || '';
                            var ltxt = (links[li].innerText || '').normalize('NFC').toLowerCase();
                            if (/đánh giá|khảo sát|danhgia|khaosat/i.test(ltxt + ' ' + href)) {
                                try { evalLink = new URL(href, location.href).href; } catch (e) { evalLink = href; }
                                break;
                            }
                        }
                        var tp = g(iTp), thi = g(iThi), tbchp = g(iTbchp), chu = g(iChu);
                        var scoreEmpty = (!tbchp || tbchp === '-') && (!thi || thi === '-');
                        var needEval = (evalLink !== '') || (scoreEmpty && /đánh giá|khảo sát/i.test(rowText));
                        rows.push([ky, g(iTc), tp, mon, thi, tbchp, chu, needEval ? '1' : '0', evalLink]);
                    }
                });

                return { summary: summary, rows: rows };
            })();
        """.trimIndent()

        // Trích xuất thông tin sinh viên thật từ qldaotao.utehy.edu.vn/SinhVien/ThongTinSinhVien
        val JS_EXTRACT_PROFILE = """
            (function() {
                var bodyText = (document.body.innerText || '').normalize('NFC');
                function clean(s) { return (s || '').replace(/\s+/g, ' ').trim(); }
                function findByLabel(patterns) {
                    var rows = document.querySelectorAll('tr');
                    for (var i = 0; i < rows.length; i++) {
                        var cells = rows[i].querySelectorAll('th,td');
                        for (var c = 0; c < cells.length - 1; c++) {
                            var label = clean(cells[c].innerText).toLowerCase();
                            for (var p = 0; p < patterns.length; p++) {
                                if (label.indexOf(patterns[p]) >= 0) {
                                    var val = clean(cells[c + 1].innerText);
                                    if (val && val.length < 120) return val;
                                }
                            }
                        }
                    }
                    var els = document.querySelectorAll('label, span, div, p, strong, b');
                    for (var j = 0; j < els.length; j++) {
                        var t = clean(els[j].innerText);
                        if (t.length > 80) continue;
                        var tl = t.toLowerCase();
                        for (var q = 0; q < patterns.length; q++) {
                            if (tl.indexOf(patterns[q]) >= 0) {
                                var m = t.match(/:\s*(.+)$/);
                                if (m && clean(m[1])) return clean(m[1]);
                                var next = els[j].nextElementSibling;
                                if (next) {
                                    var nv = clean(next.innerText);
                                    if (nv && nv.length < 100) return nv;
                                }
                            }
                        }
                    }
                    return '';
                }
                var hoTen = findByLabel(['họ và tên', 'họ tên', 'tên sinh viên']);
                if (!hoTen) {
                    var navUser = document.querySelector('.user-name, .navbar-right a, .dropdown-toggle, a[href*="ThongTinSinhVien"]');
                    if (navUser) {
                        var nt = clean(navUser.innerText).replace(/xin chào/i, '').trim();
                        if (nt && !/^\d+$/.test(nt) && nt.length > 2 && nt.length < 60) hoTen = nt;
                    }
                }
                var maSv = findByLabel(['mã sinh viên', 'mã sv']);
                if (!maSv) {
                    var m1 = bodyText.match(/Mã\s*(?:sinh viên|SV)\s*:\s*([A-Za-z0-9]+)/i);
                    if (m1) maSv = clean(m1[1]);
                }
                var maLop = '';
                var mLop = bodyText.match(/Học\s*lớp\s*:\s*([^\n\r,|]+)/i);
                if (mLop) maLop = clean(mLop[1]);
                if (!maLop) maLop = findByLabel(['lớp hành chính', 'tên lớp', 'mã lớp', 'lớp']);
                var chucVu = findByLabel(['chức vụ']);
                return { hoTen: hoTen, maSv: maSv, maLop: maLop, chucVu: chucVu };
            })();
        """.trimIndent()
    }

    private var isDark = false
    private var accentColor = AttioTheme.blue
    private val match = LinearLayout.LayoutParams.MATCH_PARENT
    private val wrap = LinearLayout.LayoutParams.WRAP_CONTENT

    private lateinit var mode: String
    private var isExam = false

    private lateinit var rootView: LinearLayout
    private lateinit var listBox: LinearLayout
    private lateinit var tvStatus: TextView
    private lateinit var btnUpdate: TextView
    private var isUpdating = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        isDark = getSharedPreferences("app", MODE_PRIVATE).getBoolean("dark_mode", false)
        mode = intent.getStringExtra("mode") ?: "lichhoc"
        isExam = mode == "lichthi"
        accentColor = if (isExam) AttioTheme.orange else AttioTheme.blue

        window.statusBarColor = AttioTheme.bg(isDark)
        window.navigationBarColor = AttioTheme.bg(isDark)

        rootView = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(AttioTheme.bg(isDark))
            fitsSystemWindows = true
        }

        val headerBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(AttioTheme.bg(isDark))
            setPadding(dp(18), dp(14), dp(18), dp(12))
        }
        val titleCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, wrap, 1f)
        }
        titleCol.addView(TextView(this).apply {
            text = if (isExam) "Lịch thi" else "Thời khóa biểu"
            textSize = 22f
            setTypeface(null, Typeface.BOLD)
            setTextColor(AttioTheme.ink(isDark))
        })
        tvStatus = TextView(this).apply {
            textSize = 12f
            setTextColor(AttioTheme.muted(isDark))
        }
        titleCol.addView(tvStatus)
        headerBar.addView(titleCol)

        btnUpdate = TextView(this).apply {
            text = "Cập nhật"
            textSize = 12.5f
            setTypeface(null, Typeface.BOLD)
            setTextColor(AttioTheme.logoInk(isDark))
            setPadding(dp(14), dp(8), dp(14), dp(8))
            background = AttioTheme.pillDrawable(this@TableActivity, AttioTheme.logoBg(isDark), radiusDp = 18)
            setOnClickListener { silentUpdate(showToast = true) }
        }
        headerBar.addView(btnUpdate)
        rootView.addView(headerBar)

        listBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(6), dp(18), dp(24))
        }
        rootView.addView(ScrollView(this).apply { addView(listBox) }, LinearLayout.LayoutParams(match, 0, 1f))
        setContentView(rootView)

        renderData(intent.getStringExtra("data"))
        checkAutoUpdate()
    }

    private fun dp(v: Int): Int = AttioTheme.dp(this, v)

    private fun renderData(overrideJson: String?) {
        val prefs = getSharedPreferences("app", MODE_PRIVATE)
        val raw = overrideJson ?: prefs.getString("${mode}_json", "[]") ?: "[]"
        val lastTime = prefs.getString("${mode}_time", "") ?: ""
        tvStatus.text = if (lastTime.isEmpty()) "Chưa có dữ liệu lưu" else lastTime
        listBox.removeAllViews()
        val weeks = try { JSONArray(raw) } catch (e: Exception) { JSONArray() }
        for (w in 0 until weeks.length()) {
            val week = weeks.getJSONObject(w)
            listBox.addView(TextView(this).apply {
                text = week.optString("tuan", if (isExam) "Lịch thi" else "Thời khóa biểu")
                textSize = 14f
                setTypeface(null, Typeface.BOLD)
                setTextColor(AttioTheme.muted(isDark))
                setPadding(dp(2), dp(12), dp(2), dp(8))
            })
            val rows = week.getJSONArray("rows")
            for (r in 0 until rows.length()) {
                val c = rows.getJSONArray(r)
                val card = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    setPadding(dp(14), dp(14), dp(14), dp(14))
                    background = AttioTheme.cardDrawable(this@TableActivity, isDark, 16)
                }
                card.addView(View(this).apply {
                    background = GradientDrawable().apply {
                        cornerRadius = dp(3).toFloat()
                        setColor(accentColor)
                    }
                }, LinearLayout.LayoutParams(dp(3), match).apply { rightMargin = dp(12) })
                val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                val metaTop = listOf(c.optString(0), c.optString(1)).filter { it.isNotEmpty() }.joinToString(" · ")
                if (metaTop.isNotEmpty()) {
                    col.addView(TextView(this).apply {
                        text = metaTop
                        textSize = 12f
                        setTextColor(AttioTheme.muted(isDark))
                    })
                }
                col.addView(TextView(this).apply {
                    text = c.optString(2)
                    textSize = 15f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(AttioTheme.ink(isDark))
                    setPadding(0, dp(2), 0, dp(2))
                })
                val metaSub = listOf(c.optString(3), c.optString(4)).filter { it.isNotEmpty() }.joinToString(" · ")
                if (metaSub.isNotEmpty()) {
                    col.addView(TextView(this).apply {
                        text = metaSub
                        textSize = 12.5f
                        setTextColor(AttioTheme.muted(isDark))
                    })
                }
                card.addView(col, LinearLayout.LayoutParams(0, wrap, 1f))
                val lp = LinearLayout.LayoutParams(match, wrap)
                lp.setMargins(0, 0, 0, dp(10))
                listBox.addView(card, lp)
            }
        }
    }

    private fun checkAutoUpdate() {
        val prefs = getSharedPreferences("app", MODE_PRIVATE)
        val lastTs = prefs.getLong("${mode}_ts", 0L)
        if (isWifiConnected() && (System.currentTimeMillis() - lastTs >= SIX_HOURS_MS)) {
            silentUpdate(showToast = false)
        }
    }

    private fun isWifiConnected(): Boolean {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
    }

    private fun silentUpdate(showToast: Boolean) {
        if (isUpdating) return
        val prefs = getSharedPreferences("app", MODE_PRIVATE)
        val url = prefs.getString("url_$mode", null) ?: return
        val js = if (isExam) JS_EXTRACT_EXAM else JS_EXTRACT
        isUpdating = true
        btnUpdate.text = "Đang tải..."

        val w = WebView(this)
        w.settings.javaScriptEnabled = true
        w.settings.domStorageEnabled = true
        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(w, true)
        w.visibility = View.INVISIBLE
        rootView.addView(w, LinearLayout.LayoutParams(1, 1))
        var done = false

        fun finishWeb() {
            isUpdating = false
            btnUpdate.text = "Cập nhật"
            rootView.removeView(w)
            w.destroy()
        }

        w.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, u: String?) {
                if (done) return
                done = true
                CookieManager.getInstance().flush()
                view?.evaluateJavascript(js) { result ->
                    val raw = result ?: "[]"
                    val arr = try { JSONArray(raw) } catch (e: Exception) { JSONArray() }
                    if (arr.length() > 0) {
                        val now = System.currentTimeMillis()
                        val timeStr = SimpleDateFormat("HH:mm dd/MM/yyyy", Locale.getDefault()).format(Date(now))
                        prefs.edit()
                            .putString("${mode}_json", raw)
                            .putString("${mode}_time", timeStr)
                            .putLong("${mode}_ts", now)
                            .apply()
                        renderData(raw)
                        if (showToast) Toast.makeText(this@TableActivity, "Đã cập nhật!", Toast.LENGTH_SHORT).show()
                    }
                    finishWeb()
                }
            }

            override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
                if (done || request?.isForMainFrame != true) return
                done = true
                finishWeb()
            }
        }
        w.loadUrl(url)
    }
}
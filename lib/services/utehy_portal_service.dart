import 'dart:convert';
import 'dart:io';
import 'package:html/dom.dart' as dom;
import 'package:html/parser.dart' as html_parser;
import 'package:intl/intl.dart';
import 'package:webview_flutter/webview_flutter.dart';
import '../models/models.dart';
import 'storage_service.dart';

typedef _PortalHttpResponse = ({
  int statusCode,
  String body,
  Uri finalUri,
});

class UtehyPortalService {
  UtehyPortalService({required this.storage});

  static const String baseUrl = 'https://qldaotao.utehy.edu.vn';
  static const String loginUrl = '$baseUrl/DangNhap/Login';
  static const String profileUrl = '$baseUrl/SinhVien/ThongTinSinhVien';
  static const String scheduleUrl = '$baseUrl/TraCuuLichHoc/Index';
  static const String examUrl = '$baseUrl/TraCuuLichThi/Index';
  static const String gradesUrl = '$baseUrl/TraCuuDiem/Index';

  static const String _userAgent =
      'Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36';

  static const Set<String> _cookieAttrNames = {
    'path',
    'domain',
    'expires',
    'max-age',
    'samesite',
    'httponly',
    'secure',
    'priority',
  };

  final StorageService storage;
  final HttpClient _httpClient = HttpClient()
    ..connectionTimeout = const Duration(seconds: 20)
    ..autoUncompress = true;
  final Map<String, String> _cookies = {};

  Map<String, String> get cookies => Map.unmodifiable(_cookies);

  void loadPersistedCookies() {
    _cookies
      ..clear()
      ..addAll(storage.getCookies());
  }

  /// Syncs session cookies into the native WebViewCookieManager so that
  /// `webview_flutter` (e.g. course evaluation / survey pages) shares login.
  Future<void> syncCookiesToWebView() async {
    final manager = WebViewCookieManager();
    for (final entry in _cookies.entries) {
      if (entry.key.trim().isEmpty) continue;
      try {
        await manager.setCookie(
          WebViewCookie(
            name: entry.key,
            value: entry.value,
            domain: 'qldaotao.utehy.edu.vn',
            path: '/',
          ),
        );
      } catch (_) {}
    }
  }

  Future<void> mergeCookieHeader(String cookieHeader) async {
    for (final part in cookieHeader.split(';')) {
      final idx = part.indexOf('=');
      if (idx <= 0) continue;
      final name = part.substring(0, idx).trim();
      final value = part.substring(idx + 1).trim();
      if (name.isEmpty || _cookieAttrNames.contains(name.toLowerCase())) {
        continue;
      }
      if (value.isEmpty || value.toLowerCase() == 'deleted') {
        _cookies.remove(name);
      } else {
        _cookies[name] = value;
      }
    }
    await storage.saveCookies(_cookies);
    await syncCookiesToWebView();
  }

  String _cookieHeader() =>
      _cookies.entries.map((e) => '${e.key}=${e.value}').join('; ');

  void _captureResponseCookies(HttpClientResponse response) {
    for (final cookie in response.cookies) {
      final name = cookie.name.trim();
      final value = cookie.value;
      if (name.isEmpty) continue;
      if (value.isEmpty ||
          value.toLowerCase() == 'deleted' ||
          (cookie.maxAge != null && cookie.maxAge! <= 0)) {
        _cookies.remove(name);
      } else {
        _cookies[name] = value;
      }
    }

    // Fallback: parse raw Set-Cookie headers individually if any non-standard cookie exists
    final rawSetCookies = response.headers[HttpHeaders.setCookieHeader];
    if (rawSetCookies != null) {
      for (final raw in rawSetCookies) {
        final firstPair = raw.split(';').first.trim();
        final idx = firstPair.indexOf('=');
        if (idx <= 0) continue;
        final name = firstPair.substring(0, idx).trim();
        final value = firstPair.substring(idx + 1).trim();
        if (name.isEmpty || _cookieAttrNames.contains(name.toLowerCase())) {
          continue;
        }
        if (value.isEmpty || value.toLowerCase() == 'deleted') {
          _cookies.remove(name);
        } else {
          _cookies.putIfAbsent(name, () => value);
        }
      }
    }
  }

  void _applyRequestHeaders(
    HttpClientRequest request, {
    String? referer,
    String? contentType,
  }) {
    request.followRedirects = false;
    request.headers.set(HttpHeaders.userAgentHeader, _userAgent);
    request.headers.set(
      HttpHeaders.acceptHeader,
      'text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8',
    );
    request.headers.set(
      HttpHeaders.acceptLanguageHeader,
      'vi-VN,vi;q=0.9,en;q=0.8',
    );
    final cookieStr = _cookieHeader();
    if (cookieStr.isNotEmpty) {
      request.headers.set(HttpHeaders.cookieHeader, cookieStr);
    }
    if (referer != null && referer.isNotEmpty) {
      request.headers.set(HttpHeaders.refererHeader, referer);
    }
    if (contentType != null && contentType.isNotEmpty) {
      request.headers.set(HttpHeaders.contentTypeHeader, contentType);
    }
  }

  Uri _resolveUri(String location, Uri currentUri) {
    final trimmed = location.trim();
    if (trimmed.startsWith('http://') || trimmed.startsWith('https://')) {
      return Uri.parse(trimmed);
    }
    return currentUri.resolve(trimmed);
  }

  Future<String> _readResponseBody(HttpClientResponse response) async {
    final bytes = await response.fold<List<int>>(
      <int>[],
      (prev, chunk) => prev..addAll(chunk),
    );
    return utf8.decode(bytes, allowMalformed: true);
  }

  /// Performs HTTP GET following redirects manually while preserving cookies.
  Future<_PortalHttpResponse> _getWithCookies(
    String url, {
    String? referer,
    int maxRedirects = 8,
  }) async {
    var currentUri = Uri.parse(url);
    for (var i = 0; i <= maxRedirects; i++) {
      final request = await _httpClient
          .getUrl(currentUri)
          .timeout(const Duration(seconds: 20));
      _applyRequestHeaders(request, referer: referer);
      final response =
          await request.close().timeout(const Duration(seconds: 20));
      _captureResponseCookies(response);
      final body = await _readResponseBody(response);

      final location = response.headers.value(HttpHeaders.locationHeader);
      final isRedirect = response.statusCode >= 300 &&
          response.statusCode < 400 &&
          location != null &&
          location.trim().isNotEmpty;
      if (isRedirect) {
        final prevUri = currentUri;
        currentUri = _resolveUri(location, currentUri);
        referer = prevUri.toString();
        continue;
      }
      return (statusCode: response.statusCode, body: body, finalUri: currentUri);
    }
    throw Exception('Quá nhiều lần chuyển hướng khi kết nối cổng trường.');
  }

  /// Performs HTTP POST following redirects manually (converting 301/302/303 to GET).
  Future<_PortalHttpResponse> _postFormWithCookies(
    String url,
    Map<String, String> fields, {
    String? referer,
    int maxRedirects = 8,
  }) async {
    final currentUri = Uri.parse(url);
    final body = fields.entries
        .map(
          (e) =>
              '${Uri.encodeQueryComponent(e.key)}=${Uri.encodeQueryComponent(e.value)}',
        )
        .join('&');
    final encodedBytes = utf8.encode(body);

    final request = await _httpClient
        .postUrl(currentUri)
        .timeout(const Duration(seconds: 20));
    _applyRequestHeaders(
      request,
      referer: referer ?? loginUrl,
      contentType: 'application/x-www-form-urlencoded; charset=UTF-8',
    );
    request.contentLength = encodedBytes.length;
    request.add(encodedBytes);

    final response = await request.close().timeout(const Duration(seconds: 20));
    _captureResponseCookies(response);
    final responseBody = await _readResponseBody(response);

    final location = response.headers.value(HttpHeaders.locationHeader);
    if (response.statusCode >= 300 &&
        response.statusCode < 400 &&
        location != null &&
        location.trim().isNotEmpty) {
      final nextUri = _resolveUri(location, currentUri);
      return _getWithCookies(
        nextUri.toString(),
        referer: currentUri.toString(),
        maxRedirects: maxRedirects - 1,
      );
    }
    return (
      statusCode: response.statusCode,
      body: responseBody,
      finalUri: currentUri,
    );
  }

  /// Logs into https://qldaotao.utehy.edu.vn/ using http + html form parsing.
  Future<bool> login(String username, String password) async {
    _cookies.clear();
    final loginGet = await _getWithCookies(loginUrl);
    final doc = html_parser.parse(loginGet.body);

    final forms = _safeQueryAllDoc(doc, 'form');
    dom.Element? form;
    for (final f in forms) {
      final action = (f.attributes['action'] ?? '').toLowerCase();
      if (action.contains('login') || action.contains('dangnhap')) {
        form = f;
        break;
      }
    }
    if (form == null) {
      for (final f in forms) {
        final hasPassword = _safeQueryAllEl(f, 'input').any(
          (i) => (i.attributes['type'] ?? '').toLowerCase() == 'password',
        );
        if (hasPassword) {
          form = f;
          break;
        }
      }
    }
    form ??= forms.isNotEmpty ? forms.first : null;

    final actionAttr = form?.attributes['action']?.trim();
    final postUrl = (actionAttr != null && actionAttr.isNotEmpty)
        ? _resolveUri(actionAttr, loginGet.finalUri).toString()
        : loginUrl;

    final fields = <String, String>{};
    String? userFieldName;
    String? passFieldName;

    final inputs = form != null
        ? _safeQueryAllEl(form, 'input')
        : _safeQueryAllDoc(doc, 'input');
    for (final input in inputs) {
      final name = input.attributes['name']?.trim() ?? '';
      if (name.isEmpty) continue;
      final type = (input.attributes['type'] ?? 'text').trim().toLowerCase();
      final val = input.attributes['value'] ?? '';

      if (type == 'hidden') {
        fields[name] = val;
      } else if (type == 'checkbox') {
        if (input.attributes.containsKey('checked')) {
          fields[name] = val.isNotEmpty ? val : 'true';
        }
      } else if (type == 'password' && passFieldName == null) {
        passFieldName = name;
      } else if ((type == 'text' || type == 'email' || type.isEmpty) &&
          userFieldName == null) {
        userFieldName = name;
      }
    }

    fields[userFieldName ?? 'UserName'] = username;
    fields[passFieldName ?? 'Password'] = password;

    final loginPost = await _postFormWithCookies(
      postUrl,
      fields,
      referer: loginGet.finalUri.toString(),
    );

    final stillOnLogin = _isLoginResponse(loginPost.finalUri, loginPost.body);

    if (stillOnLogin) {
      // Double-check by requesting profile page
      final check = await _getWithCookies(profileUrl, referer: baseUrl);
      if (_isLoginResponse(check.finalUri, check.body)) {
        return false;
      }
    }

    await storage.saveCookies(_cookies);
    await syncCookiesToWebView();
    return true;
  }

  /// Syncs profile, class schedule, exam schedule, and grades using http + html.
  Future<PortalSyncResult> syncAll({
    required String username,
    required String password,
    bool forceRelogin = false,
  }) async {
    try {
      loadPersistedCookies();

      var needsLogin = forceRelogin || _cookies.isEmpty;
      if (!needsLogin) {
        final test = await _getWithCookies(profileUrl, referer: baseUrl);
        if (_isLoginResponse(test.finalUri, test.body)) {
          needsLogin = true;
        } else {
          // Already authenticated — parse profile directly!
          return await _syncFromAuthenticatedSession(
            initialProfileHtml: test.body,
          );
        }
      }

      if (needsLogin) {
        if (username.trim().isEmpty || password.isEmpty) {
          return const PortalSyncResult(
            success: false,
            authFailed: true,
            message: 'Phiên đăng nhập hết hạn, vui lòng đăng nhập lại',
          );
        }
        final ok = await login(username.trim(), password);
        if (!ok) {
          return const PortalSyncResult(
            success: false,
            authFailed: true,
            message:
                'Đăng nhập thất bại. Vui lòng kiểm tra mã SV/mật khẩu hoặc đăng nhập qua Web.',
          );
        }
      }

      return await _syncFromAuthenticatedSession();
    } catch (e) {
      return PortalSyncResult(
        success: false,
        message: 'Lỗi kết nối cổng trường UTEHY: $e',
      );
    }
  }

  Future<PortalSyncResult> syncGradesOnly({
    required String username,
    required String password,
  }) async {
    try {
      loadPersistedCookies();
      var res = await _getWithCookies(gradesUrl, referer: baseUrl);
      var html = res.body;

      if (_isLoginResponse(res.finalUri, res.body)) {
        if (username.isEmpty || password.isEmpty) {
          return const PortalSyncResult(
            success: false,
            authFailed: true,
            message: 'Phiên đăng nhập hết hạn, vui lòng đăng nhập lại',
          );
        }
        final ok = await login(username, password);
        if (!ok) {
          return const PortalSyncResult(
            success: false,
            authFailed: true,
            message: 'Phiên đăng nhập hết hạn, vui lòng đăng nhập lại',
          );
        }
        res = await _getWithCookies(gradesUrl, referer: baseUrl);
        if (_isLoginResponse(res.finalUri, res.body)) {
          return const PortalSyncResult(
            success: false,
            authFailed: true,
            message: 'Phiên đăng nhập hết hạn, vui lòng đăng nhập lại',
          );
        }
        html = res.body;
      }

      await storage.saveCookies(_cookies);
      await syncCookiesToWebView();

      final gradeData = parseGrades(html);
      final timeStr = DateFormat('HH:mm dd/MM').format(DateTime.now());
      if (!gradeData.isEmpty) {
        await storage.saveGradeData(gradeData, timeStr);
      }

      final locked = gradeData.items.where((e) => e.requiresEvaluation).length;
      return PortalSyncResult(
        success: true,
        gradeData: gradeData,
        message: locked > 0
            ? 'Đã đồng bộ điểm ($locked môn cần đánh giá học phần).'
            : 'Đã đồng bộ lại bảng điểm!',
      );
    } catch (e) {
      return PortalSyncResult(
        success: false,
        message: 'Lỗi đồng bộ điểm: $e',
      );
    }
  }

  Future<PortalSyncResult> _syncFromAuthenticatedSession({
    String? initialProfileHtml,
  }) async {
    final now = DateTime.now();
    final timeStr = DateFormat('HH:mm dd/MM').format(now);
    var sessionExpired = false;

    // 1. Profile from /SinhVien/ThongTinSinhVien
    StudentProfile? profile;
    try {
      String? html = initialProfileHtml;
      if (html == null) {
        final profileRes = await _getWithCookies(profileUrl, referer: baseUrl);
        if (_isLoginResponse(profileRes.finalUri, profileRes.body)) {
          sessionExpired = true;
        } else {
          html = profileRes.body;
        }
      } else if (_looksLikeLoginPage(html)) {
        sessionExpired = true;
      }
      if (!sessionExpired && html != null) {
        profile = parseProfile(html);
        await storage.saveProfile(profile, timeStr: timeStr);
      }
    } catch (_) {}

    if (sessionExpired) {
      return const PortalSyncResult(
        success: false,
        authFailed: true,
        message: 'Phiên đăng nhập hết hạn, vui lòng đăng nhập lại',
      );
    }

    // 2. Class schedule from /TraCuuLichHoc/Index (fetch current + nearby weeks)
    var scheduleWeeks = <ScheduleWeek>[];
    String? detectedSemester;
    try {
      final schedRes = await _getWithCookies(scheduleUrl, referer: baseUrl);
      if (_isLoginResponse(schedRes.finalUri, schedRes.body)) {
        sessionExpired = true;
      } else {
        detectedSemester ??= parseSelectedSemester(schedRes.body);
        scheduleWeeks = await _fetchAllNearbyScheduleWeeks(
          schedRes.body,
          schedRes.finalUri,
        );
        if (scheduleWeeks.isNotEmpty) {
          await storage.saveScheduleWeeks(scheduleWeeks, timeStr);
        }
      }
    } catch (_) {}

    // 3. Exams from /TraCuuLichThi/Index
    var portalExams = <ExamItem>[];
    if (!sessionExpired) {
      try {
        final examRes = await _getWithCookies(examUrl, referer: baseUrl);
        if (_isLoginResponse(examRes.finalUri, examRes.body)) {
          sessionExpired = true;
        } else {
          detectedSemester ??= parseSelectedSemester(examRes.body);
          portalExams = parseExams(examRes.body);
          if (portalExams.isNotEmpty) {
            await storage.savePortalExams(portalExams, timeStr);
          }
        }
      } catch (_) {}
    }

    // 4. Grades from /TraCuuDiem/Index
    GradeData? gradeData;
    if (!sessionExpired) {
      try {
        final gradeRes = await _getWithCookies(gradesUrl, referer: baseUrl);
        if (_isLoginResponse(gradeRes.finalUri, gradeRes.body)) {
          sessionExpired = true;
        } else {
          detectedSemester ??= parseSelectedSemester(gradeRes.body);
          gradeData = parseGrades(gradeRes.body);
          if (!gradeData.isEmpty) {
            await storage.saveGradeData(gradeData, timeStr);
          }
        }
      } catch (_) {}
    }

    if (detectedSemester != null && detectedSemester.isNotEmpty) {
      await storage.setSelectedSemester(detectedSemester);
    }

    if (sessionExpired) {
      return const PortalSyncResult(
        success: false,
        authFailed: true,
        message: 'Phiên đăng nhập hết hạn, vui lòng đăng nhập lại',
      );
    }

    await storage.setLastSyncTs(now.millisecondsSinceEpoch);
    await storage.saveCookies(_cookies);
    await syncCookiesToWebView();

    final lockedCount =
        gradeData?.items.where((e) => e.requiresEvaluation).length ?? 0;
    final msg = lockedCount > 0
        ? 'Đã đồng bộ xong! Có $lockedCount môn cần đánh giá để xem điểm.'
        : 'Đã đồng bộ Thông tin, Lịch học, Lịch thi & Điểm!';

    return PortalSyncResult(
      success: true,
      message: msg,
      profile: profile,
      scheduleWeeks: scheduleWeeks,
      portalExams: portalExams,
      gradeData: gradeData,
    );
  }

  /// Fetches live school notifications/news from /ThongTin/ThongBao?CatID=X
  Future<List<NewsItem>> fetchNews(int catId) async {
    final url = '$baseUrl/ThongTin/ThongBao?CatID=$catId';
    final res = await _getWithCookies(url, referer: baseUrl);
    return parseNews(res.body);
  }

  // ===================== HTML PARSERS (package:html) =====================

  bool _looksLikeLoginPage(String html) {
    final doc = html_parser.parse(html);
    for (final form in _safeQueryAllDoc(doc, 'form')) {
      final action = (form.attributes['action'] ?? '').toLowerCase();
      final inputs = _safeQueryAllEl(form, 'input');
      final hasPassword = inputs.any(
        (i) => (i.attributes['type'] ?? '').trim().toLowerCase() == 'password',
      );
      if (!hasPassword) continue;

      if (action.contains('login') || action.contains('dangnhap')) {
        return true;
      }

      // Check for an actual username+password login form (avoid change-password modals)
      final hasUserField = inputs.any((i) {
        final type = (i.attributes['type'] ?? 'text').trim().toLowerCase();
        final name = (i.attributes['name'] ?? '').toLowerCase();
        final id = (i.attributes['id'] ?? '').toLowerCase();
        return (type == 'text' || type == 'email' || type.isEmpty) &&
            (name.contains('user') ||
                name.contains('masv') ||
                name.contains('taikhoan') ||
                id.contains('user') ||
                id.contains('masv'));
      });
      if (hasUserField) return true;
    }
    return false;
  }

  bool _isLoginResponse(Uri finalUri, String body) {
    final path = finalUri.path.toLowerCase();
    if (path.contains('/dangnhap') || path.contains('/login')) return true;
    return _looksLikeLoginPage(body);
  }

  List<dom.Element> _safeQueryAllDoc(dom.Document doc, String selector) {
    try {
      return doc.querySelectorAll(selector);
    } catch (_) {
      return const [];
    }
  }

  List<dom.Element> _safeQueryAllEl(dom.Element el, String selector) {
    try {
      return el.querySelectorAll(selector);
    } catch (_) {
      return const [];
    }
  }

  List<dom.Element> _safeRowCells(dom.Element row, {bool includeTh = true}) {
    return row.children.where((c) {
      final tag = c.localName?.toLowerCase();
      return tag == 'td' || (includeTh && tag == 'th');
    }).toList();
  }

  String _clean(String? s) =>
      (s ?? '').replaceAll(RegExp(r'\s+'), ' ').trim();

  /// Parses https://qldaotao.utehy.edu.vn/SinhVien/ThongTinSinhVien
  /// extracting exact Họ tên, Mã SV, Mã lớp, Chức vụ.
  StudentProfile parseProfile(String html) {
    final doc = html_parser.parse(html);
    final bodyText = _clean(doc.body?.text);
    final bodyTextRaw = doc.body?.text ?? '';

    String findByLabel(List<String> patterns) {
      // Check table rows: <th>Label</th><td>Value</td> or <td>Label</td><td>Value</td>
      for (final row in _safeQueryAllDoc(doc, 'tr')) {
        final cells = _safeRowCells(row);
        for (var i = 0; i < cells.length - 1; i++) {
          final label = _clean(cells[i].text).toLowerCase();
          if (label.length > 80) continue;
          for (final p in patterns) {
            if (label.contains(p)) {
              final val = _clean(cells[i + 1].text);
              if (val.isNotEmpty &&
                  val.length < 120 &&
                  !patterns.any((pp) => val.toLowerCase() == pp)) {
                return val;
              }
            }
          }
        }
      }

      // Check inline labels / spans / divs / p / strong / b / dt
      const inlineTags = {'label', 'span', 'div', 'p', 'strong', 'b', 'dt'};
      for (final el in _safeQueryAllDoc(doc, '*')) {
        final tag = el.localName?.toLowerCase();
        if (tag == null || !inlineTags.contains(tag)) continue;
        if (el.children.length > 3) continue;
        final text = _clean(el.text);
        if (text.isEmpty || text.length > 90) continue;
        final lower = text.toLowerCase();
        for (final p in patterns) {
          if (lower.contains(p)) {
            final colonMatch = RegExp(r':\s*(.+)$').firstMatch(text);
            if (colonMatch != null) {
              final v = _clean(colonMatch.group(1));
              if (v.isNotEmpty && v.length < 100) return v;
            }
            final next = el.nextElementSibling;
            if (next != null) {
              final nv = _clean(next.text);
              if (nv.isNotEmpty && nv.length < 100) return nv;
            }
          }
        }
      }

      // Also check <input> values associated with matching labels/names
      for (final input in _safeQueryAllDoc(doc, 'input')) {
        final type = (input.attributes['type'] ?? 'text').trim().toLowerCase();
        if (type.isNotEmpty && type != 'text') continue;
        final key =
            '${input.attributes['name'] ?? ''} ${input.attributes['id'] ?? ''}'
                .toLowerCase();
        for (final p in patterns) {
          if ((p.contains('tên') && key.contains('hoten')) ||
              (p.contains('mã sinh viên') && key.contains('masv')) ||
              (p.contains('lớp') && key.contains('lop')) ||
              (p.contains('chức vụ') && key.contains('chucvu'))) {
            final v = _clean(input.attributes['value']);
            if (v.isNotEmpty && v.length < 100) return v;
          }
        }
      }

      return '';
    }

    var hoTen = findByLabel(['họ và tên', 'họ tên', 'tên sinh viên']);
    if (hoTen.isEmpty) {
      dom.Element? navUser;
      for (final el in _safeQueryAllDoc(doc, 'a')) {
        final cls = (el.attributes['class'] ?? '').toLowerCase();
        final href = (el.attributes['href'] ?? '').toLowerCase();
        if (cls.contains('user-name') ||
            cls.contains('dropdown-toggle') ||
            href.contains('thongtinsinhvien')) {
          navUser = el;
          break;
        }
      }
      if (navUser == null) {
        for (final el in _safeQueryAllDoc(doc, 'span')) {
          final cls = (el.attributes['class'] ?? '').toLowerCase();
          if (cls.contains('user-name')) {
            navUser = el;
            break;
          }
        }
      }
      if (navUser != null) {
        final nt = _clean(navUser.text)
            .replaceAll(RegExp(r'xin chào', caseSensitive: false), '')
            .trim();
        if (nt.isNotEmpty &&
            !RegExp(r'^\d+$').hasMatch(nt) &&
            nt.length > 2 &&
            nt.length < 60) {
          hoTen = nt;
        }
      }
    }

    var maSv = findByLabel(['mã sinh viên', 'mã sv', 'msv']);
    if (maSv.isEmpty) {
      final m = RegExp(
        r'Mã\s*(?:sinh viên|SV)\s*:\s*([A-Za-z0-9]+)',
        caseSensitive: false,
      ).firstMatch(bodyText);
      if (m != null) maSv = _clean(m.group(1));
    }

    var maLop = '';
    final mLop = RegExp(
      r'(?:Học\s*lớp|Lớp\s*hành\s*chính|Mã\s*lớp|Lớp)\s*:\s*([^\n\r,|;]+)',
      caseSensitive: false,
    ).firstMatch(bodyTextRaw);
    if (mLop != null) maLop = _clean(mLop.group(1));
    if (maLop.isEmpty) {
      maLop = findByLabel(['mã lớp', 'lớp hành chính', 'tên lớp', 'lớp']);
    }

    var chucVu = findByLabel(['chức vụ']);
    if (chucVu.isEmpty) {
      final mRole = RegExp(
        r'Chức\s*vụ\s*:\s*([^\n\r,|;]+)',
        caseSensitive: false,
      ).firstMatch(bodyTextRaw);
      if (mRole != null) chucVu = _clean(mRole.group(1));
    }

    var gpa = '';
    final mGpa = RegExp(
      r'(?:TBC\s*tích\s*lũy\s*\(Hệ\s*4\)|GPA\s*tích\s*lũy|Điểm\s*TB\s*tích\s*lũy|GPA)\s*:\s*([0-9]+[.,][0-9]+|[0-9]+)',
      caseSensitive: false,
    ).firstMatch(bodyTextRaw);
    if (mGpa != null) gpa = _clean(mGpa.group(1));
    if (gpa.isEmpty) {
      gpa = findByLabel([
        'gpa tích lũy',
        'tbc tích lũy (hệ 4)',
        'điểm tb tích lũy',
        'gpa',
      ]);
    }

    var tcTl = '';
    final mTc = RegExp(
      r'(?:Số\s*tín\s*chỉ\s*tích\s*lũy|Tín\s*chỉ\s*tích\s*lũy|Số\s*TC\s*tích\s*lũy)\s*:\s*([0-9]+(?:\s*\/\s*[0-9]+)?)',
      caseSensitive: false,
    ).firstMatch(bodyTextRaw);
    if (mTc != null) tcTl = _clean(mTc.group(1));
    if (tcTl.isEmpty) {
      tcTl = findByLabel([
        'số tín chỉ tích lũy',
        'tín chỉ tích lũy',
        'số tc tích lũy',
      ]);
    }

    return StudentProfile(
      fullName: hoTen,
      studentId: maSv,
      classCode: maLop,
      role: chucVu,
      gpa: gpa,
      accumulatedCredits: tcTl,
    );
  }

  /// Parses /TraCuuLichHoc/Index into weeks + rows.
  /// Handles portals that render multiple consecutive week tables on the same
  /// page (e.g. Table 1 for selected Week 19 + Table 2 headed "Lịch tuần thứ 20").
  List<ScheduleWeek> parseSchedule(String html) {
    final doc = html_parser.parse(html);
    var selectedWeekTitle = '';
    var selectedWeekNumber = 0;
    final dropdownWeeksByNum = <int, String>{};
    final weekNumRe = RegExp(r'(?:tuần|thứ)\s*(\d+)', caseSensitive: false);

    for (final select in _safeQueryAllDoc(doc, 'select')) {
      final options = _safeQueryAllEl(select, 'option');
      if (options.isEmpty) continue;

      final isWeekDropdown = options.any((o) {
        final t = _clean(o.text);
        return RegExp(r'Tuần\s*(?:thứ\s*)?\d+', caseSensitive: false)
            .hasMatch(t);
      });
      if (!isWeekDropdown) continue;

      dom.Element? selected;
      for (final opt in options) {
        final text = _clean(opt.text);
        final m = weekNumRe.firstMatch(text);
        if (m != null) {
          final wNum = int.tryParse(m.group(1)!);
          if (wNum != null && !dropdownWeeksByNum.containsKey(wNum)) {
            dropdownWeeksByNum[wNum] = text;
          }
        }
        if (selected == null && opt.attributes.containsKey('selected')) {
          selected = opt;
        }
      }

      if (selectedWeekTitle.isEmpty) {
        selected ??= options.first;
        final text = _clean(selected.text);
        if (RegExp(r'Tuần\s*(?:thứ\s*)?\d+', caseSensitive: false)
            .hasMatch(text)) {
          selectedWeekTitle = text;
          final m = weekNumRe.firstMatch(text);
          if (m != null) {
            selectedWeekNumber = int.tryParse(m.group(1)!) ?? 0;
          }
        }
      }
    }

    int findCol(List<String> header, List<String> keywords,
        {List<String> exclude = const []}) {
      for (var i = 0; i < header.length; i++) {
        final h = header[i].toLowerCase();
        if (exclude.any((ex) => h.contains(ex))) continue;
        if (keywords.any((kw) => h.contains(kw))) return i;
      }
      return -1;
    }

    String? findHeading(dom.Element table) {
      final headingRe = RegExp(
        r'(?:Lịch\s*)?Tuần\s*(?:thứ\s*)?\d+[^\n]*',
        caseSensitive: false,
      );
      for (final cap in _safeQueryAllEl(table, 'caption')) {
        final m = headingRe.firstMatch(_clean(cap.text));
        if (m != null) return _clean(m.group(0));
      }
      dom.Element? el = table;
      for (var d = 0; d < 4 && el != null; d++) {
        dom.Element? prev = el.previousElementSibling;
        var hops = 0;
        while (prev != null && hops < 6) {
          if (prev.localName?.toLowerCase() != 'table' &&
              _safeQueryAllEl(prev, 'table').isEmpty) {
            final m = headingRe.firstMatch(_clean(prev.text));
            if (m != null) return _clean(m.group(0));
          }
          prev = prev.previousElementSibling;
          hops++;
        }
        el = el.parent;
      }
      return null;
    }

    final dateRe = RegExp(r'\d{1,2}/\d{1,2}/\d{4}');
    final parsedTables = <({String heading, List<ScheduleRow> rows})>[];

    for (final table in _safeQueryAllDoc(doc, 'table')) {
      if (_safeQueryAllEl(table, 'table').isNotEmpty) continue;
      final trs = _safeQueryAllEl(table, 'tr');
      if (trs.length < 2) continue;

      final header = _safeRowCells(trs.first)
          .map((c) => _clean(c.text))
          .toList();

      final iThu = findCol(header, ['thứ']);
      final iTiet = findCol(header, ['tiết']);
      final iMaHp = findCol(
        header,
        ['ký hiệu', 'mã hp', 'mã học phần', 'mã môn', 'mã lớp hp'],
      );
      var iMon = findCol(
        header,
        ['tên môn', 'tên học phần', 'tên hp'],
        exclude: ['mã'],
      );
      if (iMon < 0) {
        iMon = findCol(header, ['học phần', 'môn học'], exclude: ['mã']);
      }
      if (iMon < 0) {
        iMon = findCol(header, ['học phần', 'môn']);
      }
      final iPhong = findCol(header, ['phòng']);
      final iGv = findCol(header, ['giảng viên', 'gv']);
      final iTuNgay =
          findCol(header, ['từ ngày', 'ngày bắt đầu', 'bắt đầu']);
      final iDenNgay =
          findCol(header, ['đến ngày', 'ngày kết thúc', 'kết thúc']);
      final iThoiGian =
          findCol(header, ['thời gian học', 'khoảng thời gian', 'thời gian']);
      final iNgayHoc = findCol(
        header,
        ['ngày học', 'ngày'],
        exclude: ['bắt đầu', 'kết thúc', 'từ ngày', 'đến ngày'],
      );
      final iTuanHoc = findCol(header, ['tuần học', 'các tuần', 'tuần']);

      if (iThu < 0 || (iMon < 0 && iMaHp < 0)) continue;

      final rows = <ScheduleRow>[];
      for (var r = 1; r < trs.length; r++) {
        final tds = _safeRowCells(trs[r], includeTh: false);
        if (tds.isEmpty) continue;
        String g(int i) => (i >= 0 && i < tds.length) ? _clean(tds[i].text) : '';

        var maHp = g(iMaHp);
        var mon = g(iMon);
        if (mon.isEmpty && maHp.isEmpty) continue;

        if (maHp.isEmpty && RegExp(r'^\d{4,10}$').hasMatch(mon)) {
          maHp = mon;
        }
        if (RegExp(r'^\d{4,10}$').hasMatch(mon) &&
            iMon >= 0 &&
            iMon + 1 < tds.length) {
          final nextCell = _clean(tds[iMon + 1].text);
          if (nextCell.isNotEmpty &&
              !RegExp(r'^\d+$').hasMatch(nextCell) &&
              iMon + 1 != iPhong &&
              iMon + 1 != iGv) {
            mon = nextCell;
          }
        }

        var startDate = dateRe.firstMatch(g(iTuNgay))?.group(0) ?? '';
        var endDate = dateRe.firstMatch(g(iDenNgay))?.group(0) ?? '';
        var specificDate = dateRe.firstMatch(g(iNgayHoc))?.group(0) ?? '';
        final weekList = g(iTuanHoc);

        if (startDate.isEmpty || endDate.isEmpty) {
          final tgText = g(iThoiGian);
          final matches = dateRe.allMatches(tgText).toList();
          if (matches.length >= 2) {
            startDate = startDate.isEmpty ? matches[0].group(0)! : startDate;
            endDate = endDate.isEmpty ? matches[1].group(0)! : endDate;
          } else if (matches.length == 1 && specificDate.isEmpty) {
            specificDate = matches[0].group(0)!;
          }
        }

        if (startDate.isEmpty && endDate.isEmpty && specificDate.isEmpty) {
          for (var ci = 0; ci < tds.length; ci++) {
            if (ci == iMon || ci == iMaHp || ci == iGv || ci == iPhong) continue;
            final cellTxt = _clean(tds[ci].text);
            final ms = dateRe.allMatches(cellTxt).toList();
            if (ms.length >= 2) {
              startDate = ms[0].group(0)!;
              endDate = ms[1].group(0)!;
              break;
            }
          }
        }

        rows.add(
          ScheduleRow(
            dayOfWeek: g(iThu),
            periods: g(iTiet),
            subjectName: mon.isNotEmpty ? mon : maHp,
            room: g(iPhong),
            lecturer: g(iGv),
            subjectCode: maHp,
            startDate: startDate,
            endDate: endDate,
            specificDate: specificDate,
            weekList: weekList,
          ),
        );
      }

      if (rows.isNotEmpty) {
        final heading = findHeading(table) ?? '';
        parsedTables.add((heading: heading, rows: rows));
      }
    }

    // Resolve each table's week number and date range (from heading, dropdown,
    // or relative offset from the selected week).
    final fmt = DateFormat('dd/MM/yyyy');
    final selectedRange = selectedWeekTitle.isNotEmpty
        ? ScheduleWeek(title: selectedWeekTitle, rows: const []).dateRange
        : null;

    int? extractWeekNum(String text) {
      final m = weekNumRe.firstMatch(text);
      return m != null ? int.tryParse(m.group(1)!) : null;
    }

    final resolvedWeeks = <ScheduleWeek>[];
    for (var i = 0; i < parsedTables.length; i++) {
      final rawHeading = parsedTables[i].heading;
      var title = rawHeading;

      if (i == 0 && title.isEmpty && selectedWeekTitle.isNotEmpty) {
        title = selectedWeekTitle;
      }

      var wNum = extractWeekNum(title);
      var wRange = title.isNotEmpty
          ? ScheduleWeek(title: title, rows: const []).dateRange
          : null;

      // If heading has week number (e.g. "Lịch tuần thứ 20") without dates,
      // look it up in the dropdown options first.
      if (wRange == null && wNum != null && dropdownWeeksByNum.containsKey(wNum)) {
        title = dropdownWeeksByNum[wNum]!;
        wRange = ScheduleWeek(title: title, rows: const []).dateRange;
      }

      // If still no date range, compute from selected week / previous table.
      if (wRange == null) {
        DateTime? baseMonday;
        int? baseWeekNum;

        if (selectedRange != null) {
          baseMonday = ScheduleWeek.mondayOf(selectedRange.$1);
          baseWeekNum = selectedWeekNumber > 0 ? selectedWeekNumber : null;
        } else if (i > 0 && resolvedWeeks[i - 1].dateRange != null) {
          baseMonday = ScheduleWeek.mondayOf(resolvedWeeks[i - 1].dateRange!.$1);
          baseWeekNum = resolvedWeeks[i - 1].weekNumber;
        }

        if (baseMonday != null) {
          final deltaWeeks = (wNum != null && baseWeekNum != null)
              ? (wNum - baseWeekNum)
              : i;
          final mon = baseMonday.add(Duration(days: deltaWeeks * 7));
          final sun = mon.add(const Duration(days: 6));
          wRange = (mon, sun);
          final labelNum = wNum ??
              (baseWeekNum != null ? baseWeekNum + deltaWeeks : null);
          title = labelNum != null
              ? 'Tuần $labelNum [Từ ${fmt.format(mon)} -- Đến ${fmt.format(sun)}]'
              : 'Lịch tuần (${fmt.format(mon)} – ${fmt.format(sun)})';
        }
      }

      if (title.isEmpty) {
        title = parsedTables.length == 1 ? 'Tuần hiện tại' : 'Tuần ${i + 1}';
      }

      // Assign exact calendar date (specificDate + startDate/endDate) to each
      // ScheduleRow based on the table's Monday + dayOfWeek column.
      final rowsWithDates = <ScheduleRow>[];
      if (wRange != null) {
        final mon = ScheduleWeek.mondayOf(wRange.$1);
        final sun = mon.add(const Duration(days: 6));
        final startStr = fmt.format(mon);
        final endStr = fmt.format(sun);

        for (final row in parsedTables[i].rows) {
          var rowSpecific = row.specificDate;
          if (rowSpecific.isEmpty) {
            final dayOffset = switch (row.normalizedDayKey) {
              '2' => 0,
              '3' => 1,
              '4' => 2,
              '5' => 3,
              '6' => 4,
              '7' => 5,
              'CN' => 6,
              _ => null,
            };
            if (dayOffset != null) {
              rowSpecific = fmt.format(mon.add(Duration(days: dayOffset)));
            }
          }
          rowsWithDates.add(
            ScheduleRow(
              dayOfWeek: row.dayOfWeek,
              periods: row.periods,
              subjectName: row.subjectName,
              room: row.room,
              lecturer: row.lecturer,
              subjectCode: row.subjectCode,
              startDate: row.startDate.isNotEmpty ? row.startDate : startStr,
              endDate: row.endDate.isNotEmpty ? row.endDate : endStr,
              specificDate: rowSpecific,
              weekList: row.weekList,
            ),
          );
        }
      } else {
        rowsWithDates.addAll(parsedTables[i].rows);
      }

      resolvedWeeks.add(ScheduleWeek(title: title, rows: rowsWithDates));
    }

    return resolvedWeeks;
  }

  /// Fetches the currently loaded schedule plus nearby weeks (previous,
  /// current, next, +2) if the portal exposes a week `<select>` dropdown.
  Future<List<ScheduleWeek>> _fetchAllNearbyScheduleWeeks(
    String initialHtml,
    Uri pageUri,
  ) async {
    final collected = <ScheduleWeek>[...parseSchedule(initialHtml)];
    final doc = html_parser.parse(initialHtml);

    // Look for a <select> listing weeks (e.g. "Tuần 18 (từ ... đến ...)")
    dom.Element? weekSelect;
    List<dom.Element> weekOptions = const [];
    for (final select in _safeQueryAllDoc(doc, 'select')) {
      final opts = _safeQueryAllEl(select, 'option');
      if (opts.length < 2) continue;
      final weekMatchCount = opts.where((o) {
        final t = _clean(o.text);
        return RegExp(r'Tuần\s*(?:thứ\s*)?\d+', caseSensitive: false)
                .hasMatch(t) ||
            RegExp(r'\d{1,2}/\d{1,2}/\d{4}').hasMatch(t);
      }).length;
      if (weekMatchCount >= 2) {
        weekSelect = select;
        weekOptions = opts;
        break;
      }
    }

    if (weekSelect == null || weekOptions.isEmpty) {
      return collected;
    }

    final selectName = weekSelect.attributes['name']?.trim() ?? '';
    if (selectName.isEmpty) return collected;

    // Locate enclosing <form> if any
    dom.Element? form;
    dom.Element? p = weekSelect.parent;
    while (p != null) {
      if (p.localName?.toLowerCase() == 'form') {
        form = p;
        break;
      }
      p = p.parent;
    }

    final today = DateTime.now();
    final todayDate = DateTime(today.year, today.month, today.day);
    var currentOptIdx = -1;

    for (var i = 0; i < weekOptions.length; i++) {
      final dummy =
          ScheduleWeek(title: _clean(weekOptions[i].text), rows: const []);
      final r = dummy.dateRange;
      if (r != null && !todayDate.isBefore(r.$1) && !todayDate.isAfter(r.$2)) {
        currentOptIdx = i;
        break;
      }
    }
    if (currentOptIdx < 0) {
      currentOptIdx = weekOptions.indexWhere(
        (o) => o.attributes.containsKey('selected'),
      );
    }
    if (currentOptIdx < 0) currentOptIdx = 0;

    final targetIndices = <int>{
      for (final offset in [-1, 0, 1, 2])
        if (currentOptIdx + offset >= 0 &&
            currentOptIdx + offset < weekOptions.length)
          currentOptIdx + offset,
    };

    // Build base form fields
    final baseFields = <String, String>{};
    final formRoot = form ?? doc.documentElement;
    if (formRoot != null) {
      for (final input in _safeQueryAllEl(formRoot, 'input')) {
        final name = input.attributes['name']?.trim() ?? '';
        if (name.isEmpty) continue;
        final type = (input.attributes['type'] ?? 'text').toLowerCase();
        if (type == 'submit' || type == 'button' || type == 'image') continue;
        if ((type == 'checkbox' || type == 'radio') &&
            !input.attributes.containsKey('checked')) {
          continue;
        }
        baseFields[name] = input.attributes['value'] ?? '';
      }
      for (final sel in _safeQueryAllEl(formRoot, 'select')) {
        final name = sel.attributes['name']?.trim() ?? '';
        if (name.isEmpty || name == selectName) continue;
        final opts = _safeQueryAllEl(sel, 'option');
        if (opts.isEmpty) continue;
        final chosen = opts.firstWhere(
          (o) => o.attributes.containsKey('selected'),
          orElse: () => opts.first,
        );
        baseFields[name] = chosen.attributes['value'] ?? _clean(chosen.text);
      }
    }

    final actionAttr = form?.attributes['action']?.trim() ?? '';
    final method = (form?.attributes['method'] ?? 'post').trim().toLowerCase();
    final targetUri = actionAttr.isNotEmpty && !actionAttr.startsWith('#')
        ? _resolveUri(actionAttr, pageUri)
        : pageUri;

    for (final idx in targetIndices) {
      final opt = weekOptions[idx];
      final optTitle = _clean(opt.text);
      final optVal = opt.attributes['value'] ?? optTitle;
      if (optVal.isEmpty) continue;

      final optRange = ScheduleWeek(title: optTitle, rows: const []).dateRange;
      final alreadyHave = collected.any((w) {
        if (optRange != null && w.dateRange != null) {
          return w.dateRange!.$1 == optRange.$1 &&
              w.dateRange!.$2 == optRange.$2;
        }
        return _clean(w.title).toLowerCase() == optTitle.toLowerCase();
      });
      if (alreadyHave) continue;

      try {
        final fields = Map<String, String>.from(baseFields)
          ..[selectName] = optVal;
        final res = method == 'get'
            ? await _getWithCookies(
                targetUri.replace(
                  queryParameters: {
                    ...targetUri.queryParameters,
                    ...fields,
                  },
                ).toString(),
                referer: pageUri.toString(),
              )
            : await _postFormWithCookies(
                targetUri.toString(),
                fields,
                referer: pageUri.toString(),
              );
        if (_isLoginResponse(res.finalUri, res.body)) continue;
        final parsed = parseSchedule(res.body);
        if (parsed.isNotEmpty) {
          for (var wi = 0; wi < parsed.length; wi++) {
            final w = parsed[wi];
            final fixedTitle =
                (wi == 0 && w.dateRange == null && optTitle.isNotEmpty)
                    ? optTitle
                    : w.title;
            collected.add(ScheduleWeek(title: fixedTitle, rows: w.rows));
          }
        } else if (optRange != null) {
          collected.add(ScheduleWeek(title: optTitle, rows: const []));
        }
      } catch (_) {}
    }

    // Deduplicate & sort chronologically
    final byKey = <String, ScheduleWeek>{};
    for (final w in collected) {
      final r = w.dateRange;
      final key = r != null
          ? '${r.$1.year}-${r.$1.month}-${r.$1.day}'
          : _clean(w.title).toLowerCase();
      final existing = byKey[key];
      if (existing == null || w.rows.length > existing.rows.length) {
        byKey[key] = w;
      }
    }

    final result = byKey.values.toList()
      ..sort((a, b) {
        final da = a.dateRange?.$1;
        final db = b.dateRange?.$1;
        if (da != null && db != null) return da.compareTo(db);
        if (da != null) return -1;
        if (db != null) return 1;
        final wa = a.weekNumber ?? 0;
        final wb = b.weekNumber ?? 0;
        return wa.compareTo(wb);
      });
    return result;
  }

  /// Extracts the currently selected semester name from the portal's <select> dropdown.
  String? parseSelectedSemester(String html) {
    final doc = html_parser.parse(html);
    for (final select in _safeQueryAllDoc(doc, 'select')) {
      final selKey =
          '${select.attributes['name'] ?? ''} ${select.attributes['id'] ?? ''}'
              .toLowerCase();
      final options = _safeQueryAllEl(select, 'option');
      if (options.isEmpty) continue;

      final looksLikeSemesterSelect = selKey.contains('hocky') ||
          selKey.contains('ky') ||
          selKey.contains('semester') ||
          selKey.contains('namhoc') ||
          options.any((o) {
            final t = _clean(o.text).toLowerCase();
            return t.contains('học kỳ') ||
                RegExp(r'\bhk\s*\d').hasMatch(t) ||
                RegExp(r'20\d{2}\s*-\s*20\d{2}').hasMatch(t);
          });
      if (!looksLikeSemesterSelect) continue;

      dom.Element? selected;
      for (final opt in options) {
        if (opt.attributes.containsKey('selected')) {
          selected = opt;
          break;
        }
      }
      selected ??= options.first;
      final text = _clean(selected.text);
      if (text.isNotEmpty &&
          !text.toLowerCase().contains('chọn') &&
          !text.toLowerCase().contains('tất cả')) {
        return text;
      }
    }
    return null;
  }

  /// Parses /TraCuuLichThi/Index into ExamItem list.
  List<ExamItem> parseExams(String html) {
    final doc = html_parser.parse(html);

    int findAny(
      List<String> header,
      List<String> keywords, {
      List<String> exclude = const [],
    }) {
      for (var i = 0; i < header.length; i++) {
        final h = header[i].toLowerCase();
        if (exclude.any((ex) => h.contains(ex))) continue;
        if (keywords.any((kw) => h.contains(kw))) return i;
      }
      return -1;
    }

    final exams = <ExamItem>[];
    final seen = <String>{};

    for (final table in _safeQueryAllDoc(doc, 'table')) {
      if (_safeQueryAllEl(table, 'table').isNotEmpty) continue;
      final trs = _safeQueryAllEl(table, 'tr');
      if (trs.length < 2) continue;

      final header = _safeRowCells(trs.first)
          .map((c) => _clean(c.text))
          .toList();

      var iMon = findAny(
        header,
        ['tên học phần', 'tên môn', 'tên hp', 'tên lớp'],
        exclude: ['mã'],
      );
      if (iMon < 0) {
        iMon = findAny(
          header,
          ['học phần', 'môn thi', 'môn học'],
          exclude: ['mã'],
        );
      }
      final iNgay = findAny(header, ['ngày thi', 'ngày']);
      final iGio = findAny(
        header,
        ['giờ thi', 'giờ bắt đầu', 'giờ bđ', 'thời gian thi', 'thời gian', 'giờ'],
      );
      final iCa = findAny(header, ['ca thi', 'ca']);
      final iTiet = findAny(header, ['tiết thi', 'tiết bắt đầu', 'tiết']);
      final iPhong = findAny(header, ['phòng thi', 'phòng', 'địa điểm']);
      final iSbd = findAny(header, ['sbd', 'số báo danh']);
      final iHinhThuc = findAny(header, ['hình thức thi', 'hình thức']);
      final iGhiChu = findAny(header, ['ghi chú', 'nhóm', 'lần thi', 'đợt thi']);
      if (iMon < 0 ||
          (iNgay < 0 && iGio < 0 && iCa < 0 && iTiet < 0 && iPhong < 0)) {
        continue;
      }

      final dateRe = RegExp(r'\d{1,2}/\d{1,2}/\d{4}');
      final timeRe = RegExp(r'\b\d{1,2}\s*[:hH]\s*\d{2}\b');

      for (var r = 1; r < trs.length; r++) {
        final tds = _safeRowCells(trs[r], includeTh: false);
        if (tds.isEmpty) continue;
        String g(int i) => (i >= 0 && i < tds.length) ? _clean(tds[i].text) : '';

        var mon = g(iMon);
        if (RegExp(r'^\d+$').hasMatch(mon) && iMon + 1 < tds.length) {
          final next = _clean(tds[iMon + 1].text);
          if (next.isNotEmpty && !RegExp(r'^\d+$').hasMatch(next)) {
            mon = next;
          }
        }
        if (mon.isEmpty) continue;

        final rawNgay = g(iNgay);
        final ngay = dateRe.firstMatch(rawNgay)?.group(0) ?? rawNgay;

        final rawGio = g(iGio);
        final rawCa = g(iCa);
        final rawTiet = g(iTiet);

        final timeParts = <String>[];
        if (rawGio.isNotEmpty) {
          timeParts.add(rawGio);
        } else {
          final inlineTime = timeRe.firstMatch(rawNgay)?.group(0);
          if (inlineTime != null) {
            timeParts.add(inlineTime.replaceAll(RegExp(r'\s*[hH]\s*'), ':'));
          }
        }
        if (rawCa.isNotEmpty &&
            !timeParts.any((p) => p.toLowerCase().contains(rawCa.toLowerCase()))) {
          final caLabel = RegExp(r'^\d+$').hasMatch(rawCa) ? 'Ca $rawCa' : rawCa;
          timeParts.add(caLabel);
        }
        if (rawTiet.isNotEmpty &&
            !timeParts.any((p) => p.toLowerCase().contains(rawTiet.toLowerCase()))) {
          final tietLabel =
              RegExp(r'^\d').hasMatch(rawTiet) ? 'Tiết $rawTiet' : rawTiet;
          timeParts.add(tietLabel);
        }
        final gio = timeParts.join(' · ');

        final phong = g(iPhong);
        final sbd = g(iSbd);
        final hinhThuc = g(iHinhThuc);
        final ghiChu = g(iGhiChu);
        final sbdText = sbd.isNotEmpty
            ? (sbd.toLowerCase().contains('sbd') ? sbd : 'SBD $sbd')
            : '';

        final pid = ExamItem.portalId(ngay, gio, mon);
        if (!seen.add(pid)) continue;

        final typeProbe = '$hinhThuc $ghiChu'.toLowerCase();
        exams.add(
          ExamItem(
            id: pid,
            subjectName: mon,
            examDate: ngay,
            examTime: gio,
            room: [phong, sbdText, hinhThuc, ghiChu]
                .where((e) => e.isNotEmpty)
                .join(' · '),
            examType: typeProbe.contains('giữa') ? 'Giữa học phần' : 'Cuối kỳ',
            isManual: false,
          ),
        );
      }
    }
    return exams;
  }

  /// Parses /TraCuuDiem/Index including summary and course evaluation detection.
  GradeData parseGrades(String html) {
    final doc = html_parser.parse(html);
    final bodyText = doc.body?.text ?? '';

    String grab(RegExp re) => _clean(re.firstMatch(bodyText)?.group(1));

    final summary = GradeSummary(
      msv: grab(RegExp(r'Mã sinh viên\s*:\s*([A-Za-z0-9]+)', caseSensitive: false)),
      xl4: grab(RegExp(r'Xếp loại học tập\s*\(Hệ 4\)\s*:\s*([^\n\r]+)', caseSensitive: false)),
      xl10: grab(RegExp(r'Xếp loại học tập\s*\(Hệ 10\)\s*:\s*([^\n\r]+)', caseSensitive: false)),
      tbcHt4: grab(RegExp(r'TBC học tập\s*\(Hệ 4\)\s*:\s*([0-9.,]+)', caseSensitive: false)),
      tbcTl4: grab(RegExp(r'TBC tích lũy\s*\(Hệ 4\)\s*:\s*([0-9.,]+)', caseSensitive: false)),
      tcTl: grab(RegExp(r'Số tín chỉ tích lũy\s*:\s*([0-9\s\/]+)', caseSensitive: false)),
      tcHt: grab(RegExp(r'Số tín chỉ học tập\s*:\s*([0-9]+)', caseSensitive: false)),
      tbcTl10: grab(RegExp(r'TBC tích lũy\s*\(Hệ 10\)\s*:\s*([0-9.,]+)', caseSensitive: false)),
    );

    int findAny(
      List<String> header,
      List<String> keywords, {
      List<String> exclude = const [],
    }) {
      for (var i = 0; i < header.length; i++) {
        final h = header[i].toLowerCase();
        if (exclude.any((ex) => h.contains(ex))) continue;
        if (keywords.any((kw) => h.contains(kw))) return i;
      }
      return -1;
    }

    final evalRegex = RegExp(
      r'đánh giá|khảo sát|danhgia|khaosat|phiếu đánh giá|khao-sat|danh-gia',
      caseSensitive: false,
    );

    final items = <GradeItem>[];
    for (final table in _safeQueryAllDoc(doc, 'table')) {
      if (_safeQueryAllEl(table, 'table').isNotEmpty) continue;
      final trs = _safeQueryAllEl(table, 'tr');
      if (trs.length < 2) continue;

      final header = _safeRowCells(trs.first)
          .map((c) => _clean(c.text))
          .toList();

      final iKy = findAny(
        header,
        ['kỳ thứ', 'học kỳ', 'kỳ học', 'kỳ'],
        exclude: ['đăng ký'],
      );
      final iMaHp = findAny(
        header,
        ['mã hp', 'mã học phần', 'mã môn'],
      );
      var iMon = findAny(
        header,
        ['tên học phần', 'tên môn', 'tên hp'],
        exclude: ['mã'],
      );
      if (iMon < 0) {
        iMon = findAny(header, ['học phần', 'môn học'], exclude: ['mã']);
      }
      final iTc = findAny(header, ['số tc', 'tín chỉ', 'tc', 'đvht']);
      final iTp = findAny(
        header,
        ['điểm thành phần', 'thành phần', 'quá trình', 'đqt', 'tp1'],
      );
      final iThi = findAny(
        header,
        ['điểm thi', 'thi lần 1', 'thi'],
        exclude: ['phòng', 'ngày', 'giờ'],
      );
      final iTbchp = findAny(
        header,
        ['tbchp', 'tổng kết', 'tk hp', 'điểm tk', 'tk10', 'hệ 10'],
      );
      final iChu = findAny(header, ['điểm chữ', 'chữ']);

      final iGhiChu = findAny(
        header,
        ['ghi chú', 'trạng thái', 'khảo sát', 'đánh giá'],
      );

      if (iMon < 0 || (iTbchp < 0 && iThi < 0 && iTp < 0)) continue;

      bool isNumericScore(String s) {
        final norm = s.trim().replaceAll(',', '.');
        return norm.isNotEmpty && double.tryParse(norm) != null;
      }

      bool isValidLetterGrade(String s) {
        final norm = s.trim().toUpperCase();
        return RegExp(r'^[A-F][+-]?$').hasMatch(norm);
      }

      for (var r = 1; r < trs.length; r++) {
        final row = trs[r];
        final tds = _safeRowCells(row, includeTh: false);
        if (tds.isEmpty) continue;
        String g(int i) => (i >= 0 && i < tds.length) ? _clean(tds[i].text) : '';

        final mon = g(iMon);
        if (mon.isEmpty ||
            RegExp(r'^(\d+|stt)$', caseSensitive: false).hasMatch(mon)) {
          continue;
        }

        var ky = g(iKy);
        if (ky.isEmpty && tds.length > 1) {
          final c1 = _clean(tds[1].text);
          if (RegExp(r'^[1-9]\d?$').hasMatch(c1)) ky = c1;
        }

        final tp = g(iTp);
        final thi = g(iThi);
        final tbchp = g(iTbchp);
        final chu = g(iChu);
        final ghiChu = g(iGhiChu);

        // Inspect ONLY score / note cells (NEVER subject name column iMon)
        var evalLink = '';
        var evalLinkInFinalCell = '';
        var hasEvalTextInScoreOrNote = false;
        var hasForcedEvalInFinalCell = false;

        for (var idx = 0; idx < tds.length; idx++) {
          if (idx == iMon || idx == iKy || idx == iTc) continue;
          final cell = tds[idx];
          final cellLower = _clean(cell.text).toLowerCase();
          final isFinalCell = idx == iTbchp || idx == iChu;

          if (evalRegex.hasMatch(cellLower) ||
              cellLower.contains('chưa đánh giá') ||
              cellLower.contains('cần đánh giá') ||
              cellLower.contains('làm khảo sát')) {
            hasEvalTextInScoreOrNote = true;
            if (isFinalCell) hasForcedEvalInFinalCell = true;
          }

          for (final a in _safeQueryAllEl(cell, 'a')) {
            final href = a.attributes['href']?.trim() ?? '';
            if (href.isEmpty) continue;
            final ltxt = _clean(a.text).toLowerCase();
            if (evalRegex.hasMatch('$ltxt $href')) {
              final resolved = _resolveUri(href, Uri.parse(gradesUrl)).toString();
              if (evalLink.isEmpty) evalLink = resolved;
              if (isFinalCell && evalLinkInFinalCell.isEmpty) {
                evalLinkInFinalCell = resolved;
              }
            }
          }
        }

        final hasRealScore = isNumericScore(tbchp) ||
            isValidLetterGrade(chu) ||
            isNumericScore(thi);

        final needEval = hasRealScore
            ? (evalLinkInFinalCell.isNotEmpty || hasForcedEvalInFinalCell)
            : (evalLink.isNotEmpty ||
                hasEvalTextInScoreOrNote ||
                evalRegex.hasMatch(ghiChu.toLowerCase()));

        items.add(
          GradeItem(
            ky: ky,
            credits: g(iTc),
            componentScore: tp,
            subjectName: mon,
            examScore: thi,
            finalScore: tbchp,
            letterGrade: chu,
            requiresEvaluation: needEval,
            evaluationUrl: evalLink.isNotEmpty ? evalLink : gradesUrl,
            subjectCode: g(iMaHp),
          ),
        );
      }
    }

    return GradeData(summary: summary, items: items);
  }

  /// Parses notifications/news from /ThongTin/ThongBao?CatID=X
  List<NewsItem> parseNews(String html) {
    final doc = html_parser.parse(html);
    final seen = <String>{};
    final out = <NewsItem>[];
    final dateRe = RegExp(r'\d{1,2}/\s*\d{1,2}/\s*\d{4}');

    for (final a in _safeQueryAllDoc(doc, 'a')) {
      final href = a.attributes['href']?.trim() ?? '';
      if (!href.toLowerCase().contains('/common/chitiettin/')) continue;
      final title = _clean(a.text);
      if (href.isEmpty || title.isEmpty) continue;
      final absUrl = _resolveUri(href, Uri.parse(baseUrl)).toString();
      if (!seen.add(absUrl)) continue;

      var date = '';
      dom.Element? box = a;
      for (var i = 0; i < 4 && box != null; i++) {
        final m = dateRe.firstMatch(box.text);
        if (m != null) {
          date = m.group(0)!.replaceAll(RegExp(r'\s+'), '');
          break;
        }
        box = box.parent;
      }

      out.add(NewsItem(title: title, url: absUrl, date: date));
    }
    return out;
  }

  void dispose() {
    _httpClient.close(force: true);
  }
}

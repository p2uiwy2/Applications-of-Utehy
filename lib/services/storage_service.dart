import 'dart:convert';
import 'package:shared_preferences/shared_preferences.dart';
import '../models/models.dart';

class StorageService {
  StorageService._(this._prefs);

  final SharedPreferences _prefs;

  static Future<StorageService> init() async {
    final prefs = await SharedPreferences.getInstance();
    return StorageService._(prefs);
  }

  // Theme & Semester
  bool get isDark => _prefs.getBool('dark_mode') ?? false;
  Future<void> setDark(bool value) => _prefs.setBool('dark_mode', value);

  String get selectedSemester =>
      _prefs.getString('selected_semester') ?? 'Hiện tại';
  Future<void> setSelectedSemester(String value) =>
      _prefs.setString('selected_semester', value);

  // Credentials (Base64 encoded like the Kotlin app)
  Future<void> saveCredentials(String username, String password) async {
    await _prefs.setString('auth_u', base64Encode(utf8.encode(username)));
    await _prefs.setString('auth_p', base64Encode(utf8.encode(password)));
  }

  (String, String) getCredentials() {
    final uRaw = _prefs.getString('auth_u') ?? '';
    final pRaw = _prefs.getString('auth_p') ?? '';
    try {
      final u = uRaw.isEmpty ? '' : utf8.decode(base64Decode(uRaw));
      final p = pRaw.isEmpty ? '' : utf8.decode(base64Decode(pRaw));
      return (u, p);
    } catch (_) {
      return ('', '');
    }
  }

  Future<void> clearCredentials() async {
    await _prefs.remove('auth_u');
    await _prefs.remove('auth_p');
  }

  // Session cookies (shared between http client and webview_flutter)
  Map<String, String> getCookies() {
    final raw = _prefs.getString('session_cookies');
    if (raw == null || raw.isEmpty) return {};
    try {
      final decoded = jsonDecode(raw);
      if (decoded is Map) {
        return decoded.map(
          (k, v) => MapEntry(k.toString(), v.toString()),
        );
      }
    } catch (_) {}
    return {};
  }

  Future<void> saveCookies(Map<String, String> cookies) =>
      _prefs.setString('session_cookies', jsonEncode(cookies));

  Future<void> clearCookies() => _prefs.remove('session_cookies');

  // PIN for Grades
  String get scorePin => _prefs.getString('score_pin') ?? '';
  Future<void> saveScorePin(String pin) => _prefs.setString('score_pin', pin);

  // Home Pinned / Hidden items
  Set<String> getPinnedItems() {
    final list = _prefs.getStringList('pinned_items');
    if (list == null) return {'personal_info'};
    return list.toSet();
  }

  Future<void> savePinnedItems(Set<String> items) =>
      _prefs.setStringList('pinned_items', items.toList());

  Set<String> getHiddenItems() =>
      (_prefs.getStringList('hidden_items') ?? []).toSet();

  Future<void> saveHiddenItems(Set<String> items) =>
      _prefs.setStringList('hidden_items', items.toList());

  // Exams (Manual + Deleted IDs + Portal)
  Set<String> getDeletedExamIds() =>
      (_prefs.getStringList('deleted_exam_ids') ?? []).toSet();

  Future<void> saveDeletedExamIds(Set<String> ids) =>
      _prefs.setStringList('deleted_exam_ids', ids.toList());

  List<ExamItem> getManualExams() =>
      ExamItem.listFromJsonString(_prefs.getString('manual_exams_json'));

  Future<void> saveManualExams(List<ExamItem> items) =>
      _prefs.setString('manual_exams_json', ExamItem.listToJsonString(items));

  List<ExamItem> getPortalExams() =>
      ExamItem.listFromJsonString(_prefs.getString('lichthi_items_json'));

  Future<void> savePortalExams(List<ExamItem> items, String timeStr) async {
    await _prefs.setString(
      'lichthi_items_json',
      ExamItem.listToJsonString(items),
    );
    await _prefs.setString('lichthi_time', timeStr);
  }

  String get examSyncTime => _prefs.getString('lichthi_time') ?? '';

  List<ExamItem> getAllVisibleExams() {
    final deleted = getDeletedExamIds();
    final manual = getManualExams().where((e) => !deleted.contains(e.id));
    final portal = getPortalExams().where((e) => !deleted.contains(e.id));
    return [...manual, ...portal];
  }

  // Student Profile
  StudentProfile getProfile() => StudentProfile(
        fullName: _prefs.getString('student_name') ?? '',
        studentId: _prefs.getString('student_msv') ?? '',
        classCode: _prefs.getString('student_class') ?? '',
        role: _prefs.getString('student_role') ?? '',
        gpa: _prefs.getString('student_gpa') ?? '',
        accumulatedCredits: _prefs.getString('student_credits') ?? '',
      );

  Future<void> saveProfile(
    StudentProfile profile, {
    required String timeStr,
    bool preserveCustomRole = true,
  }) async {
    if (profile.fullName.trim().isNotEmpty) {
      await _prefs.setString('student_name', profile.fullName.trim());
    }
    if (profile.studentId.trim().isNotEmpty) {
      await _prefs.setString('student_msv', profile.studentId.trim());
    }
    if (profile.classCode.trim().isNotEmpty) {
      await _prefs.setString('student_class', profile.classCode.trim());
    }
    if (profile.gpa.trim().isNotEmpty) {
      await _prefs.setString('student_gpa', profile.gpa.trim());
    }
    if (profile.accumulatedCredits.trim().isNotEmpty) {
      await _prefs.setString(
        'student_credits',
        profile.accumulatedCredits.trim(),
      );
    }
    final existingRole = _prefs.getString('student_role') ?? '';
    if (profile.role.trim().isNotEmpty &&
        (!preserveCustomRole || existingRole.trim().isEmpty)) {
      await _prefs.setString('student_role', profile.role.trim());
    }
    await _prefs.setString('profile_time', timeStr);
  }

  Future<void> saveRole(String role) =>
      _prefs.setString('student_role', role.trim());

  String get profileSyncTime => _prefs.getString('profile_time') ?? '';

  // Schedule
  List<ScheduleWeek> getScheduleWeeks() =>
      ScheduleWeek.listFromJsonString(_prefs.getString('lichhoc_json'));

  Future<void> saveScheduleWeeks(List<ScheduleWeek> weeks, String timeStr) async {
    await _prefs.setString(
      'lichhoc_json',
      ScheduleWeek.listToJsonString(weeks),
    );
    await _prefs.setString('lichhoc_time', timeStr);
  }

  String get scheduleSyncTime => _prefs.getString('lichhoc_time') ?? '';

  // Grades
  GradeData getGradeData() =>
      GradeData.fromJsonString(_prefs.getString('diem_json'));

  Future<void> saveGradeData(GradeData data, String timeStr) async {
    await _prefs.setString('diem_json', data.toJsonString());
    await _prefs.setString('diem_time', timeStr);
  }

  String get gradeSyncTime => _prefs.getString('diem_time') ?? '';

  // Last full sync timestamp
  int get lastSyncTs => _prefs.getInt('last_sync_ts') ?? 0;
  Future<void> setLastSyncTs(int ts) => _prefs.setInt('last_sync_ts', ts);

  // Auto-sync (every 3h on Wi-Fi)
  bool get autoSyncEnabled => _prefs.getBool('auto_sync_enabled') ?? true;
  Future<void> setAutoSyncEnabled(bool value) =>
      _prefs.setBool('auto_sync_enabled', value);

  // Pending update notification from background task
  String? get pendingUpdateJson => _prefs.getString('pending_update_json');
  Future<void> setPendingUpdateJson(String? raw) async {
    if (raw == null || raw.isEmpty) {
      await _prefs.remove('pending_update_json');
    } else {
      await _prefs.setString('pending_update_json', raw);
    }
  }

  // Profile Avatar local path
  String get avatarPath => _prefs.getString('avatar_path') ?? '';
  Future<void> saveAvatarPath(String? path) async {
    if (path == null || path.trim().isEmpty) {
      await _prefs.remove('avatar_path');
    } else {
      await _prefs.setString('avatar_path', path.trim());
    }
  }

  /// Maps course codes (e.g. 141104) to full Vietnamese subject names
  /// from synced grades and schedule rows.
  Map<String, String> getSubjectNameMap() {
    final map = <String, String>{};
    for (final g in getGradeData().items) {
      final code = g.subjectCode.trim();
      final name = g.subjectName.trim();
      if (code.isNotEmpty && name.isNotEmpty && name != code) {
        map[code] = name;
      }
    }
    for (final week in getScheduleWeeks()) {
      for (final row in week.rows) {
        final code = row.subjectCode.trim();
        final name = row.subjectName.trim();
        final isCodeOnly =
            RegExp(r'^[A-Za-z0-9._-]{4,14}$').hasMatch(name) &&
                !name.contains(' ');
        if (code.isNotEmpty && name.isNotEmpty && !isCodeOnly) {
          map.putIfAbsent(code, () => name);
        }
      }
    }
    return map;
  }

  // Utility helpers matching Kotlin
  String? getFirstSyncedSubjectName() {
    final subjectMap = getSubjectNameMap();
    for (final week in getScheduleWeeks()) {
      for (final row in week.rows) {
        final name = row.displaySubjectName(subjectMap).trim();
        if (name.isNotEmpty) return name;
      }
    }
    return null;
  }

  String getDisplayStudentName() {
    final p = getProfile();
    if (p.fullName.trim().isNotEmpty) return p.fullName.trim();
    if (p.studentId.trim().isNotEmpty) return p.studentId.trim();
    final (u, _) = getCredentials();
    if (u.trim().isNotEmpty) return u.trim();
    return 'Chưa đăng nhập';
  }

  /// Groups distinct lecturers from the actual synced class schedule,
  /// collecting all subjects each lecturer teaches.
  List<TeacherGroup> getGroupedTeachersFromSchedule() {
    final subjectMap = getSubjectNameMap();
    final map = <String, ({String name, Set<String> subjects})>{};
    for (final week in getScheduleWeeks()) {
      for (final row in week.rows) {
        final gv = row.lecturer.trim();
        if (gv.isEmpty) continue;
        final key = gv.toLowerCase();
        final entry = map.putIfAbsent(
          key,
          () => (name: gv, subjects: <String>{}),
        );
        final mon = row.displaySubjectName(subjectMap).trim();
        if (mon.isNotEmpty) entry.subjects.add(mon);
      }
    }
    final result = map.values
        .map(
          (e) => TeacherGroup(
            teacherName: e.name,
            subjects: e.subjects.toList()..sort(),
          ),
        )
        .toList()
      ..sort((a, b) => a.teacherName.compareTo(b.teacherName));
    return result;
  }
}

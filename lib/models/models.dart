import 'dart:convert';
import 'package:material_ui/material_ui.dart';

class ExamItem {
  const ExamItem({
    required this.id,
    required this.subjectName,
    required this.examDate,
    required this.examTime,
    required this.room,
    this.examType = 'Cuối kỳ',
    this.isManual = false,
  });

  final String id;
  final String subjectName;
  final String examDate;
  final String examTime;
  final String room;
  final String examType;
  final bool isManual;

  Map<String, dynamic> toJson() => {
        'id': id,
        'subjectName': subjectName,
        'examDate': examDate,
        'examTime': examTime,
        'room': room,
        'examType': examType,
        'isManual': isManual,
      };

  factory ExamItem.fromJson(Map<String, dynamic> json) => ExamItem(
        id: (json['id'] as String?)?.isNotEmpty == true
            ? json['id'] as String
            : _fallbackId(),
        subjectName: (json['subjectName'] as String?) ?? '',
        examDate: (json['examDate'] as String?) ?? '',
        examTime: (json['examTime'] as String?) ?? '',
        room: (json['room'] as String?) ?? '',
        examType: (json['examType'] as String?) ?? 'Cuối kỳ',
        isManual: (json['isManual'] as bool?) ?? false,
      );

  static String listToJsonString(List<ExamItem> items) =>
      jsonEncode(items.map((e) => e.toJson()).toList());

  static List<ExamItem> listFromJsonString(String? raw) {
    if (raw == null || raw.trim().isEmpty) return [];
    try {
      final decoded = jsonDecode(raw);
      if (decoded is List) {
        return decoded
            .whereType<Map>()
            .map((e) => ExamItem.fromJson(Map<String, dynamic>.from(e)))
            .toList();
      }
    } catch (_) {}
    return [];
  }

  static String portalId(String date, String time, String subject) {
    final norm =
        '${date.trim()}|${time.trim()}|${subject.trim()}'.toLowerCase();
    var hash = 0;
    for (final unit in norm.codeUnits) {
      hash = ((hash * 31) + unit) & 0x7fffffff;
    }
    return 'portal_$hash';
  }

  DateTime? get parsedDate {
    final raw = examDate.trim();
    final dmy = RegExp(r'(\d{1,2})/(\d{1,2})/(\d{4})').firstMatch(raw);
    if (dmy != null) {
      final d = int.tryParse(dmy.group(1)!);
      final m = int.tryParse(dmy.group(2)!);
      final y = int.tryParse(dmy.group(3)!);
      if (d != null && m != null && y != null) {
        return DateTime(y, m, d);
      }
    }
    final ymd = RegExp(r'(\d{4})-(\d{1,2})-(\d{1,2})').firstMatch(raw);
    if (ymd != null) {
      final y = int.tryParse(ymd.group(1)!);
      final m = int.tryParse(ymd.group(2)!);
      final d = int.tryParse(ymd.group(3)!);
      if (d != null && m != null && y != null) {
        return DateTime(y, m, d);
      }
    }
    return null;
  }

  bool isPast([DateTime? now]) {
    final dt = parsedDate;
    if (dt == null) return false;
    final ref = now ?? DateTime.now();
    final today = DateTime(ref.year, ref.month, ref.day);
    return dt.isBefore(today);
  }

  static String _fallbackId() =>
      'manual_${DateTime.now().microsecondsSinceEpoch}';
}

class GradeItem {
  const GradeItem({
    required this.ky,
    required this.credits,
    required this.componentScore,
    required this.subjectName,
    required this.examScore,
    required this.finalScore,
    required this.letterGrade,
    this.requiresEvaluation = false,
    this.evaluationUrl = '',
    this.subjectCode = '',
  });

  final String ky;
  final String credits;
  final String componentScore;
  final String subjectName;
  final String examScore;
  final String finalScore;
  final String letterGrade;
  final bool requiresEvaluation;
  final String evaluationUrl;
  final String subjectCode;

  List<String> toRow() => [
        ky,
        credits,
        componentScore,
        subjectName,
        examScore,
        finalScore,
        letterGrade,
        requiresEvaluation ? '1' : '0',
        evaluationUrl,
        subjectCode,
      ];

  factory GradeItem.fromRow(List<dynamic> row) {
    String g(int i) => i < row.length ? (row[i]?.toString() ?? '') : '';
    return GradeItem(
      ky: g(0),
      credits: g(1),
      componentScore: g(2),
      subjectName: g(3),
      examScore: g(4),
      finalScore: g(5),
      letterGrade: g(6),
      requiresEvaluation: g(7) == '1',
      evaluationUrl: g(8),
      subjectCode: g(9),
    );
  }
}

class GradeSummary {
  const GradeSummary({
    this.msv = '',
    this.xl4 = '',
    this.xl10 = '',
    this.tbcHt4 = '',
    this.tbcTl4 = '',
    this.tcTl = '',
    this.tcHt = '',
    this.tbcTl10 = '',
  });

  final String msv;
  final String xl4;
  final String xl10;
  final String tbcHt4;
  final String tbcTl4;
  final String tcTl;
  final String tcHt;
  final String tbcTl10;

  bool get isEmpty =>
      msv.isEmpty &&
      xl4.isEmpty &&
      xl10.isEmpty &&
      tbcHt4.isEmpty &&
      tbcTl4.isEmpty &&
      tcTl.isEmpty &&
      tcHt.isEmpty &&
      tbcTl10.isEmpty;

  Map<String, dynamic> toJson() => {
        'msv': msv,
        'xl4': xl4,
        'xl10': xl10,
        'tbcHt4': tbcHt4,
        'tbcTl4': tbcTl4,
        'tcTl': tcTl,
        'tcHt': tcHt,
        'tbcTl10': tbcTl10,
      };

  factory GradeSummary.fromJson(Map<String, dynamic> json) => GradeSummary(
        msv: (json['msv'] ?? '').toString().trim(),
        xl4: (json['xl4'] ?? '').toString().trim(),
        xl10: (json['xl10'] ?? '').toString().trim(),
        tbcHt4: (json['tbcHt4'] ?? '').toString().trim(),
        tbcTl4: (json['tbcTl4'] ?? '').toString().trim(),
        tcTl: (json['tcTl'] ?? '').toString().trim(),
        tcHt: (json['tcHt'] ?? '').toString().trim(),
        tbcTl10: (json['tbcTl10'] ?? '').toString().trim(),
      );
}

class GradeData {
  const GradeData({
    required this.summary,
    required this.items,
  });

  final GradeSummary summary;
  final List<GradeItem> items;

  bool get isEmpty => summary.isEmpty && items.isEmpty;

  String toJsonString() => jsonEncode({
        'summary': summary.toJson(),
        'rows': items.map((e) => e.toRow()).toList(),
      });

  static GradeData fromJsonString(String? raw) {
    if (raw == null || raw.trim().isEmpty) {
      return const GradeData(summary: GradeSummary(), items: []);
    }
    try {
      final decoded = jsonDecode(raw);
      if (decoded is Map) {
        final sumMap = decoded['summary'];
        final summary = sumMap is Map
            ? GradeSummary.fromJson(Map<String, dynamic>.from(sumMap))
            : const GradeSummary();
        final rowsRaw = decoded['rows'];
        final items = <GradeItem>[];
        if (rowsRaw is List) {
          for (final r in rowsRaw) {
            if (r is List) {
              items.add(GradeItem.fromRow(r));
            }
          }
        }
        return GradeData(summary: summary, items: items);
      }
    } catch (_) {}
    return const GradeData(summary: GradeSummary(), items: []);
  }
}

class ScheduleRow {
  const ScheduleRow({
    required this.dayOfWeek,
    required this.periods,
    required this.subjectName,
    required this.room,
    required this.lecturer,
    this.subjectCode = '',
    this.startDate = '',
    this.endDate = '',
    this.specificDate = '',
    this.weekList = '',
  });

  final String dayOfWeek;
  final String periods;
  final String subjectName;
  final String room;
  final String lecturer;
  final String subjectCode;
  final String startDate;
  final String endDate;
  final String specificDate;
  final String weekList;

  String get normalizedDayKey {
    final d = dayOfWeek.trim();
    if (d.isEmpty) return 'Khác';
    final lower = d.toLowerCase();
    if (lower == '8' || lower.contains('cn') || lower.contains('chủ nhật')) {
      return 'CN';
    }
    final match = RegExp(r'[2-7]').firstMatch(lower);
    if (match != null) return match.group(0)!;
    return d;
  }

  static String? dayKeyForDate(DateTime dt) {
    switch (dt.weekday) {
      case DateTime.monday:
        return '2';
      case DateTime.tuesday:
        return '3';
      case DateTime.wednesday:
        return '4';
      case DateTime.thursday:
        return '5';
      case DateTime.friday:
        return '6';
      case DateTime.saturday:
        return '7';
      case DateTime.sunday:
        return 'CN';
    }
    return null;
  }

  static DateTime? parseDateString(String raw) {
    final s = raw.trim();
    if (s.isEmpty) return null;
    final dmy = RegExp(r'(\d{1,2})/(\d{1,2})/(\d{4})').firstMatch(s);
    if (dmy != null) {
      final d = int.tryParse(dmy.group(1)!);
      final m = int.tryParse(dmy.group(2)!);
      final y = int.tryParse(dmy.group(3)!);
      if (d != null && m != null && y != null) return DateTime(y, m, d);
    }
    final ymd = RegExp(r'(\d{4})-(\d{1,2})-(\d{1,2})').firstMatch(s);
    if (ymd != null) {
      final y = int.tryParse(ymd.group(1)!);
      final m = int.tryParse(ymd.group(2)!);
      final d = int.tryParse(ymd.group(3)!);
      if (d != null && m != null && y != null) return DateTime(y, m, d);
    }
    return null;
  }

  static bool _weekListContains(String weekListRaw, int weekNum) {
    if (weekListRaw.trim().isEmpty) return true;
    final tokens = weekListRaw.split(RegExp(r'[,;\s]+'));
    var parsedAny = false;
    for (final t in tokens) {
      final part = t.trim();
      if (part.isEmpty) continue;
      final range = RegExp(r'^(\d+)-(\d+)$').firstMatch(part);
      if (range != null) {
        final a = int.tryParse(range.group(1)!);
        final b = int.tryParse(range.group(2)!);
        if (a != null && b != null) {
          parsedAny = true;
          if (weekNum >= a && weekNum <= b) return true;
        }
      } else {
        final n = int.tryParse(part);
        if (n != null) {
          parsedAny = true;
          if (n == weekNum) return true;
        }
      }
    }
    return !parsedAny;
  }

  /// Checks whether this class session actually occurs on [date]
  /// using specificDate, [startDate..endDate], and optional weekList.
  bool occursOnDate(DateTime date, {int? weekNumber}) {
    final target = DateTime(date.year, date.month, date.day);

    final exact = parseDateString(specificDate);
    if (exact != null) {
      return exact.year == target.year &&
          exact.month == target.month &&
          exact.day == target.day;
    }

    final keyForTarget = dayKeyForDate(target);
    if (keyForTarget != null && normalizedDayKey != keyForTarget) {
      return false;
    }

    final s = parseDateString(startDate);
    if (s != null && target.isBefore(s)) return false;

    final e = parseDateString(endDate);
    if (e != null && target.isAfter(e)) return false;

    if (weekNumber != null && weekList.trim().isNotEmpty) {
      if (!_weekListContains(weekList, weekNumber)) return false;
    }

    return true;
  }

  bool get hasExplicitDateConstraint =>
      parseDateString(specificDate) != null ||
      parseDateString(startDate) != null ||
      parseDateString(endDate) != null ||
      weekList.trim().isNotEmpty;

  String displaySubjectName(Map<String, String> subjectMap) {
    final rawName = subjectName.trim();
    final code = subjectCode.trim();
    final looksLikeCodeOnly = RegExp(r'^[A-Za-z0-9._-]{4,14}$').hasMatch(rawName) &&
        !rawName.contains(' ');
    if (rawName.isEmpty || looksLikeCodeOnly || rawName == code) {
      if (code.isNotEmpty && subjectMap.containsKey(code)) {
        return subjectMap[code]!;
      }
      if (rawName.isNotEmpty && subjectMap.containsKey(rawName)) {
        return subjectMap[rawName]!;
      }
    }
    return rawName.isNotEmpty ? rawName : code;
  }

  String get effectiveCode {
    if (subjectCode.trim().isNotEmpty) return subjectCode.trim();
    final raw = subjectName.trim();
    if (RegExp(r'^\d{4,10}$').hasMatch(raw)) return raw;
    return '';
  }

  List<String> toRawList() => [
        dayOfWeek,
        periods,
        subjectName,
        room,
        lecturer,
        subjectCode,
        startDate,
        endDate,
        specificDate,
        weekList,
      ];

  factory ScheduleRow.fromRawList(List<dynamic> list) {
    String g(int i) => i < list.length ? (list[i]?.toString() ?? '').trim() : '';
    return ScheduleRow(
      dayOfWeek: g(0),
      periods: g(1),
      subjectName: g(2),
      room: g(3),
      lecturer: g(4),
      subjectCode: g(5),
      startDate: g(6),
      endDate: g(7),
      specificDate: g(8),
      weekList: g(9),
    );
  }
}

class ScheduleWeek {
  const ScheduleWeek({
    required this.title,
    required this.rows,
  });

  final String title;
  final List<ScheduleRow> rows;

  int? get weekNumber {
    final m = RegExp(r'(?:tuần|thứ)\s*(\d+)', caseSensitive: false)
        .firstMatch(title);
    return m != null ? int.tryParse(m.group(1)!) : null;
  }

  /// Extracts `(startMonday, endSunday)` from titles like
  /// `Lịch tuần thứ 18 (từ 28/12/2026 đến 03/01/2027)` or `Tuần 18 (28/12 - 03/01/2027)`.
  (DateTime, DateTime)? get dateRange {
    final fullDates = <DateTime>[];
    for (final m in RegExp(r'(\d{1,2})/(\d{1,2})/(\d{4})').allMatches(title)) {
      final d = int.tryParse(m.group(1)!);
      final mo = int.tryParse(m.group(2)!);
      final y = int.tryParse(m.group(3)!);
      if (d != null && mo != null && y != null) {
        fullDates.add(DateTime(y, mo, d));
      }
    }
    if (fullDates.length >= 2) {
      return (fullDates.first, fullDates[1]);
    }
    if (fullDates.length == 1) {
      final dt = fullDates.first;
      final mon = dt.subtract(Duration(days: dt.weekday - DateTime.monday));
      return (mon, mon.add(const Duration(days: 6)));
    }
    final shortMatches =
        RegExp(r'(\d{1,2})/(\d{1,2})').allMatches(title).toList();
    if (shortMatches.length >= 2) {
      final now = DateTime.now();
      final d1 = int.tryParse(shortMatches[0].group(1)!);
      final m1 = int.tryParse(shortMatches[0].group(2)!);
      final d2 = int.tryParse(shortMatches[1].group(1)!);
      final m2 = int.tryParse(shortMatches[1].group(2)!);
      if (d1 != null && m1 != null && d2 != null && m2 != null) {
        var startYear = now.year;
        if (m1 >= 11 && now.month <= 2) {
          startYear = now.year - 1;
        } else if (m1 <= 2 && now.month >= 11) {
          startYear = now.year + 1;
        }
        final start = DateTime(startYear, m1, d1);
        final endYear = m2 < m1 ? startYear + 1 : startYear;
        return (start, DateTime(endYear, m2, d2));
      }
    }
    return null;
  }

  static DateTime mondayOf(DateTime date) {
    final d = DateTime(date.year, date.month, date.day);
    return d.subtract(Duration(days: d.weekday - DateTime.monday));
  }

  static int findCurrentWeekIndex(List<ScheduleWeek> weeks, [DateTime? now]) {
    if (weeks.isEmpty) return 0;
    final ref = now ?? DateTime.now();
    final today = DateTime(ref.year, ref.month, ref.day);
    for (var i = 0; i < weeks.length; i++) {
      final range = weeks[i].dateRange;
      if (range != null &&
          !today.isBefore(range.$1) &&
          !today.isAfter(range.$2)) {
        return i;
      }
    }
    for (var i = 0; i < weeks.length; i++) {
      final range = weeks[i].dateRange;
      if (range != null && !range.$1.isBefore(today)) {
        return i;
      }
    }
    return weeks.length - 1;
  }

  Map<String, dynamic> toJson() => {
        'tuan': title,
        'rows': rows.map((r) => r.toRawList()).toList(),
      };

  static String listToJsonString(List<ScheduleWeek> weeks) =>
      jsonEncode(weeks.map((w) => w.toJson()).toList());

  static List<ScheduleWeek> listFromJsonString(String? raw) {
    if (raw == null || raw.trim().isEmpty) return [];
    try {
      final decoded = jsonDecode(raw);
      if (decoded is List) {
        return decoded.whereType<Map>().map((w) {
          final rowsRaw = w['rows'];
          final rows = <ScheduleRow>[];
          if (rowsRaw is List) {
            for (final r in rowsRaw) {
              if (r is List) rows.add(ScheduleRow.fromRawList(r));
            }
          }
          return ScheduleWeek(
            title: (w['tuan'] ?? 'Thời khóa biểu').toString(),
            rows: rows,
          );
        }).toList();
      }
    } catch (_) {}
    return [];
  }
}

class StudentProfile {
  const StudentProfile({
    this.fullName = '',
    this.studentId = '',
    this.classCode = '',
    this.role = '',
    this.gpa = '',
    this.accumulatedCredits = '',
  });

  final String fullName;
  final String studentId;
  final String classCode;
  final String role;
  final String gpa;
  final String accumulatedCredits;
}

class TeacherGroup {
  const TeacherGroup({
    required this.teacherName,
    required this.subjects,
  });

  final String teacherName;
  final List<String> subjects;
}

class NewsItem {
  const NewsItem({
    required this.title,
    required this.url,
    required this.date,
  });

  final String title;
  final String url;
  final String date;
}

class HomeItemDef {
  const HomeItemDef({
    required this.id,
    required this.title,
    required this.icon,
    required this.iconBg,
    this.defaultPinned = false,
  });

  final String id;
  final String title;
  final IconData icon;
  final Color iconBg;
  final bool defaultPinned;
}

class QuizQuestion {
  const QuizQuestion({
    required this.question,
    required this.options,
    required this.correctIndex,
    required this.sourceSentence,
  });

  final String question;
  final List<String> options;
  final int correctIndex;
  final String sourceSentence;
}

class FlashcardItem {
  const FlashcardItem({
    required this.front,
    required this.back,
  });

  final String front;
  final String back;
}

class PortalSyncResult {
  const PortalSyncResult({
    required this.success,
    required this.message,
    this.authFailed = false,
    this.profile,
    this.scheduleWeeks = const [],
    this.portalExams = const [],
    this.gradeData,
  });

  final bool success;
  final String message;
  final bool authFailed;
  final StudentProfile? profile;
  final List<ScheduleWeek> scheduleWeeks;
  final List<ExamItem> portalExams;
  final GradeData? gradeData;
}

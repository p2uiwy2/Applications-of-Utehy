import 'package:material_ui/material_ui.dart';
import 'package:intl/intl.dart';
import '../models/models.dart';
import '../theme/attio_theme.dart';

class ScheduleTab extends StatelessWidget {
  const ScheduleTab({
    super.key,
    required this.colors,
    required this.selectedSemester,
    required this.syncTime,
    required this.weeks,
    required this.exams,
    required this.subjectNameMap,
    required this.selectedWeekIndex,
    required this.calendarWeekOffset,
    required this.selectedDayFilter,
    required this.isSyncing,
    required this.onSync,
    required this.onWeekChanged,
    required this.onCalendarWeekOffsetChanged,
    required this.onDayFilterChanged,
    required this.onAddExam,
    required this.onDeleteExam,
  });

  final AttioColors colors;
  final String selectedSemester;
  final String syncTime;
  final List<ScheduleWeek> weeks;
  final List<ExamItem> exams;
  final Map<String, String> subjectNameMap;
  final int selectedWeekIndex;
  final int calendarWeekOffset;
  final String selectedDayFilter;
  final bool isSyncing;
  final VoidCallback onSync;
  final ValueChanged<int> onWeekChanged;
  final ValueChanged<int> onCalendarWeekOffsetChanged;
  final ValueChanged<String> onDayFilterChanged;
  final VoidCallback onAddExam;
  final ValueChanged<ExamItem> onDeleteExam;

  static const _dayItems = <(String, String)>[
    ('ALL', 'Tất cả'),
    ('2', 'T2'),
    ('3', 'T3'),
    ('4', 'T4'),
    ('5', 'T5'),
    ('6', 'T6'),
    ('7', 'T7'),
    ('CN', 'CN'),
  ];

  static const _weekdayKeys = ['2', '3', '4', '5', '6', '7', 'CN'];

  String? _dayKeyForDate(DateTime dt) => ScheduleRow.dayKeyForDate(dt);

  /// Groups ONLY exams whose exact day/month/year falls in [weekMonday .. weekMonday+6].
  Map<String, List<ExamItem>> _groupExamsForWeek(DateTime weekMonday) {
    final map = <String, List<ExamItem>>{};
    final weekEnd = weekMonday.add(const Duration(days: 6));
    for (final e in exams) {
      final dt = e.parsedDate;
      if (dt == null) continue;
      final d = DateTime(dt.year, dt.month, dt.day);
      if (d.isBefore(weekMonday) || d.isAfter(weekEnd)) continue;
      final k = _dayKeyForDate(d);
      if (k != null) {
        map.putIfAbsent(k, () => []).add(e);
      }
    }
    return map;
  }

  /// Filters classes that genuinely occur on each exact calendar date of the displayed week.
  Map<String, List<ScheduleRow>> _groupClassesForWeek({
    required ScheduleWeek? currentWeek,
    required (DateTime, DateTime)? parsedRange,
    required DateTime baseMonday,
    required Map<String, DateTime> dayDates,
    required bool hasMultipleDatedWeeks,
  }) {
    final map = <String, List<ScheduleRow>>{};
    if (weeks.isEmpty) return map;

    final weekEnd = baseMonday.add(const Duration(days: 6));
    ScheduleWeek? matchedWeek;
    for (final w in weeks) {
      final r = w.dateRange;
      if (r != null && !weekEnd.isBefore(r.$1) && !baseMonday.isAfter(r.$2)) {
        matchedWeek = w;
        break;
      }
    }

    final effectiveWeek = hasMultipleDatedWeeks
        ? currentWeek
        : (matchedWeek ?? currentWeek);
    final int? effectiveWeekNumber;
    if (hasMultipleDatedWeeks || matchedWeek != null) {
      effectiveWeekNumber = effectiveWeek?.weekNumber;
    } else if (currentWeek?.weekNumber != null) {
      effectiveWeekNumber = currentWeek!.weekNumber! + calendarWeekOffset;
    } else {
      effectiveWeekNumber = null;
    }

    final sourceRows = hasMultipleDatedWeeks
        ? (currentWeek?.rows ?? const <ScheduleRow>[])
        : (matchedWeek != null
            ? matchedWeek.rows
            : weeks.expand((w) => w.rows).toList());

    for (final key in _weekdayKeys) {
      final targetDate = dayDates[key]!;
      for (final row in sourceRows) {
        if (row.hasExplicitDateConstraint) {
          if (row.occursOnDate(targetDate, weekNumber: effectiveWeekNumber)) {
            map.putIfAbsent(key, () => []).add(row);
          }
        } else if (matchedWeek != null || hasMultipleDatedWeeks) {
          final range = effectiveWeek?.dateRange;
          if (range == null ||
              (!targetDate.isBefore(range.$1) && !targetDate.isAfter(range.$2))) {
            if (row.normalizedDayKey == key) {
              map.putIfAbsent(key, () => []).add(row);
            }
          }
        } else if (calendarWeekOffset == 0 && row.normalizedDayKey == key) {
          map.putIfAbsent(key, () => []).add(row);
        }
      }
    }
    return map;
  }

  @override
  Widget build(BuildContext context) {
    final safeWeekIdx =
        weeks.isEmpty ? 0 : selectedWeekIndex.clamp(0, weeks.length - 1);
    final currentWeek = weeks.isNotEmpty ? weeks[safeWeekIdx] : null;
    final parsedRange = currentWeek?.dateRange;
    final hasMultipleDatedWeeks =
        weeks.length > 1 && weeks.any((w) => w.dateRange != null);

    final baseMonday = hasMultipleDatedWeeks && parsedRange != null
        ? ScheduleWeek.mondayOf(parsedRange.$1)
        : (parsedRange != null
            ? ScheduleWeek.mondayOf(parsedRange.$1)
                .add(Duration(days: calendarWeekOffset * 7))
            : ScheduleWeek.mondayOf(DateTime.now())
                .add(Duration(days: calendarWeekOffset * 7)));
    final weekSunday = baseMonday.add(const Duration(days: 6));
    final fmt = DateFormat('dd/MM');
    final weekDateSubtitle =
        '${fmt.format(baseMonday)} – ${fmt.format(weekSunday)}';

    final dayDates = <String, DateTime>{
      for (var i = 0; i < _weekdayKeys.length; i++)
        _weekdayKeys[i]: baseMonday.add(Duration(days: i)),
    };

    final classDayMap = _groupClassesForWeek(
      currentWeek: currentWeek,
      parsedRange: parsedRange,
      baseMonday: baseMonday,
      dayDates: dayDates,
      hasMultipleDatedWeeks: hasMultipleDatedWeeks,
    );
    final examDayMap = _groupExamsForWeek(baseMonday);

    final showDayKeys = selectedDayFilter == 'ALL'
        ? <String>[
            for (final d in _weekdayKeys)
              if (classDayMap.containsKey(d) || examDayMap.containsKey(d)) d,
          ]
        : <String>[selectedDayFilter];

    final accents = [
      AttioColors.classBlue,
      AttioColors.purple,
      AttioColors.orange,
      AttioColors.teal,
    ];
    var colorIdx = 0;

    return ListView(
      padding: EdgeInsets.fromLTRB(
        18,
        MediaQuery.of(context).padding.top + 20,
        18,
        118,
      ),
      children: [
        // Header
        Row(
          children: [
            Expanded(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(
                    'Lịch học',
                    style: TextStyle(
                      fontSize: 26,
                      fontWeight: FontWeight.w800,
                      color: colors.ink,
                    ),
                  ),
                  const SizedBox(height: 3),
                  Text(
                    syncTime.isNotEmpty
                        ? 'Học kỳ $selectedSemester · $syncTime'
                        : 'Học kỳ $selectedSemester',
                    style: TextStyle(fontSize: 13, color: colors.muted),
                  ),
                ],
              ),
            ),
            InkWell(
              borderRadius: BorderRadius.circular(18),
              onTap: onAddExam,
              child: Container(
                padding: const EdgeInsets.symmetric(
                  horizontal: 11,
                  vertical: 7,
                ),
                decoration: BoxDecoration(
                  color: colors.logoBg,
                  borderRadius: BorderRadius.circular(18),
                ),
                child: Row(
                  mainAxisSize: MainAxisSize.min,
                  children: [
                    Icon(Icons.add_rounded, size: 15, color: colors.logoInk),
                    const SizedBox(width: 3),
                    Text(
                      'Thêm lịch thi',
                      style: TextStyle(
                        fontSize: 11.5,
                        fontWeight: FontWeight.w700,
                        color: colors.logoInk,
                      ),
                    ),
                  ],
                ),
              ),
            ),
            const SizedBox(width: 6),
            InkWell(
              borderRadius: BorderRadius.circular(18),
              onTap: isSyncing ? null : onSync,
              child: Container(
                padding: const EdgeInsets.symmetric(
                  horizontal: 12,
                  vertical: 7,
                ),
                decoration: BoxDecoration(
                  color: colors.surface,
                  borderRadius: BorderRadius.circular(18),
                  border: Border.all(color: colors.border),
                ),
                child: Text(
                  isSyncing ? 'Đang tải...' : 'Đồng bộ',
                  style: TextStyle(
                    fontSize: 12,
                    fontWeight: FontWeight.w700,
                    color: colors.ink,
                  ),
                ),
              ),
            ),
          ],
        ),
        const SizedBox(height: 12),

        // Week selector bar (always visible with real calendar dates)
        AttioCard(
          colors: colors,
          radius: 14,
          padding: const EdgeInsets.symmetric(horizontal: 6, vertical: 4),
          child: Row(
            children: [
              IconButton(
                onPressed: hasMultipleDatedWeeks
                    ? (safeWeekIdx > 0
                        ? () => onWeekChanged(safeWeekIdx - 1)
                        : null)
                    : () => onCalendarWeekOffsetChanged(calendarWeekOffset - 1),
                icon: Icon(
                  Icons.chevron_left_rounded,
                  color: (!hasMultipleDatedWeeks || safeWeekIdx > 0)
                      ? colors.ink
                      : colors.subtle,
                ),
              ),
              Expanded(
                child: InkWell(
                  borderRadius: BorderRadius.circular(10),
                  onTap: hasMultipleDatedWeeks
                      ? () async {
                          final picked = await showDialog<int>(
                            context: context,
                            builder: (ctx) => SimpleDialog(
                              backgroundColor: colors.surfaceElevated,
                              title: Text(
                                'Chọn tuần',
                                style: TextStyle(color: colors.ink),
                              ),
                              children: List.generate(
                                weeks.length,
                                (i) => SimpleDialogOption(
                                  onPressed: () => Navigator.of(ctx).pop(i),
                                  child: Text(
                                    weeks[i].title,
                                    style: TextStyle(
                                      fontWeight: i == safeWeekIdx
                                          ? FontWeight.w700
                                          : FontWeight.w400,
                                      color: i == safeWeekIdx
                                          ? AttioColors.blue
                                          : colors.ink,
                                    ),
                                  ),
                                ),
                              ),
                            ),
                          );
                          if (picked != null) onWeekChanged(picked);
                        }
                      : () => onCalendarWeekOffsetChanged(0),
                  child: Padding(
                    padding: const EdgeInsets.symmetric(vertical: 6),
                    child: Column(
                      mainAxisSize: MainAxisSize.min,
                      children: [
                        Row(
                          mainAxisAlignment: MainAxisAlignment.center,
                          children: [
                            Flexible(
                              child: Text(
                                parsedRange != null && currentWeek != null
                                    ? currentWeek.title
                                    : (calendarWeekOffset == 0
                                        ? 'Tuần hiện tại ($weekDateSubtitle)'
                                        : 'Tuần ($weekDateSubtitle)'),
                                maxLines: 1,
                                overflow: TextOverflow.ellipsis,
                                style: TextStyle(
                                  fontSize: 13.5,
                                  fontWeight: FontWeight.w700,
                                  color: colors.ink,
                                ),
                              ),
                            ),
                            if (hasMultipleDatedWeeks) ...[
                              const SizedBox(width: 4),
                              Icon(
                                Icons.arrow_drop_down_rounded,
                                size: 18,
                                color: colors.muted,
                              ),
                            ],
                          ],
                        ),
                        if (parsedRange != null)
                          Text(
                            weekDateSubtitle,
                            style: TextStyle(
                              fontSize: 11,
                              color: colors.muted,
                            ),
                          ),
                      ],
                    ),
                  ),
                ),
              ),
              IconButton(
                onPressed: hasMultipleDatedWeeks
                    ? (safeWeekIdx < weeks.length - 1
                        ? () => onWeekChanged(safeWeekIdx + 1)
                        : null)
                    : () => onCalendarWeekOffsetChanged(calendarWeekOffset + 1),
                icon: Icon(
                  Icons.chevron_right_rounded,
                  color: (!hasMultipleDatedWeeks ||
                          safeWeekIdx < weeks.length - 1)
                      ? colors.ink
                      : colors.subtle,
                ),
              ),
            ],
          ),
        ),
        const SizedBox(height: 10),

        // Legend (clean solid swatches — no small indicator dots on day pills!)
        Padding(
          padding: const EdgeInsets.only(left: 2, bottom: 8),
          child: Row(
            children: [
              _legendSwatch(AttioColors.classBlue, 'Lịch học'),
              const SizedBox(width: 14),
              _legendSwatch(AttioColors.examRed, 'Lịch thi'),
              const SizedBox(width: 14),
              _splitLegendSwatch('Học & Thi'),
            ],
          ),
        ),

        // T2 -> CN bar with dd/MM below each weekday
        SingleChildScrollView(
          scrollDirection: Axis.horizontal,
          child: Row(
            children: _dayItems.map((entry) {
              final key = entry.$1;
              final label = entry.$2;
              final isAll = key == 'ALL';
              final selected = selectedDayFilter == key;
              final hasClass = !isAll && classDayMap.containsKey(key);
              final hasExam = !isAll && examDayMap.containsKey(key);
              final dt = dayDates[key];
              final dateLabel = dt != null ? fmt.format(dt) : null;

              return Padding(
                padding: const EdgeInsets.only(right: 7),
                child: _DayPill(
                  label: label,
                  dateLabel: dateLabel,
                  isAll: isAll,
                  hasClass: hasClass,
                  hasExam: hasExam,
                  selected: selected,
                  colors: colors,
                  onTap: () => onDayFilterChanged(key),
                ),
              );
            }).toList(),
          ),
        ),
        const SizedBox(height: 10),

        // Empty state when neither schedule nor exams exist
        if (weeks.isEmpty && exams.isEmpty)
          AttioCard(
            colors: colors,
            padding: const EdgeInsets.symmetric(horizontal: 20, vertical: 32),
            child: Column(
              children: [
                Icon(
                  Icons.calendar_today_outlined,
                  size: 34,
                  color: colors.subtle,
                ),
                const SizedBox(height: 10),
                Text(
                  'Chưa có dữ liệu lịch học. Nhấn Đồng bộ để tải từ cổng trường UTEHY hoặc nhấn + Thêm lịch thi.',
                  textAlign: TextAlign.center,
                  style: TextStyle(fontSize: 14, color: colors.muted),
                ),
              ],
            ),
          )
        else ...[
          // Render selected day(s) classes & exams
          for (final dayKey in showDayKeys) ...[
            if ((classDayMap[dayKey]?.isNotEmpty ?? false) ||
                (examDayMap[dayKey]?.isNotEmpty ?? false)) ...[
              AttioSectionLabel(
                text: dayKey == 'CN'
                    ? 'Chủ nhật'
                    : (RegExp(r'^\d+$').hasMatch(dayKey)
                        ? 'Thứ $dayKey'
                        : dayKey),
                colors: colors,
                topPadding: 14,
              ),
              for (final row in classDayMap[dayKey] ?? const <ScheduleRow>[])
                Padding(
                  padding: const EdgeInsets.only(bottom: 10),
                  child: _ScheduleCard(
                    colors: colors,
                    accent: accents[colorIdx++ % accents.length],
                    topMeta: row.periods.isNotEmpty
                        ? 'Tiết ${row.periods}'
                        : 'Trong ngày',
                    title: row.displaySubjectName(subjectNameMap),
                    subtitle: [
                      if (row.effectiveCode.isNotEmpty &&
                          row.effectiveCode !=
                              row.displaySubjectName(subjectNameMap))
                        'Mã HP: ${row.effectiveCode}',
                      if (row.room.isNotEmpty) row.room,
                      if (row.lecturer.isNotEmpty) row.lecturer,
                    ].join(' · '),
                  ),
                ),
              for (final exam in examDayMap[dayKey] ?? const <ExamItem>[])
                Padding(
                  padding: const EdgeInsets.only(bottom: 10),
                  child: _ExamInlineCard(
                    colors: colors,
                    exam: exam,
                    onDelete: () => onDeleteExam(exam),
                  ),
                ),
            ],
          ],
          if (showDayKeys.every(
            (k) =>
                (classDayMap[k]?.isEmpty ?? true) &&
                (examDayMap[k]?.isEmpty ?? true),
          ))
            AttioCard(
              colors: colors,
              padding: const EdgeInsets.symmetric(horizontal: 20, vertical: 26),
              child: Column(
                children: [
                  Icon(
                    Icons.event_available_rounded,
                    size: 30,
                    color: colors.subtle,
                  ),
                  const SizedBox(height: 8),
                  Text(
                    selectedDayFilter == 'ALL'
                        ? 'Không có lịch học trong tuần này.'
                        : 'Không có lịch học trong ngày này',
                    textAlign: TextAlign.center,
                    style: TextStyle(
                      fontSize: 14,
                      fontWeight: FontWeight.w600,
                      color: colors.muted,
                    ),
                  ),
                ],
              ),
            ),
        ],
      ],
    );
  }

  Widget _legendSwatch(Color color, String label) => Row(
        mainAxisSize: MainAxisSize.min,
        children: [
          Container(
            width: 10,
            height: 10,
            decoration: BoxDecoration(
              color: color,
              borderRadius: BorderRadius.circular(3),
            ),
          ),
          const SizedBox(width: 5),
          Text(label, style: TextStyle(fontSize: 11.5, color: colors.muted)),
        ],
      );

  Widget _splitLegendSwatch(String label) => Row(
        mainAxisSize: MainAxisSize.min,
        children: [
          ClipRRect(
            borderRadius: BorderRadius.circular(3),
            child: const SizedBox(
              width: 12,
              height: 10,
              child: Row(
                children: [
                  Expanded(child: ColoredBox(color: AttioColors.classBlue)),
                  Expanded(child: ColoredBox(color: AttioColors.examRed)),
                ],
              ),
            ),
          ),
          const SizedBox(width: 5),
          Text(label, style: TextStyle(fontSize: 11.5, color: colors.muted)),
        ],
      );
}

class _DayPill extends StatelessWidget {
  const _DayPill({
    required this.label,
    this.dateLabel,
    required this.isAll,
    required this.hasClass,
    required this.hasExam,
    required this.selected,
    required this.colors,
    required this.onTap,
  });

  final String label;
  final String? dateLabel;
  final bool isAll;
  final bool hasClass;
  final bool hasExam;
  final bool selected;
  final AttioColors colors;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final borderStrokeColor = colors.isDark ? Colors.white : const Color(0xFF111114);
    final isSplit = !isAll && hasClass && hasExam;

    Color textColor;
    if (isAll) {
      textColor = selected ? colors.logoInk : colors.muted;
    } else if (hasClass || hasExam) {
      textColor = Colors.white;
    } else {
      textColor = colors.muted;
    }

    BoxDecoration decoration;
    if (isAll) {
      decoration = BoxDecoration(
        color: selected ? colors.logoBg : colors.surface,
        borderRadius: BorderRadius.circular(16),
        border: Border.all(
          color: selected ? Colors.transparent : colors.border,
          width: 1,
        ),
      );
    } else if (isSplit) {
      // Sharp 50/50 split: left half #2563EB, right half #DC2626
      decoration = BoxDecoration(
        gradient: const LinearGradient(
          begin: Alignment.centerLeft,
          end: Alignment.centerRight,
          stops: [0.5, 0.5],
          colors: [AttioColors.classBlue, AttioColors.examRed],
        ),
        borderRadius: BorderRadius.circular(16),
        border: selected
            ? Border.all(color: borderStrokeColor, width: 2)
            : null,
      );
    } else {
      final fill = hasClass
          ? AttioColors.classBlue
          : hasExam
              ? AttioColors.examRed
              : colors.surface;
      decoration = BoxDecoration(
        color: fill,
        borderRadius: BorderRadius.circular(16),
        border: Border.all(
          color: selected
              ? borderStrokeColor
              : (!hasClass && !hasExam ? colors.border : Colors.transparent),
          width: selected ? 2 : 1,
        ),
      );
    }

    return Material(
      color: Colors.transparent,
      child: InkWell(
        onTap: onTap,
        borderRadius: BorderRadius.circular(16),
        child: Container(
          padding: EdgeInsets.symmetric(
            horizontal: 13,
            vertical: dateLabel != null ? 6 : 11,
          ),
          decoration: decoration,
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              Text(
                label,
                style: TextStyle(
                  fontSize: 12.5,
                  fontWeight: (selected || hasClass || hasExam)
                      ? FontWeight.w700
                      : FontWeight.w500,
                  color: textColor,
                ),
              ),
              if (dateLabel != null) ...[
                const SizedBox(height: 1),
                Text(
                  dateLabel!,
                  style: TextStyle(
                    fontSize: 10,
                    fontWeight: FontWeight.w600,
                    color: (hasClass || hasExam)
                        ? Colors.white.withValues(alpha: 0.9)
                        : colors.subtle,
                  ),
                ),
              ],
            ],
          ),
        ),
      ),
    );
  }
}

class _ScheduleCard extends StatelessWidget {
  const _ScheduleCard({
    required this.colors,
    required this.accent,
    required this.topMeta,
    required this.title,
    required this.subtitle,
  });

  final AttioColors colors;
  final Color accent;
  final String topMeta;
  final String title;
  final String subtitle;

  @override
  Widget build(BuildContext context) {
    return AttioCard(
      colors: colors,
      padding: const EdgeInsets.fromLTRB(14, 14, 16, 14),
      child: IntrinsicHeight(
        child: Row(
          children: [
            Container(
              width: 3,
              decoration: BoxDecoration(
                color: accent,
                borderRadius: BorderRadius.circular(3),
              ),
            ),
            const SizedBox(width: 12),
            Expanded(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(
                    topMeta,
                    style: TextStyle(fontSize: 12.5, color: colors.muted),
                  ),
                  const SizedBox(height: 3),
                  Text(
                    title,
                    style: TextStyle(
                      fontSize: 15.5,
                      fontWeight: FontWeight.w700,
                      color: colors.ink,
                    ),
                  ),
                  if (subtitle.isNotEmpty) ...[
                    const SizedBox(height: 3),
                    Text(
                      subtitle,
                      style: TextStyle(fontSize: 12.5, color: colors.muted),
                    ),
                  ],
                ],
              ),
            ),
          ],
        ),
      ),
    );
  }
}

class _ExamInlineCard extends StatelessWidget {
  const _ExamInlineCard({
    required this.colors,
    required this.exam,
    required this.onDelete,
  });

  final AttioColors colors;
  final ExamItem exam;
  final VoidCallback onDelete;

  @override
  Widget build(BuildContext context) {
    final isMid = exam.examType.toLowerCase().contains('giữa');
    final barColor = isMid ? AttioColors.orange : AttioColors.examRed;
    final meta = [exam.examDate, exam.examTime, exam.examType]
        .where((s) => s.isNotEmpty)
        .join(' · ');

    return AttioCard(
      colors: colors,
      padding: const EdgeInsets.fromLTRB(14, 12, 8, 12),
      borderColor: barColor.withValues(alpha: 0.35),
      child: IntrinsicHeight(
        child: Row(
          children: [
            Container(
              width: 3,
              decoration: BoxDecoration(
                color: barColor,
                borderRadius: BorderRadius.circular(3),
              ),
            ),
            const SizedBox(width: 12),
            Expanded(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Row(
                    children: [
                      Container(
                        padding: const EdgeInsets.symmetric(
                          horizontal: 6,
                          vertical: 2,
                        ),
                        margin: const EdgeInsets.only(right: 6),
                        decoration: BoxDecoration(
                          color: barColor,
                          borderRadius: BorderRadius.circular(6),
                        ),
                        child: const Text(
                          'THI',
                          style: TextStyle(
                            fontSize: 9.5,
                            fontWeight: FontWeight.w800,
                            color: Colors.white,
                          ),
                        ),
                      ),
                      Expanded(
                        child: Text(
                          meta,
                          maxLines: 1,
                          overflow: TextOverflow.ellipsis,
                          style: TextStyle(fontSize: 12, color: colors.muted),
                        ),
                      ),
                    ],
                  ),
                  const SizedBox(height: 3),
                  Text(
                    exam.subjectName,
                    style: TextStyle(
                      fontSize: 15,
                      fontWeight: FontWeight.w700,
                      color: colors.ink,
                    ),
                  ),
                  if (exam.room.isNotEmpty) ...[
                    const SizedBox(height: 2),
                    Text(
                      exam.room,
                      style: TextStyle(fontSize: 12.5, color: colors.muted),
                    ),
                  ],
                ],
              ),
            ),
            IconButton(
              onPressed: onDelete,
              icon: Icon(
                Icons.delete_outline_rounded,
                size: 19,
                color: colors.subtle,
              ),
              tooltip: 'Xóa lịch thi',
            ),
          ],
        ),
      ),
    );
  }
}

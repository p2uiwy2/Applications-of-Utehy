import 'package:material_ui/material_ui.dart';
import '../models/models.dart';
import '../theme/attio_theme.dart';

class SubPageHeader extends StatelessWidget {
  const SubPageHeader({
    super.key,
    required this.colors,
    required this.title,
    required this.subtitle,
    required this.isSyncing,
    required this.onBack,
    required this.onSync,
    this.primaryActionLabel,
    this.onPrimaryAction,
  });

  final AttioColors colors;
  final String title;
  final String subtitle;
  final bool isSyncing;
  final VoidCallback onBack;
  final VoidCallback onSync;
  final String? primaryActionLabel;
  final VoidCallback? onPrimaryAction;

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: EdgeInsets.fromLTRB(
        8,
        MediaQuery.of(context).padding.top + 8,
        16,
        10,
      ),
      color: colors.bg,
      child: Row(
        children: [
          IconButton(
            onPressed: onBack,
            icon: Icon(Icons.chevron_left_rounded, size: 28, color: colors.ink),
          ),
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(
                  title,
                  maxLines: 1,
                  overflow: TextOverflow.ellipsis,
                  style: TextStyle(
                    fontSize: 19.5,
                    fontWeight: FontWeight.w800,
                    color: colors.ink,
                  ),
                ),
                Text(
                  subtitle,
                  style: TextStyle(fontSize: 11.5, color: colors.muted),
                ),
              ],
            ),
          ),
          if (primaryActionLabel != null && onPrimaryAction != null) ...[
            InkWell(
              borderRadius: BorderRadius.circular(18),
              onTap: onPrimaryAction,
              child: Container(
                padding: const EdgeInsets.symmetric(
                  horizontal: 11,
                  vertical: 7,
                ),
                decoration: BoxDecoration(
                  color: colors.logoBg,
                  borderRadius: BorderRadius.circular(18),
                ),
                child: Text(
                  primaryActionLabel!,
                  style: TextStyle(
                    fontSize: 12,
                    fontWeight: FontWeight.w700,
                    color: colors.logoInk,
                  ),
                ),
              ),
            ),
            const SizedBox(width: 7),
          ],
          InkWell(
            borderRadius: BorderRadius.circular(18),
            onTap: isSyncing ? null : onSync,
            child: Container(
              padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 7),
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
    );
  }
}

class ExamsSubPage extends StatelessWidget {
  const ExamsSubPage({
    super.key,
    required this.colors,
    required this.syncTime,
    required this.exams,
    required this.isSyncing,
    required this.onBack,
    required this.onSync,
    required this.onAddExam,
    required this.onDeleteExam,
  });

  final AttioColors colors;
  final String syncTime;
  final List<ExamItem> exams;
  final bool isSyncing;
  final VoidCallback onBack;
  final VoidCallback onSync;
  final VoidCallback onAddExam;
  final ValueChanged<ExamItem> onDeleteExam;

  @override
  Widget build(BuildContext context) {
    final now = DateTime.now();
    final upcoming = exams.where((e) => !e.isPast(now)).toList()
      ..sort((a, b) {
        final da = a.parsedDate;
        final db = b.parsedDate;
        if (da == null && db == null) return 0;
        if (da == null) return 1;
        if (db == null) return -1;
        return da.compareTo(db);
      });
    final past = exams.where((e) => e.isPast(now)).toList()
      ..sort((a, b) {
        final da = a.parsedDate;
        final db = b.parsedDate;
        if (da == null && db == null) return 0;
        if (da == null) return 1;
        if (db == null) return -1;
        return db.compareTo(da);
      });

    Widget buildExamCard(ExamItem exam, {bool isPastItem = false}) {
      final isMid = exam.examType.toLowerCase().contains('giữa');
      final barColor = isPastItem
          ? colors.subtle
          : (isMid ? AttioColors.orange : AttioColors.examRed);
      final topMeta = [exam.examDate, exam.examTime, exam.examType]
          .where((s) => s.isNotEmpty)
          .join(' · ');

      return Padding(
        padding: const EdgeInsets.only(bottom: 10),
        child: AttioCard(
          colors: colors,
          padding: const EdgeInsets.fromLTRB(14, 14, 8, 14),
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
                          Expanded(
                            child: Text(
                              topMeta,
                              style: TextStyle(
                                fontSize: 12,
                                color: colors.muted,
                              ),
                            ),
                          ),
                          if (exam.isManual)
                            Container(
                              padding: const EdgeInsets.symmetric(
                                horizontal: 6,
                                vertical: 2,
                              ),
                              decoration: BoxDecoration(
                                color: colors.pillBg,
                                borderRadius: BorderRadius.circular(6),
                              ),
                              child: Text(
                                'Tự thêm',
                                style: TextStyle(
                                  fontSize: 10,
                                  fontWeight: FontWeight.w600,
                                  color: colors.muted,
                                ),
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
                          color: isPastItem ? colors.muted : colors.ink,
                        ),
                      ),
                      if (exam.room.isNotEmpty) ...[
                        const SizedBox(height: 2),
                        Text(
                          exam.room,
                          style: TextStyle(
                            fontSize: 12.5,
                            color: colors.muted,
                          ),
                        ),
                      ],
                    ],
                  ),
                ),
                IconButton(
                  onPressed: () => onDeleteExam(exam),
                  icon: Icon(
                    Icons.delete_outline_rounded,
                    size: 20,
                    color: colors.subtle,
                  ),
                  tooltip: 'Xóa lịch thi',
                ),
              ],
            ),
          ),
        ),
      );
    }

    return Column(
      children: [
        SubPageHeader(
          colors: colors,
          title: 'Lịch thi sắp tới',
          subtitle: isSyncing
              ? 'Đang đồng bộ...'
              : (syncTime.isEmpty
                  ? 'Chưa đồng bộ cổng trường'
                  : 'Cập nhật: $syncTime'),
          isSyncing: isSyncing,
          onBack: onBack,
          onSync: onSync,
          primaryActionLabel: '+ Thêm lịch thi',
          onPrimaryAction: onAddExam,
        ),
        Expanded(
          child: ListView(
            padding: const EdgeInsets.fromLTRB(18, 6, 18, 118),
            children: [
              if (upcoming.isEmpty)
                AttioCard(
                  colors: colors,
                  padding: const EdgeInsets.symmetric(
                    horizontal: 20,
                    vertical: 32,
                  ),
                  child: Column(
                    children: [
                      Icon(
                        Icons.calendar_today_outlined,
                        size: 34,
                        color: colors.subtle,
                      ),
                      const SizedBox(height: 10),
                      Text(
                        past.isNotEmpty
                            ? 'Không có lịch thi sắp tới.\nCác môn đã thi được thu gọn ở mục bên dưới.'
                            : 'Chưa có lịch thi nào.\nNhấn "+ Thêm lịch thi" hoặc "Đồng bộ" ở góc trên.',
                        textAlign: TextAlign.center,
                        style: TextStyle(fontSize: 14, color: colors.muted),
                      ),
                    ],
                  ),
                )
              else
                ...upcoming.map((exam) => buildExamCard(exam)),
              if (past.isNotEmpty) ...[
                const SizedBox(height: 8),
                Theme(
                  data: Theme.of(context)
                      .copyWith(dividerColor: Colors.transparent),
                  child: ExpansionTile(
                    tilePadding: const EdgeInsets.symmetric(horizontal: 4),
                    childrenPadding: const EdgeInsets.only(top: 6),
                    initiallyExpanded: false,
                    title: Text(
                      'Đã thi (${past.length})',
                      style: TextStyle(
                        fontSize: 13.5,
                        fontWeight: FontWeight.w700,
                        color: colors.muted,
                      ),
                    ),
                    iconColor: colors.muted,
                    collapsedIconColor: colors.muted,
                    children: past
                        .map((exam) => buildExamCard(exam, isPastItem: true))
                        .toList(),
                  ),
                ),
              ],
            ],
          ),
        ),
      ],
    );
  }
}

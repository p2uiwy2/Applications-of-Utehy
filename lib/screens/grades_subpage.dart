import 'package:material_ui/material_ui.dart';
import '../models/models.dart';
import '../services/utehy_portal_service.dart';
import '../theme/attio_theme.dart';
import 'exams_subpage.dart';

class GradesSubPage extends StatelessWidget {
  const GradesSubPage({
    super.key,
    required this.colors,
    required this.syncTime,
    required this.gradeData,
    required this.isSyncing,
    required this.onBack,
    required this.onSync,
    required this.onChangePin,
    required this.onOpenEvaluation,
  });

  final AttioColors colors;
  final String syncTime;
  final GradeData gradeData;
  final bool isSyncing;
  final VoidCallback onBack;
  final VoidCallback onSync;
  final VoidCallback onChangePin;
  final ValueChanged<String> onOpenEvaluation;

  double _computeWeightedAverage(List<GradeItem> items) {
    var weighted = 0.0;
    var totalTc = 0.0;
    for (final item in items) {
      final m = item.subjectName.toLowerCase();
      if (m.contains('thể chất') ||
          m.contains('quốc phòng') ||
          m.contains('gdqp') ||
          m.contains('gdtc') ||
          m.contains('thể lực') ||
          m.contains('tiếng anh tăng cường') ||
          m.contains('tiếng anh đầu vào')) {
        continue;
      }
      final tc = double.tryParse(item.credits.replaceAll(',', '.')) ?? 0.0;
      final score = double.tryParse(item.finalScore.replaceAll(',', '.'));
      if (score != null && tc > 0) {
        weighted += score * tc;
        totalTc += tc;
      }
    }
    return totalTc > 0 ? weighted / totalTc : 0.0;
  }

  ({int counted, double totalTc}) _computeCountAndCredits(
    List<GradeItem> items,
  ) {
    var counted = 0;
    var totalTc = 0.0;
    for (final item in items) {
      final m = item.subjectName.toLowerCase();
      if (m.contains('thể chất') ||
          m.contains('quốc phòng') ||
          m.contains('gdqp') ||
          m.contains('gdtc') ||
          m.contains('thể lực') ||
          m.contains('tiếng anh tăng cường') ||
          m.contains('tiếng anh đầu vào')) {
        continue;
      }
      final tc = double.tryParse(item.credits.replaceAll(',', '.')) ?? 0.0;
      final score = double.tryParse(item.finalScore.replaceAll(',', '.'));
      if (score != null && tc > 0) {
        totalTc += tc;
        counted++;
      }
    }
    return (counted: counted, totalTc: totalTc);
  }

  @override
  Widget build(BuildContext context) {
    final items = gradeData.items;
    final summary = gradeData.summary;
    final lockedItems = items.where((e) => e.requiresEvaluation).toList();
    final avgStats = _computeCountAndCredits(items);
    final calcAvg = avgStats.totalTc > 0
        ? _computeWeightedAverage(items).toStringAsFixed(2)
        : '-';

    return Column(
      children: [
        SubPageHeader(
          colors: colors,
          title: 'Môn học & Điểm',
          subtitle: isSyncing
              ? 'Đang đồng bộ...'
              : (syncTime.isEmpty ? 'Chưa đồng bộ' : 'Cập nhật: $syncTime'),
          isSyncing: isSyncing,
          onBack: onBack,
          onSync: onSync,
        ),
        Expanded(
          child: ListView(
            padding: const EdgeInsets.fromLTRB(18, 6, 18, 118),
            children: [
              if (gradeData.isEmpty)
                Padding(
                  padding: const EdgeInsets.symmetric(
                    horizontal: 16,
                    vertical: 40,
                  ),
                  child: Text(
                    'Chưa có dữ liệu điểm. Nhấn Đồng bộ ở góc trên để tải bảng điểm từ cổng trường UTEHY.',
                    textAlign: TextAlign.center,
                    style: TextStyle(fontSize: 14, color: colors.muted),
                  ),
                )
              else ...[
                // Evaluation / Survey reminder banner with direct "Đánh giá ngay" button
                if (lockedItems.isNotEmpty)
                  Padding(
                    padding: const EdgeInsets.only(bottom: 12),
                    child: AttioCard(
                      colors: colors,
                      radius: 14,
                      fillColor: colors.softOrange,
                      borderColor: AttioColors.orange,
                      padding: const EdgeInsets.all(14),
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.stretch,
                        children: [
                          Row(
                            children: [
                              const Icon(
                                Icons.warning_amber_rounded,
                                size: 20,
                                color: AttioColors.orange,
                              ),
                              const SizedBox(width: 8),
                              Expanded(
                                child: Text(
                                  'Bạn có ${lockedItems.length} môn cần đánh giá học phần / khảo sát để xem điểm.',
                                  style: const TextStyle(
                                    fontSize: 13,
                                    fontWeight: FontWeight.w700,
                                    color: AttioColors.orange,
                                  ),
                                ),
                              ),
                            ],
                          ),
                          const SizedBox(height: 10),
                          ElevatedButton.icon(
                            onPressed: () {
                              final url =
                                  lockedItems.first.evaluationUrl.isNotEmpty
                                      ? lockedItems.first.evaluationUrl
                                      : UtehyPortalService.gradesUrl;
                              onOpenEvaluation(url);
                            },
                            icon: const Icon(Icons.open_in_browser_rounded,
                                size: 17),
                            label: const Text(
                              'Đánh giá ngay',
                              style: TextStyle(
                                fontSize: 13,
                                fontWeight: FontWeight.w700,
                              ),
                            ),
                            style: ElevatedButton.styleFrom(
                              backgroundColor: AttioColors.examRed,
                              foregroundColor: Colors.white,
                              elevation: 0,
                              padding: const EdgeInsets.symmetric(vertical: 10),
                              shape: RoundedRectangleBorder(
                                borderRadius: BorderRadius.circular(10),
                              ),
                            ),
                          ),
                        ],
                      ),
                    ),
                  ),

                // Summary card
                AttioCard(
                  colors: colors,
                  padding: const EdgeInsets.all(16),
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Row(
                        children: [
                          Expanded(
                            child: Text(
                              'Tổng quan học tập',
                              style: TextStyle(
                                fontSize: 15,
                                fontWeight: FontWeight.w700,
                                color: colors.ink,
                              ),
                            ),
                          ),
                          InkWell(
                            borderRadius: BorderRadius.circular(12),
                            onTap: onChangePin,
                            child: Container(
                              padding: const EdgeInsets.symmetric(
                                horizontal: 10,
                                vertical: 4,
                              ),
                              decoration: BoxDecoration(
                                borderRadius: BorderRadius.circular(12),
                                border: Border.all(color: AttioColors.teal),
                              ),
                              child: const Text(
                                'Đổi PIN',
                                style: TextStyle(
                                  fontSize: 12,
                                  fontWeight: FontWeight.w700,
                                  color: AttioColors.teal,
                                ),
                              ),
                            ),
                          ),
                        ],
                      ),
                      const SizedBox(height: 8),
                      _sumLine('Mã sinh viên', summary.msv),
                      _sumLine('Xếp loại (Hệ 4)', summary.xl4),
                      _sumLine('TBC học tập (Hệ 4)', summary.tbcHt4),
                      _sumLine('TBC tích lũy (Hệ 4)', summary.tbcTl4),
                      _sumLine('Số tín chỉ tích lũy', summary.tcTl),
                      _sumLine('TBC tích lũy (Hệ 10)', summary.tbcTl10),
                    ],
                  ),
                ),
                const SizedBox(height: 12),

                // Computed average card
                Container(
                  padding: const EdgeInsets.symmetric(
                    horizontal: 16,
                    vertical: 12,
                  ),
                  decoration: BoxDecoration(
                    color: colors.softTeal,
                    borderRadius: BorderRadius.circular(14),
                  ),
                  child: Row(
                    children: [
                      Expanded(
                        child: Text(
                          'Tính TBC · ${avgStats.counted} môn (${avgStats.totalTc.toInt()} TC)',
                          style: const TextStyle(
                            fontSize: 13,
                            fontWeight: FontWeight.w700,
                            color: AttioColors.teal,
                          ),
                        ),
                      ),
                      Text(
                        'TB: $calcAvg',
                        style: const TextStyle(
                          fontSize: 14,
                          fontWeight: FontWeight.w800,
                          color: AttioColors.teal,
                        ),
                      ),
                    ],
                  ),
                ),
                const SizedBox(height: 12),

                // Subject grade cards
                ...items.map((item) {
                  final meta = [
                    if (item.credits.isNotEmpty) '${item.credits} TC',
                    if (item.examScore.isNotEmpty) 'Thi: ${item.examScore}',
                  ].join(' · ');

                  return Padding(
                    padding: const EdgeInsets.only(bottom: 8),
                    child: AttioCard(
                      colors: colors,
                      radius: 14,
                      padding: const EdgeInsets.all(14),
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.stretch,
                        children: [
                          Row(
                            children: [
                              Expanded(
                                child: Column(
                                  crossAxisAlignment: CrossAxisAlignment.start,
                                  children: [
                                    Text(
                                      item.subjectName,
                                      style: TextStyle(
                                        fontSize: 14,
                                        fontWeight: FontWeight.w700,
                                        color: colors.ink,
                                      ),
                                    ),
                                    if (meta.isNotEmpty) ...[
                                      const SizedBox(height: 2),
                                      Text(
                                        meta,
                                        style: TextStyle(
                                          fontSize: 12,
                                          color: colors.muted,
                                        ),
                                      ),
                                    ],
                                  ],
                                ),
                              ),
                              const SizedBox(width: 8),
                              Container(
                                padding: const EdgeInsets.symmetric(
                                  horizontal: 10,
                                  vertical: 5,
                                ),
                                decoration: BoxDecoration(
                                  color: item.requiresEvaluation
                                      ? AttioColors.orange
                                      : AttioColors.teal,
                                  borderRadius: BorderRadius.circular(10),
                                ),
                                child: Text(
                                  item.requiresEvaluation
                                      ? 'Cần đánh giá'
                                      : ([item.finalScore, item.letterGrade]
                                              .where((s) => s.isNotEmpty)
                                              .join(' ')
                                              .isEmpty
                                          ? '-'
                                          : [item.finalScore, item.letterGrade]
                                              .where((s) => s.isNotEmpty)
                                              .join(' ')),
                                  style: const TextStyle(
                                    fontSize: 12,
                                    fontWeight: FontWeight.w700,
                                    color: Colors.white,
                                  ),
                                ),
                              ),
                            ],
                          ),
                          if (item.requiresEvaluation) ...[
                            const SizedBox(height: 8),
                            ElevatedButton(
                              onPressed: () => onOpenEvaluation(
                                item.evaluationUrl.isNotEmpty
                                    ? item.evaluationUrl
                                    : UtehyPortalService.gradesUrl,
                              ),
                              style: ElevatedButton.styleFrom(
                                backgroundColor: AttioColors.examRed,
                                foregroundColor: Colors.white,
                                elevation: 0,
                                padding:
                                    const EdgeInsets.symmetric(vertical: 9),
                                shape: RoundedRectangleBorder(
                                  borderRadius: BorderRadius.circular(10),
                                ),
                              ),
                              child: const Text(
                                'Đánh giá ngay để mở khóa điểm',
                                style: TextStyle(
                                  fontSize: 12.5,
                                  fontWeight: FontWeight.w700,
                                ),
                              ),
                            ),
                          ],
                        ],
                      ),
                    ),
                  );
                }),
              ],
            ],
          ),
        ),
      ],
    );
  }

  Widget _sumLine(String label, String value) {
    if (value.isEmpty) return const SizedBox.shrink();
    return Padding(
      padding: const EdgeInsets.symmetric(vertical: 3),
      child: Row(
        children: [
          Expanded(
            child: Text(
              label,
              style: TextStyle(fontSize: 13, color: colors.muted),
            ),
          ),
          Text(
            value,
            style: TextStyle(
              fontSize: 13.5,
              fontWeight: FontWeight.w700,
              color: colors.ink,
            ),
          ),
        ],
      ),
    );
  }
}

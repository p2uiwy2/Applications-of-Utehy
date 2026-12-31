import 'package:material_ui/material_ui.dart';
import '../models/models.dart';
import '../theme/attio_theme.dart';

class HomeTab extends StatelessWidget {
  const HomeTab({
    super.key,
    required this.colors,
    required this.selectedSemester,
    required this.firstSyncedSubject,
    required this.visibleExamCount,
    required this.studentDisplayName,
    required this.avatarPath,
    required this.allItems,
    required this.pinnedIds,
    required this.hiddenIds,
    required this.onBrandTap,
    required this.onThemeToggle,
    required this.onSemesterTap,
    required this.onAvatarTap,
    required this.onOpenPage,
    required this.onOpenItem,
    required this.onItemLongPress,
  });

  final AttioColors colors;
  final String selectedSemester;
  final String? firstSyncedSubject;
  final int visibleExamCount;
  final String studentDisplayName;
  final String avatarPath;
  final List<HomeItemDef> allItems;
  final Set<String> pinnedIds;
  final Set<String> hiddenIds;
  final VoidCallback onBrandTap;
  final VoidCallback onThemeToggle;
  final VoidCallback onSemesterTap;
  final VoidCallback onAvatarTap;
  final ValueChanged<int> onOpenPage;
  final ValueChanged<String> onOpenItem;
  final ValueChanged<HomeItemDef> onItemLongPress;

  @override
  Widget build(BuildContext context) {
    final visible = allItems.where((it) => !hiddenIds.contains(it.id)).toList();
    final pinnedList = visible.where((it) => pinnedIds.contains(it.id)).toList();
    final categoryList =
        visible.where((it) => !pinnedIds.contains(it.id)).toList();

    return ListView(
      padding: EdgeInsets.fromLTRB(
        18,
        MediaQuery.of(context).padding.top + 12,
        18,
        118,
      ),
      children: [
        // Header
        Padding(
          padding: const EdgeInsets.symmetric(vertical: 6),
          child: Row(
            children: [
              Expanded(
                child: InkWell(
                  onTap: onBrandTap,
                  borderRadius: BorderRadius.circular(12),
                  child: Padding(
                    padding: const EdgeInsets.symmetric(vertical: 2),
                    child: Row(
                      mainAxisSize: MainAxisSize.min,
                      children: [
                        Container(
                          width: 32,
                          height: 32,
                          decoration: BoxDecoration(
                            color: colors.logoBg,
                            borderRadius: BorderRadius.circular(9),
                          ),
                          alignment: Alignment.center,
                          child: Text(
                            'U',
                            style: TextStyle(
                              fontSize: 17,
                              fontWeight: FontWeight.w800,
                              color: colors.logoInk,
                            ),
                          ),
                        ),
                        const SizedBox(width: 10),
                        Text(
                          'UTEHY',
                          style: TextStyle(
                            fontSize: 21,
                            fontWeight: FontWeight.w800,
                            letterSpacing: -0.4,
                            color: colors.ink,
                          ),
                        ),
                        const SizedBox(width: 3),
                        Icon(
                          Icons.unfold_more_rounded,
                          size: 18,
                          color: colors.muted,
                        ),
                      ],
                    ),
                  ),
                ),
              ),
              InkWell(
                onTap: onThemeToggle,
                customBorder: const CircleBorder(),
                child: AnimatedContainer(
                  duration: const Duration(milliseconds: 350),
                  curve: Curves.easeInOutCubic,
                  width: 34,
                  height: 34,
                  decoration: BoxDecoration(
                    color: colors.surface,
                    shape: BoxShape.circle,
                    border: Border.all(color: colors.border),
                  ),
                  alignment: Alignment.center,
                  child: AnimatedSwitcher(
                    duration: const Duration(milliseconds: 380),
                    switchInCurve: Curves.easeOutBack,
                    switchOutCurve: Curves.easeIn,
                    transitionBuilder: (child, anim) => RotationTransition(
                      turns: Tween<double>(begin: 0.75, end: 1.0).animate(anim),
                      child: ScaleTransition(scale: anim, child: child),
                    ),
                    child: Icon(
                      colors.isDark
                          ? Icons.light_mode_rounded
                          : Icons.dark_mode_rounded,
                      key: ValueKey<bool>(colors.isDark),
                      size: 16,
                      color: colors.ink,
                    ),
                  ),
                ),
              ),
              const SizedBox(width: 8),
              InkWell(
                onTap: onSemesterTap,
                borderRadius: BorderRadius.circular(18),
                child: Container(
                  padding: const EdgeInsets.symmetric(
                    horizontal: 11,
                    vertical: 7,
                  ),
                  decoration: BoxDecoration(
                    color: colors.surface,
                    borderRadius: BorderRadius.circular(18),
                    border: Border.all(color: colors.border),
                  ),
                  child: Text(
                    selectedSemester,
                    style: TextStyle(
                      fontSize: 12,
                      fontWeight: FontWeight.w700,
                      color: colors.muted,
                    ),
                  ),
                ),
              ),
              const SizedBox(width: 8),
              ProfileAvatar(
                colors: colors,
                avatarPath: avatarPath,
                displayName: studentDisplayName,
                size: 34,
                onTap: onAvatarTap,
              ),
            ],
          ),
        ),

        // Gần đây (horizontal quick cards)
        AttioSectionLabel(text: 'Gần đây', colors: colors),
        SizedBox(
          height: 118,
          child: ListView(
            scrollDirection: Axis.horizontal,
            children: [
              _recentCard(
                title: 'Đề ôn thi',
                subtitle: 'Học tập AI · $selectedSemester',
                icon: Icons.auto_awesome_rounded,
                iconBg: colors.softPurple,
                iconColor: AttioColors.purple,
                onTap: () => onOpenPage(3),
              ),
              const SizedBox(width: 10),
              _recentCard(
                title: firstSyncedSubject ?? 'Lịch học hôm nay',
                subtitle: firstSyncedSubject != null
                    ? 'Môn học đã đồng bộ'
                    : 'Chưa đồng bộ',
                icon: Icons.pie_chart_outline_rounded,
                iconBg: colors.softNeutral,
                iconColor: colors.ink,
                onTap: () => onOpenPage(2),
              ),
              const SizedBox(width: 10),
              _recentCard(
                title: 'Lịch thi sắp tới',
                subtitle: '$visibleExamCount bài thi',
                icon: Icons.calendar_month_rounded,
                iconBg: colors.softOrange,
                iconColor: AttioColors.orange,
                onTap: () => onOpenPage(4),
              ),
            ],
          ),
        ),

        // Yêu thích (pinned items)
        if (pinnedList.isNotEmpty) ...[
          AttioSectionLabel(text: 'Yêu thích', colors: colors),
          _buildGroupCard(pinnedList),
        ],

        // Danh mục
        AttioSectionLabel(text: 'Danh mục', colors: colors),
        if (categoryList.isEmpty)
          Padding(
            padding: const EdgeInsets.symmetric(horizontal: 4, vertical: 8),
            child: Text(
              'Các mục đã được ghim hoặc ẩn. Nhấn giữ thẻ để chỉnh sửa.',
              style: TextStyle(fontSize: 13, color: colors.muted),
            ),
          )
        else
          _buildGroupCard(categoryList),

        const SizedBox(height: 12),
        Padding(
          padding: const EdgeInsets.symmetric(horizontal: 4),
          child: Text(
            'Mẹo: Nhấn giữ bất kỳ mục nào để Ghim hoặc Ẩn khỏi Trang chủ.',
            style: TextStyle(fontSize: 11.5, color: colors.subtle),
          ),
        ),
      ],
    );
  }

  Widget _recentCard({
    required String title,
    required String subtitle,
    required IconData icon,
    required Color iconBg,
    required Color iconColor,
    required VoidCallback onTap,
  }) {
    return SizedBox(
      width: 164,
      child: Material(
        color: colors.surface,
        borderRadius: BorderRadius.circular(16),
        child: InkWell(
          onTap: onTap,
          borderRadius: BorderRadius.circular(16),
          child: Container(
            padding: const EdgeInsets.all(14),
            decoration: BoxDecoration(
              borderRadius: BorderRadius.circular(16),
              border: Border.all(color: colors.border),
            ),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              mainAxisAlignment: MainAxisAlignment.spaceBetween,
              children: [
                AttioSquircleIcon(
                  icon: icon,
                  bgColor: iconBg,
                  iconColor: iconColor,
                  size: 30,
                  iconSize: 16,
                  radius: 8,
                ),
                Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(
                      title,
                      maxLines: 1,
                      overflow: TextOverflow.ellipsis,
                      style: TextStyle(
                        fontSize: 14.5,
                        fontWeight: FontWeight.w700,
                        color: colors.ink,
                      ),
                    ),
                    const SizedBox(height: 2),
                    Text(
                      subtitle,
                      maxLines: 1,
                      overflow: TextOverflow.ellipsis,
                      style: TextStyle(fontSize: 12, color: colors.muted),
                    ),
                  ],
                ),
              ],
            ),
          ),
        ),
      ),
    );
  }

  Widget _buildGroupCard(List<HomeItemDef> items) {
    return AttioCard(
      colors: colors,
      child: Column(
        children: List.generate(items.length, (i) {
          final item = items[i];
          final trailing =
              item.id == 'personal_info' ? studentDisplayName : '';
          return Column(
            children: [
              if (i > 0) AttioHairlineDivider(colors: colors, indent: 56),
              InkWell(
                onTap: () => onOpenItem(item.id),
                onLongPress: () => onItemLongPress(item),
                child: Padding(
                  padding: const EdgeInsets.all(14),
                  child: Row(
                    children: [
                      AttioSquircleIcon(
                        icon: item.icon,
                        bgColor: item.iconBg,
                        size: 30,
                        iconSize: 16,
                        radius: 8,
                      ),
                      const SizedBox(width: 12),
                      Text(
                        item.title,
                        maxLines: 1,
                        style: TextStyle(
                          fontSize: 15,
                          fontWeight: trailing.isNotEmpty
                              ? FontWeight.w700
                              : FontWeight.w500,
                          color: colors.ink,
                        ),
                      ),
                      Expanded(
                        child: Padding(
                          padding: const EdgeInsets.symmetric(horizontal: 8),
                          child: Text(
                            trailing,
                            maxLines: 1,
                            overflow: TextOverflow.ellipsis,
                            textAlign: TextAlign.end,
                            style: TextStyle(
                              fontSize: 12.5,
                              color: colors.muted,
                            ),
                          ),
                        ),
                      ),
                      Icon(
                        Icons.chevron_right_rounded,
                        size: 18,
                        color: colors.subtle,
                      ),
                    ],
                  ),
                ),
              ),
            ],
          );
        }),
      ),
    );
  }
}

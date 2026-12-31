import 'package:material_ui/material_ui.dart';
import '../models/models.dart';
import '../theme/attio_theme.dart';

class NotificationsTab extends StatelessWidget {
  const NotificationsTab({
    super.key,
    required this.colors,
    required this.categories,
    required this.selectedCategoryIndex,
    required this.items,
    required this.isLoading,
    required this.errorMessage,
    required this.onSelectCategory,
    required this.onRefresh,
    required this.onOpenArticle,
  });

  final AttioColors colors;
  final List<(String, int)> categories;
  final int selectedCategoryIndex;
  final List<NewsItem> items;
  final bool isLoading;
  final String? errorMessage;
  final ValueChanged<int> onSelectCategory;
  final Future<void> Function() onRefresh;
  final ValueChanged<NewsItem> onOpenArticle;

  static const _palette = <(Color, IconData)>[
    (AttioColors.orange, Icons.calendar_month_rounded),
    (AttioColors.purple, Icons.auto_awesome_rounded),
    (AttioColors.blue, Icons.description_rounded),
    (AttioColors.sky, Icons.check_circle_rounded),
  ];

  @override
  Widget build(BuildContext context) {
    return RefreshIndicator(
      color: AttioColors.blue,
      onRefresh: onRefresh,
      child: ListView(
        physics: const AlwaysScrollableScrollPhysics(),
        padding: EdgeInsets.fromLTRB(
          18,
          MediaQuery.of(context).padding.top + 20,
          18,
          118,
        ),
        children: [
          Text(
            'Thông báo',
            style: TextStyle(
              fontSize: 26,
              fontWeight: FontWeight.w800,
              color: colors.ink,
            ),
          ),
          const SizedBox(height: 12),
          SingleChildScrollView(
            scrollDirection: Axis.horizontal,
            child: Row(
              children: List.generate(categories.length, (i) {
                final active = i == selectedCategoryIndex;
                return Padding(
                  padding: const EdgeInsets.only(right: 8),
                  child: InkWell(
                    borderRadius: BorderRadius.circular(18),
                    onTap: () => onSelectCategory(i),
                    child: Container(
                      padding: const EdgeInsets.symmetric(
                        horizontal: 14,
                        vertical: 7,
                      ),
                      decoration: BoxDecoration(
                        color: active ? colors.logoBg : colors.surface,
                        borderRadius: BorderRadius.circular(18),
                        border: Border.all(
                          color: active ? Colors.transparent : colors.border,
                        ),
                      ),
                      child: Text(
                        categories[i].$1,
                        style: TextStyle(
                          fontSize: 12.5,
                          fontWeight:
                              active ? FontWeight.w700 : FontWeight.w500,
                          color: active ? colors.logoInk : colors.muted,
                        ),
                      ),
                    ),
                  ),
                );
              }),
            ),
          ),
          AttioSectionLabel(text: 'Mới nhất', colors: colors),
          if (isLoading && items.isEmpty)
            AttioCard(
              colors: colors,
              padding: const EdgeInsets.symmetric(vertical: 34, horizontal: 20),
              child: Column(
                children: [
                  const SizedBox(
                    width: 24,
                    height: 24,
                    child: CircularProgressIndicator(
                      strokeWidth: 2.5,
                      color: AttioColors.blue,
                    ),
                  ),
                  const SizedBox(height: 12),
                  Text(
                    'Đang tải thông báo từ cổng trường...',
                    style: TextStyle(fontSize: 13.5, color: colors.muted),
                  ),
                ],
              ),
            )
          else if (items.isEmpty)
            AttioCard(
              colors: colors,
              padding: const EdgeInsets.symmetric(vertical: 30, horizontal: 20),
              child: Column(
                children: [
                  Icon(
                    Icons.notifications_none_rounded,
                    size: 32,
                    color: colors.subtle,
                  ),
                  const SizedBox(height: 10),
                  Text(
                    errorMessage ?? 'Chưa có thông báo mới từ cổng trường.',
                    textAlign: TextAlign.center,
                    style: TextStyle(fontSize: 14, color: colors.muted),
                  ),
                ],
              ),
            )
          else
            AttioCard(
              colors: colors,
              child: Column(
                children: List.generate(items.length, (i) {
                  final item = items[i];
                  final (bgCol, icon) = _palette[i % _palette.length];
                  return Column(
                    children: [
                      if (i > 0)
                        AttioHairlineDivider(colors: colors, indent: 56),
                      InkWell(
                        onTap: () => onOpenArticle(item),
                        child: Padding(
                          padding: const EdgeInsets.all(14),
                          child: Row(
                            crossAxisAlignment: CrossAxisAlignment.start,
                            children: [
                              Padding(
                                padding: const EdgeInsets.only(top: 2),
                                child: AttioSquircleIcon(
                                  icon: icon,
                                  bgColor: bgCol,
                                  size: 30,
                                  iconSize: 16,
                                  radius: 8,
                                ),
                              ),
                              const SizedBox(width: 12),
                              Expanded(
                                child: Column(
                                  crossAxisAlignment: CrossAxisAlignment.start,
                                  children: [
                                    Row(
                                      crossAxisAlignment:
                                          CrossAxisAlignment.start,
                                      children: [
                                        Expanded(
                                          child: Text(
                                            item.title,
                                            maxLines: 3,
                                            overflow: TextOverflow.ellipsis,
                                            style: TextStyle(
                                              fontSize: 14.5,
                                              fontWeight: FontWeight.w700,
                                              color: colors.ink,
                                            ),
                                          ),
                                        ),
                                        if (i < 2)
                                          Container(
                                            width: 7,
                                            height: 7,
                                            margin: const EdgeInsets.only(
                                              left: 8,
                                              top: 6,
                                            ),
                                            decoration: const BoxDecoration(
                                              color: AttioColors.blue,
                                              shape: BoxShape.circle,
                                            ),
                                          ),
                                      ],
                                    ),
                                    const SizedBox(height: 4),
                                    Text(
                                      item.date.isNotEmpty
                                          ? item.date
                                          : 'Phòng Đào tạo UTEHY',
                                      style: TextStyle(
                                        fontSize: 12,
                                        color: colors.subtle,
                                      ),
                                    ),
                                  ],
                                ),
                              ),
                            ],
                          ),
                        ),
                      ),
                    ],
                  );
                }),
              ),
            ),
        ],
      ),
    );
  }
}

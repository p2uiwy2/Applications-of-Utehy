import 'package:material_ui/material_ui.dart';
import '../models/models.dart';
import '../theme/attio_theme.dart';
import 'exams_subpage.dart';

/// Merged Personal Info screen combining:
/// - Hồ sơ sinh viên
/// - Thông tin cá nhân (with editable Chức vụ)
/// - Giảng viên & Lớp (grouped from actual synced schedule)
class ProfileSubPage extends StatelessWidget {
  const ProfileSubPage({
    super.key,
    required this.colors,
    required this.syncTime,
    required this.profile,
    required this.gradeSummary,
    required this.savedUsername,
    required this.avatarPath,
    required this.hiddenItemCount,
    required this.groupedTeachers,
    required this.isSyncing,
    required this.autoSyncEnabled,
    required this.lastSyncTimeText,
    required this.onBack,
    required this.onSync,
    required this.onAvatarTap,
    required this.onEditRole,
    required this.onLoginTap,
    required this.onRestoreHidden,
    required this.onToggleAutoSync,
    required this.onCheckUpdate,
  });

  final AttioColors colors;
  final String syncTime;
  final StudentProfile profile;
  final GradeSummary gradeSummary;
  final String savedUsername;
  final String avatarPath;
  final int hiddenItemCount;
  final List<TeacherGroup> groupedTeachers;
  final bool isSyncing;
  final bool autoSyncEnabled;
  final String lastSyncTimeText;
  final VoidCallback onBack;
  final VoidCallback onSync;
  final VoidCallback onAvatarTap;
  final VoidCallback onEditRole;
  final VoidCallback onLoginTap;
  final VoidCallback onRestoreHidden;
  final ValueChanged<bool> onToggleAutoSync;
  final VoidCallback onCheckUpdate;

  @override
  Widget build(BuildContext context) {
    final hoTen = profile.fullName.trim().isNotEmpty
        ? profile.fullName.trim()
        : 'Chưa cập nhật';
    final maSv = profile.studentId.trim().isNotEmpty
        ? profile.studentId.trim()
        : (gradeSummary.msv.isNotEmpty
            ? gradeSummary.msv
            : (savedUsername.isNotEmpty ? savedUsername : 'Chưa cập nhật'));
    final maLop = profile.classCode.trim().isNotEmpty
        ? profile.classCode.trim()
        : 'Chưa cập nhật';
    final chucVu = profile.role.trim().isNotEmpty
        ? profile.role.trim()
        : 'Chưa cập nhật';
    final gpaRaw = gradeSummary.tbcTl4.trim().isNotEmpty
        ? gradeSummary.tbcTl4.trim()
        : profile.gpa.trim();
    final gpa = gpaRaw.isNotEmpty
        ? (gpaRaw.contains('/') ? gpaRaw : '$gpaRaw / 4.00')
        : 'Chưa cập nhật';
    final tcRaw = gradeSummary.tcTl.trim().isNotEmpty
        ? gradeSummary.tcTl.trim()
        : profile.accumulatedCredits.trim();
    final tc = tcRaw.isNotEmpty
        ? (tcRaw.toLowerCase().contains('tc') ? tcRaw : '$tcRaw TC')
        : 'Chưa cập nhật';

    final fields = <(String, String, bool)>[
      ('Họ và tên', hoTen, false),
      ('Mã sinh viên', maSv, false),
      ('Mã lớp hành chính', maLop, false),
      ('Chức vụ (chạm để sửa)', chucVu, true),
      ('GPA tích lũy', gpa, false),
      ('Số tín chỉ tích lũy', tc, false),
    ];

    return Column(
      children: [
        SubPageHeader(
          colors: colors,
          title: 'Thông tin cá nhân',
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
              AttioCard(
                colors: colors,
                padding: const EdgeInsets.all(16),
                child: Row(
                  children: [
                    ProfileAvatar(
                      colors: colors,
                      avatarPath: avatarPath,
                      displayName: hoTen != 'Chưa cập nhật' ? hoTen : maSv,
                      size: 60,
                      showEditBadge: true,
                      onTap: onAvatarTap,
                    ),
                    const SizedBox(width: 14),
                    Expanded(
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: [
                          Text(
                            hoTen,
                            style: TextStyle(
                              fontSize: 16.5,
                              fontWeight: FontWeight.w700,
                              color: colors.ink,
                            ),
                          ),
                          const SizedBox(height: 2),
                          Text(
                            '$maSv · Lớp: $maLop',
                            style: TextStyle(fontSize: 13, color: colors.muted),
                          ),
                          const SizedBox(height: 4),
                          GestureDetector(
                            onTap: onAvatarTap,
                            child: const Text(
                              'Chạm để đổi ảnh đại diện',
                              style: TextStyle(
                                fontSize: 12,
                                fontWeight: FontWeight.w600,
                                color: AttioColors.blue,
                              ),
                            ),
                          ),
                        ],
                      ),
                    ),
                  ],
                ),
              ),
              const SizedBox(height: 12),
              AttioCard(
                colors: colors,
                child: Column(
                  children: List.generate(fields.length, (i) {
                    final (label, value, editable) = fields[i];
                    return Column(
                      children: [
                        if (i > 0)
                          AttioHairlineDivider(colors: colors, indent: 16),
                        InkWell(
                          onTap: editable ? onEditRole : null,
                          child: Padding(
                            padding: const EdgeInsets.symmetric(
                              horizontal: 16,
                              vertical: 13,
                            ),
                            child: Row(
                              children: [
                                Expanded(
                                  child: Text(
                                    label,
                                    style: TextStyle(
                                      fontSize: 13.5,
                                      color: colors.muted,
                                    ),
                                  ),
                                ),
                                Flexible(
                                  child: Text(
                                    value,
                                    textAlign: TextAlign.end,
                                    style: TextStyle(
                                      fontSize: 14,
                                      fontWeight: FontWeight.w700,
                                      color: editable
                                          ? AttioColors.blue
                                          : colors.ink,
                                    ),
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
              const SizedBox(height: 12),
              Row(
                children: [
                  Expanded(
                    child: ElevatedButton(
                      onPressed: onLoginTap,
                      style: ElevatedButton.styleFrom(
                        backgroundColor: colors.logoBg,
                        foregroundColor: colors.logoInk,
                        elevation: 0,
                        padding: const EdgeInsets.symmetric(vertical: 12),
                        shape: RoundedRectangleBorder(
                          borderRadius: BorderRadius.circular(14),
                        ),
                      ),
                      child: Text(
                        savedUsername.isEmpty
                            ? 'Đăng nhập cổng SV'
                            : 'Đổi tài khoản',
                        style: const TextStyle(
                          fontSize: 13.5,
                          fontWeight: FontWeight.w700,
                        ),
                      ),
                    ),
                  ),
                  const SizedBox(width: 8),
                  Expanded(
                    child: OutlinedButton(
                      onPressed: hiddenItemCount > 0 ? onRestoreHidden : null,
                      style: OutlinedButton.styleFrom(
                        backgroundColor: colors.surface,
                        foregroundColor: colors.ink,
                        disabledForegroundColor: colors.subtle,
                        side: BorderSide(color: colors.border),
                        padding: const EdgeInsets.symmetric(vertical: 12),
                        shape: RoundedRectangleBorder(
                          borderRadius: BorderRadius.circular(14),
                        ),
                      ),
                      child: Text(
                        hiddenItemCount > 0
                            ? 'Hiện mục ẩn ($hiddenItemCount)'
                            : 'Không có mục ẩn',
                        style: const TextStyle(
                          fontSize: 13,
                          fontWeight: FontWeight.w700,
                        ),
                      ),
                    ),
                  ),
                ],
              ),
              AttioSectionLabel(
                text: 'Lớp & Giảng viên phụ trách',
                colors: colors,
              ),
              AttioCard(
                colors: colors,
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.stretch,
                  children: [
                    Padding(
                      padding: const EdgeInsets.symmetric(
                        horizontal: 16,
                        vertical: 13,
                      ),
                      child: Row(
                        children: [
                          Expanded(
                            child: Text(
                              'Mã lớp hành chính',
                              style: TextStyle(
                                fontSize: 13.5,
                                color: colors.muted,
                              ),
                            ),
                          ),
                          Text(
                            maLop,
                            style: TextStyle(
                              fontSize: 14,
                              fontWeight: FontWeight.w700,
                              color: colors.ink,
                            ),
                          ),
                        ],
                      ),
                    ),
                    if (groupedTeachers.isEmpty) ...[
                      AttioHairlineDivider(colors: colors, indent: 16),
                      Padding(
                        padding: const EdgeInsets.all(16),
                        child: Text(
                          'Chưa có dữ liệu giảng viên. Nhấn Đồng bộ để gom nhóm từ Lịch học thực tế.',
                          style: TextStyle(fontSize: 13, color: colors.muted),
                        ),
                      ),
                    ] else
                      for (final t in groupedTeachers) ...[
                        AttioHairlineDivider(colors: colors, indent: 16),
                        Padding(
                          padding: const EdgeInsets.symmetric(
                            horizontal: 16,
                            vertical: 12,
                          ),
                          child: Column(
                            crossAxisAlignment: CrossAxisAlignment.start,
                            children: [
                              Text(
                                t.teacherName,
                                style: TextStyle(
                                  fontSize: 14.5,
                                  fontWeight: FontWeight.w700,
                                  color: colors.ink,
                                ),
                              ),
                              if (t.subjects.isNotEmpty) ...[
                                const SizedBox(height: 3),
                                Text(
                                  t.subjects.join(' · '),
                                  style: TextStyle(
                                    fontSize: 12.5,
                                    color: colors.muted,
                                    height: 1.35,
                                  ),
                                ),
                              ],
                            ],
                          ),
                        ),
                      ],
                  ],
                ),
              ),
              AttioSectionLabel(
                text: 'Cài đặt & Cập nhật',
                colors: colors,
              ),
              AttioCard(
                colors: colors,
                child: Column(
                  children: [
                    Padding(
                      padding: const EdgeInsets.fromLTRB(16, 10, 12, 10),
                      child: Row(
                        children: [
                          AttioSquircleIcon(
                            icon: Icons.wifi_rounded,
                            bgColor: AttioColors.teal,
                            size: 30,
                            iconSize: 16,
                            radius: 8,
                          ),
                          const SizedBox(width: 12),
                          Expanded(
                            child: Column(
                              crossAxisAlignment: CrossAxisAlignment.start,
                              children: [
                                Text(
                                  'Tự động đồng bộ (3 tiếng/lần qua Wi-Fi)',
                                  style: TextStyle(
                                    fontSize: 14,
                                    fontWeight: FontWeight.w600,
                                    color: colors.ink,
                                  ),
                                ),
                                const SizedBox(height: 2),
                                Text(
                                  lastSyncTimeText.isNotEmpty
                                      ? 'Đồng bộ gần nhất: $lastSyncTimeText'
                                      : 'Chưa đồng bộ lần nào',
                                  style: TextStyle(
                                    fontSize: 12,
                                    color: colors.muted,
                                  ),
                                ),
                              ],
                            ),
                          ),
                          Switch.adaptive(
                            value: autoSyncEnabled,
                            activeTrackColor: AttioColors.teal,
                            onChanged: onToggleAutoSync,
                          ),
                        ],
                      ),
                    ),
                    AttioHairlineDivider(colors: colors, indent: 58),
                    InkWell(
                      onTap: onCheckUpdate,
                      child: Padding(
                        padding: const EdgeInsets.symmetric(
                          horizontal: 16,
                          vertical: 14,
                        ),
                        child: Row(
                          children: [
                            AttioSquircleIcon(
                              icon: Icons.system_update_rounded,
                              bgColor: AttioColors.blue,
                              size: 30,
                              iconSize: 16,
                              radius: 8,
                            ),
                            const SizedBox(width: 12),
                            Expanded(
                              child: Text(
                                'Kiểm tra cập nhật',
                                style: TextStyle(
                                  fontSize: 14.5,
                                  fontWeight: FontWeight.w600,
                                  color: colors.ink,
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
                ),
              ),
            ],
          ),
        ),
      ],
    );
  }
}

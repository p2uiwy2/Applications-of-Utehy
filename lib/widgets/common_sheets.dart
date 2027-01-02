import 'package:material_ui/material_ui.dart';
import 'package:intl/intl.dart';
import '../models/models.dart';
import '../theme/attio_theme.dart';

Widget _sheetHandle(AttioColors c) => Center(
      child: Container(
        width: 38,
        height: 4,
        margin: const EdgeInsets.only(bottom: 16),
        decoration: BoxDecoration(
          color: c.subtle.withValues(alpha: 0.45),
          borderRadius: BorderRadius.circular(3),
        ),
      ),
    );

Widget _sheetHeader({
  required BuildContext context,
  required AttioColors colors,
  required IconData icon,
  required Color iconBg,
  required String title,
  required String subtitle,
}) {
  return Padding(
    padding: const EdgeInsets.only(bottom: 14),
    child: Row(
      children: [
        AttioSquircleIcon(
          icon: icon,
          bgColor: iconBg,
          size: 36,
          iconSize: 20,
          radius: 10,
        ),
        const SizedBox(width: 12),
        Expanded(
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Text(
                title,
                style: TextStyle(
                  fontSize: 17.5,
                  fontWeight: FontWeight.w700,
                  color: colors.ink,
                ),
              ),
              Text(
                subtitle,
                style: TextStyle(fontSize: 12.5, color: colors.muted),
              ),
            ],
          ),
        ),
        InkWell(
          onTap: () => Navigator.of(context).pop(),
          borderRadius: BorderRadius.circular(18),
          child: Container(
            width: 32,
            height: 32,
            decoration: BoxDecoration(
              color: colors.pillBg,
              shape: BoxShape.circle,
            ),
            alignment: Alignment.center,
            child: Icon(Icons.close_rounded, size: 16, color: colors.muted),
          ),
        ),
      ],
    ),
  );
}

Future<T?> showAttioBottomSheet<T>({
  required BuildContext context,
  required AttioColors colors,
  required WidgetBuilder builder,
}) {
  return showModalBottomSheet<T>(
    context: context,
    isScrollControlled: true,
    backgroundColor: colors.bg,
    shape: const RoundedRectangleBorder(
      borderRadius: BorderRadius.vertical(top: Radius.circular(24)),
    ),
    builder: (ctx) {
      final bottomInset = MediaQuery.of(ctx).viewInsets.bottom;
      return Padding(
        padding: EdgeInsets.fromLTRB(20, 10, 20, bottomInset + 24),
        child: SingleChildScrollView(
          child: Column(
            mainAxisSize: MainAxisSize.min,
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              _sheetHandle(colors),
              builder(ctx),
            ],
          ),
        ),
      );
    },
  );
}

Future<void> showHomeItemContextSheet({
  required BuildContext context,
  required AttioColors colors,
  required HomeItemDef item,
  required bool isPinned,
  required VoidCallback onTogglePin,
  required VoidCallback onHide,
}) {
  return showAttioBottomSheet(
    context: context,
    colors: colors,
    builder: (ctx) => Column(
      mainAxisSize: MainAxisSize.min,
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        _sheetHeader(
          context: ctx,
          colors: colors,
          icon: item.icon,
          iconBg: item.iconBg,
          title: item.title,
          subtitle: 'Tùy chỉnh hiển thị trên Trang chủ',
        ),
        AttioCard(
          colors: colors,
          child: Column(
            children: [
              InkWell(
                onTap: () {
                  Navigator.of(ctx).pop();
                  onTogglePin();
                },
                child: Padding(
                  padding: const EdgeInsets.symmetric(
                    horizontal: 16,
                    vertical: 14,
                  ),
                  child: Row(
                    children: [
                      Icon(
                        isPinned
                            ? Icons.push_pin_outlined
                            : Icons.push_pin_rounded,
                        size: 18,
                        color: colors.ink,
                      ),
                      const SizedBox(width: 12),
                      Text(
                        isPinned
                            ? 'Bỏ ghim khỏi Yêu thích'
                            : 'Ghim lên Yêu thích',
                        style: TextStyle(fontSize: 14.5, color: colors.ink),
                      ),
                    ],
                  ),
                ),
              ),
              AttioHairlineDivider(colors: colors, indent: 16),
              InkWell(
                onTap: () {
                  Navigator.of(ctx).pop();
                  onHide();
                },
                child: Padding(
                  padding: const EdgeInsets.symmetric(
                    horizontal: 16,
                    vertical: 14,
                  ),
                  child: Row(
                    children: [
                      const Icon(
                        Icons.visibility_off_outlined,
                        size: 18,
                        color: AttioColors.examRed,
                      ),
                      const SizedBox(width: 12),
                      const Text(
                        'Ẩn mục này',
                        style: TextStyle(
                          fontSize: 14.5,
                          color: AttioColors.examRed,
                        ),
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
  );
}

Future<void> showQuickMenuSheet({
  required BuildContext context,
  required AttioColors colors,
  required String versionName,
  required VoidCallback onToggleTheme,
  required VoidCallback onSyncAll,
  required VoidCallback onLogin,
  required VoidCallback onOpenPortalWeb,
  required VoidCallback onCheckUpdate,
}) {
  final actions = <(String, IconData, VoidCallback)>[
    (
      colors.isDark
          ? 'Chuyển sang giao diện Sáng'
          : 'Chuyển sang giao diện Tối',
      colors.isDark ? Icons.light_mode_rounded : Icons.dark_mode_rounded,
      onToggleTheme,
    ),
    ('Đồng bộ dữ liệu cổng SV', Icons.sync_rounded, onSyncAll),
    ('Đăng nhập / Đổi tài khoản', Icons.person_outline_rounded, onLogin),
    ('Mở cổng sinh viên (Web)', Icons.language_rounded, onOpenPortalWeb),
    (
      'Kiểm tra cập nhật ứng dụng',
      Icons.system_update_rounded,
      onCheckUpdate,
    ),
  ];

  return showAttioBottomSheet(
    context: context,
    colors: colors,
    builder: (ctx) => Column(
      mainAxisSize: MainAxisSize.min,
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        _sheetHeader(
          context: ctx,
          colors: colors,
          icon: Icons.school_rounded,
          iconBg: colors.logoBg,
          title: 'UTEHY Portal',
          subtitle: 'Phiên bản v$versionName · Attio Minimalist',
        ),
        AttioCard(
          colors: colors,
          child: Column(
            children: List.generate(actions.length, (i) {
              final (label, icon, callback) = actions[i];
              return Column(
                children: [
                  if (i > 0) AttioHairlineDivider(colors: colors, indent: 16),
                  InkWell(
                    onTap: () {
                      Navigator.of(ctx).pop();
                      callback();
                    },
                    child: Padding(
                      padding: const EdgeInsets.symmetric(
                        horizontal: 16,
                        vertical: 14,
                      ),
                      child: Row(
                        children: [
                          Icon(icon, size: 18, color: colors.muted),
                          const SizedBox(width: 12),
                          Expanded(
                            child: Text(
                              label,
                              style: TextStyle(
                                fontSize: 14.5,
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
              );
            }),
          ),
        ),
      ],
    ),
  );
}

Future<void> showSearchSheet({
  required BuildContext context,
  required AttioColors colors,
  required List<(String, IconData, VoidCallback)> entries,
}) {
  return showAttioBottomSheet(
    context: context,
    colors: colors,
    builder: (ctx) => _SearchSheetBody(colors: colors, entries: entries),
  );
}

class _SearchSheetBody extends StatefulWidget {
  const _SearchSheetBody({required this.colors, required this.entries});

  final AttioColors colors;
  final List<(String, IconData, VoidCallback)> entries;

  @override
  State<_SearchSheetBody> createState() => _SearchSheetBodyState();
}

class _SearchSheetBodyState extends State<_SearchSheetBody> {
  String _query = '';

  @override
  Widget build(BuildContext context) {
    final c = widget.colors;
    final matched = widget.entries
        .where(
          (e) =>
              _query.isEmpty ||
              e.$1.toLowerCase().contains(_query.toLowerCase()),
        )
        .toList();

    return Column(
      mainAxisSize: MainAxisSize.min,
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        _sheetHeader(
          context: context,
          colors: c,
          icon: Icons.search_rounded,
          iconBg: AttioColors.blue,
          title: 'Tìm kiếm nhanh',
          subtitle: 'Môn học, lịch thi, thông báo, Học tập AI',
        ),
        TextField(
          autofocus: true,
          onChanged: (v) => setState(() => _query = v.trim()),
          style: TextStyle(fontSize: 14.5, color: c.ink),
          decoration: InputDecoration(
            hintText: 'Nhập từ khóa tìm kiếm...',
            hintStyle: TextStyle(color: c.subtle),
            filled: true,
            fillColor: c.surface,
            contentPadding: const EdgeInsets.symmetric(
              horizontal: 14,
              vertical: 12,
            ),
            border: OutlineInputBorder(
              borderRadius: BorderRadius.circular(14),
              borderSide: BorderSide(color: c.border),
            ),
            enabledBorder: OutlineInputBorder(
              borderRadius: BorderRadius.circular(14),
              borderSide: BorderSide(color: c.border),
            ),
            focusedBorder: OutlineInputBorder(
              borderRadius: BorderRadius.circular(14),
              borderSide: const BorderSide(color: AttioColors.blue),
            ),
          ),
        ),
        const SizedBox(height: 12),
        AttioCard(
          colors: c,
          child: matched.isEmpty
              ? Padding(
                  padding: const EdgeInsets.all(16),
                  child: Text(
                    'Không tìm thấy kết quả phù hợp.',
                    style: TextStyle(fontSize: 13.5, color: c.muted),
                  ),
                )
              : Column(
                  children: List.generate(matched.length, (i) {
                    final (label, icon, onTap) = matched[i];
                    return Column(
                      children: [
                        if (i > 0) AttioHairlineDivider(colors: c, indent: 16),
                        InkWell(
                          onTap: () {
                            Navigator.of(context).pop();
                            onTap();
                          },
                          child: Padding(
                            padding: const EdgeInsets.symmetric(
                              horizontal: 16,
                              vertical: 13,
                            ),
                            child: Row(
                              children: [
                                Icon(icon, size: 18, color: c.muted),
                                const SizedBox(width: 12),
                                Expanded(
                                  child: Text(
                                    label,
                                    style: TextStyle(
                                      fontSize: 14.5,
                                      color: c.ink,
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
      ],
    );
  }
}

Future<ExamItem?> showAddExamSheet({
  required BuildContext context,
  required AttioColors colors,
}) {
  return showAttioBottomSheet<ExamItem>(
    context: context,
    colors: colors,
    builder: (ctx) => _AddExamSheetBody(colors: colors),
  );
}

class _AddExamSheetBody extends StatefulWidget {
  const _AddExamSheetBody({required this.colors});

  final AttioColors colors;

  @override
  State<_AddExamSheetBody> createState() => _AddExamSheetBodyState();
}

class _AddExamSheetBodyState extends State<_AddExamSheetBody> {
  final _subjectCtrl = TextEditingController();
  final _roomCtrl = TextEditingController();
  final _timeCtrl = TextEditingController(text: '07:30');
  DateTime _selectedDate = DateTime.now();
  TimeOfDay _selectedTime = const TimeOfDay(hour: 7, minute: 30);
  String _examType = 'Giữa học phần';

  @override
  void dispose() {
    _subjectCtrl.dispose();
    _roomCtrl.dispose();
    _timeCtrl.dispose();
    super.dispose();
  }

  InputDecoration _dec(String hint, AttioColors c, {Widget? suffixIcon}) =>
      InputDecoration(
        hintText: hint,
        hintStyle: TextStyle(color: c.subtle, fontSize: 14),
        filled: true,
        fillColor: c.surface,
        suffixIcon: suffixIcon,
        contentPadding: const EdgeInsets.symmetric(
          horizontal: 14,
          vertical: 12,
        ),
        border: OutlineInputBorder(
          borderRadius: BorderRadius.circular(12),
          borderSide: BorderSide(color: c.border),
        ),
        enabledBorder: OutlineInputBorder(
          borderRadius: BorderRadius.circular(12),
          borderSide: BorderSide(color: c.border),
        ),
        focusedBorder: OutlineInputBorder(
          borderRadius: BorderRadius.circular(12),
          borderSide: const BorderSide(color: AttioColors.blue),
        ),
      );

  @override
  Widget build(BuildContext context) {
    final c = widget.colors;
    final dateStr = DateFormat('dd/MM/yyyy').format(_selectedDate);

    return Column(
      mainAxisSize: MainAxisSize.min,
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        _sheetHeader(
          context: context,
          colors: c,
          icon: Icons.add_rounded,
          iconBg: AttioColors.examRed,
          title: 'Thêm lịch thi',
          subtitle: 'Lưu môn thi Giữa học phần hoặc Cuối kỳ',
        ),
        TextField(
          controller: _subjectCtrl,
          style: TextStyle(color: c.ink, fontSize: 14),
          decoration: _dec('Tên môn thi', c),
        ),
        const SizedBox(height: 8),
        TextField(
          controller: _roomCtrl,
          style: TextStyle(color: c.ink, fontSize: 14),
          decoration: _dec('Phòng thi (vd: A2-304)', c),
        ),
        const SizedBox(height: 8),
        Row(
          children: [
            Expanded(
              flex: 5,
              child: InkWell(
                borderRadius: BorderRadius.circular(12),
                onTap: () async {
                  final picked = await showDatePicker(
                    context: context,
                    initialDate: _selectedDate,
                    firstDate: DateTime(2020),
                    lastDate: DateTime(2035),
                  );
                  if (picked != null) {
                    setState(() => _selectedDate = picked);
                  }
                },
                child: AttioCard(
                  colors: c,
                  radius: 12,
                  padding: const EdgeInsets.symmetric(vertical: 13),
                  child: Row(
                    mainAxisAlignment: MainAxisAlignment.center,
                    children: [
                      Icon(
                        Icons.calendar_today_rounded,
                        size: 15,
                        color: c.muted,
                      ),
                      const SizedBox(width: 6),
                      Text(
                        dateStr,
                        style: TextStyle(
                          fontSize: 13.5,
                          fontWeight: FontWeight.w600,
                          color: c.ink,
                        ),
                      ),
                    ],
                  ),
                ),
              ),
            ),
            const SizedBox(width: 8),
            Expanded(
              flex: 6,
              child: TextField(
                controller: _timeCtrl,
                style: TextStyle(
                  color: c.ink,
                  fontSize: 13.5,
                  fontWeight: FontWeight.w600,
                ),
                decoration: _dec(
                  'Giờ thi (vd: 07:30)',
                  c,
                  suffixIcon: IconButton(
                    tooltip: 'Chọn giờ',
                    icon: Icon(
                      Icons.access_time_rounded,
                      size: 18,
                      color: c.muted,
                    ),
                    onPressed: () async {
                      final picked = await showTimePicker(
                        context: context,
                        initialTime: _selectedTime,
                      );
                      if (picked != null) {
                        setState(() {
                          _selectedTime = picked;
                          _timeCtrl.text =
                              '${picked.hour.toString().padLeft(2, '0')}:${picked.minute.toString().padLeft(2, '0')}';
                        });
                      }
                    },
                  ),
                ),
              ),
            ),
          ],
        ),
        const SizedBox(height: 10),
        Row(
          children: [
            _typeButton(
              label: 'Giữa học phần',
              active: _examType == 'Giữa học phần',
              activeColor: AttioColors.orange,
              colors: c,
              onTap: () => setState(() => _examType = 'Giữa học phần'),
            ),
            const SizedBox(width: 8),
            _typeButton(
              label: 'Cuối kỳ',
              active: _examType == 'Cuối kỳ',
              activeColor: AttioColors.examRed,
              colors: c,
              onTap: () => setState(() => _examType = 'Cuối kỳ'),
            ),
          ],
        ),
        const SizedBox(height: 14),
        ElevatedButton(
          onPressed: () {
            final subj = _subjectCtrl.text.trim();
            if (subj.isEmpty) {
              ScaffoldMessenger.of(context).showSnackBar(
                const SnackBar(content: Text('Vui lòng nhập tên môn thi')),
              );
              return;
            }
            Navigator.of(context).pop(
              ExamItem(
                id: 'manual_${DateTime.now().microsecondsSinceEpoch}',
                subjectName: subj,
                examDate: dateStr,
                examTime: _timeCtrl.text.trim(),
                room: _roomCtrl.text.trim(),
                examType: _examType,
                isManual: true,
              ),
            );
          },
          style: ElevatedButton.styleFrom(
            backgroundColor: c.logoBg,
            foregroundColor: c.logoInk,
            elevation: 0,
            padding: const EdgeInsets.symmetric(vertical: 14),
            shape: RoundedRectangleBorder(
              borderRadius: BorderRadius.circular(14),
            ),
          ),
          child: const Text(
            'Lưu lịch thi',
            style: TextStyle(fontSize: 14.5, fontWeight: FontWeight.w700),
          ),
        ),
      ],
    );
  }

  Widget _typeButton({
    required String label,
    required bool active,
    required Color activeColor,
    required AttioColors colors,
    required VoidCallback onTap,
  }) {
    return Expanded(
      child: InkWell(
        borderRadius: BorderRadius.circular(12),
        onTap: onTap,
        child: Container(
          padding: const EdgeInsets.symmetric(vertical: 11),
          alignment: Alignment.center,
          decoration: BoxDecoration(
            color: active ? activeColor : colors.surface,
            borderRadius: BorderRadius.circular(12),
            border: Border.all(
              color: active ? Colors.transparent : colors.border,
            ),
          ),
          child: Text(
            label,
            style: TextStyle(
              fontSize: 13,
              fontWeight: FontWeight.w700,
              color: active ? Colors.white : colors.muted,
            ),
          ),
        ),
      ),
    );
  }
}

Future<void> showLoginDialog({
  required BuildContext context,
  required AttioColors colors,
  required String initialUser,
  required Future<void> Function(String user, String pass) onSaveAndSync,
  required VoidCallback onLoginViaWeb,
}) {
  final userCtrl = TextEditingController(text: initialUser);
  final passCtrl = TextEditingController();

  return showDialog<void>(
    context: context,
    builder: (ctx) => Dialog(
      backgroundColor: colors.surface,
      shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(24)),
      child: Padding(
        padding: const EdgeInsets.fromLTRB(22, 24, 22, 18),
        child: SingleChildScrollView(
          child: Column(
            mainAxisSize: MainAxisSize.min,
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              Center(
                child: Container(
                  width: 48,
                  height: 48,
                  decoration: BoxDecoration(
                    color: colors.logoBg,
                    borderRadius: BorderRadius.circular(12),
                  ),
                  alignment: Alignment.center,
                  child: Text(
                    'U',
                    style: TextStyle(
                      fontSize: 22,
                      fontWeight: FontWeight.w800,
                      color: colors.logoInk,
                    ),
                  ),
                ),
              ),
              const SizedBox(height: 12),
              Text(
                'Đăng nhập cổng SV',
                textAlign: TextAlign.center,
                style: TextStyle(
                  fontSize: 19,
                  fontWeight: FontWeight.w700,
                  color: colors.ink,
                ),
              ),
              const SizedBox(height: 4),
              Text(
                'Tự động ghi nhớ phiên cookie và đồng bộ hồ sơ, lịch học, lịch thi & điểm',
                textAlign: TextAlign.center,
                style: TextStyle(fontSize: 12.5, color: colors.muted),
              ),
              const SizedBox(height: 16),
              TextField(
                controller: userCtrl,
                style: TextStyle(color: cTextColor(colors), fontSize: 14),
                decoration: _dialogInputDec('Mã sinh viên', colors),
              ),
              const SizedBox(height: 10),
              TextField(
                controller: passCtrl,
                obscureText: true,
                style: TextStyle(color: cTextColor(colors), fontSize: 14),
                decoration: _dialogInputDec('Mật khẩu cổng sinh viên', colors),
              ),
              const SizedBox(height: 16),
              ElevatedButton(
                onPressed: () {
                  final u = userCtrl.text.trim();
                  final p = passCtrl.text;
                  if (u.isEmpty || p.isEmpty) {
                    ScaffoldMessenger.of(ctx).showSnackBar(
                      const SnackBar(
                        content: Text('Vui lòng nhập đủ tài khoản và mật khẩu'),
                      ),
                    );
                    return;
                  }
                  Navigator.of(ctx).pop();
                  onSaveAndSync(u, p);
                },
                style: ElevatedButton.styleFrom(
                  backgroundColor: colors.logoBg,
                  foregroundColor: colors.logoInk,
                  elevation: 0,
                  padding: const EdgeInsets.symmetric(vertical: 13),
                  shape: RoundedRectangleBorder(
                    borderRadius: BorderRadius.circular(14),
                  ),
                ),
                child: const Text(
                  'Lưu & Đồng bộ',
                  style: TextStyle(fontSize: 14.5, fontWeight: FontWeight.w700),
                ),
              ),
              const SizedBox(height: 8),
              TextButton(
                onPressed: () {
                  Navigator.of(ctx).pop();
                  onLoginViaWeb();
                },
                child: Text(
                  'Đăng nhập trực tiếp bằng WebView',
                  style: TextStyle(
                    fontSize: 13,
                    fontWeight: FontWeight.w600,
                    color: AttioColors.blue,
                  ),
                ),
              ),
              TextButton(
                onPressed: () => Navigator.of(ctx).pop(),
                child: Text(
                  'Đóng',
                  style: TextStyle(fontSize: 13, color: colors.muted),
                ),
              ),
            ],
          ),
        ),
      ),
    ),
  );
}

Color cTextColor(AttioColors c) => c.ink;

InputDecoration _dialogInputDec(String hint, AttioColors c) => InputDecoration(
      hintText: hint,
      hintStyle: TextStyle(color: c.subtle, fontSize: 14),
      filled: true,
      fillColor: c.bg,
      contentPadding: const EdgeInsets.symmetric(horizontal: 14, vertical: 12),
      border: OutlineInputBorder(
        borderRadius: BorderRadius.circular(14),
        borderSide: BorderSide(color: c.border),
      ),
      enabledBorder: OutlineInputBorder(
        borderRadius: BorderRadius.circular(14),
        borderSide: BorderSide(color: c.border),
      ),
      focusedBorder: OutlineInputBorder(
        borderRadius: BorderRadius.circular(14),
        borderSide: const BorderSide(color: AttioColors.blue),
      ),
    );

Future<bool> showPinDialog({
  required BuildContext context,
  required AttioColors colors,
  required bool isCreating,
  required String currentPin,
  required Future<void> Function(String newPin) onSavePin,
}) async {
  final ctrl = TextEditingController();
  final result = await showDialog<bool>(
    context: context,
    builder: (ctx) => AlertDialog(
      backgroundColor: colors.surfaceElevated,
      title: Text(
        isCreating ? 'Tạo mã PIN xem điểm' : 'Mở khóa bảng điểm',
        style: TextStyle(
          fontSize: 18,
          fontWeight: FontWeight.w700,
          color: colors.ink,
        ),
      ),
      content: TextField(
        controller: ctrl,
        autofocus: true,
        obscureText: true,
        maxLength: 6,
        keyboardType: TextInputType.number,
        textAlign: TextAlign.center,
        style: TextStyle(
          fontSize: 20,
          letterSpacing: 6,
          fontWeight: FontWeight.w700,
          color: colors.ink,
        ),
        decoration: _dialogInputDec(
          isCreating ? 'Mã PIN mới (4–6 số)' : 'Nhập mã PIN',
          colors,
        ).copyWith(counterText: ''),
      ),
      actions: [
        TextButton(
          onPressed: () => Navigator.of(ctx).pop(false),
          child: Text('Hủy', style: TextStyle(color: colors.muted)),
        ),
        ElevatedButton(
          onPressed: () async {
            final pin = ctrl.text.trim();
            if (isCreating) {
              if (pin.length < 4) {
                ScaffoldMessenger.of(ctx).showSnackBar(
                  const SnackBar(content: Text('Mã PIN cần ít nhất 4 số')),
                );
                return;
              }
              await onSavePin(pin);
              if (ctx.mounted) Navigator.of(ctx).pop(true);
            } else {
              if (pin == currentPin) {
                Navigator.of(ctx).pop(true);
              } else {
                ScaffoldMessenger.of(ctx).showSnackBar(
                  const SnackBar(content: Text('Sai mã PIN!')),
                );
              }
            }
          },
          style: ElevatedButton.styleFrom(
            backgroundColor: colors.logoBg,
            foregroundColor: colors.logoInk,
            elevation: 0,
          ),
          child: Text(isCreating ? 'Lưu PIN' : 'Mở khóa'),
        ),
      ],
    ),
  );
  return result == true;
}

Future<String?> showEditRoleDialog({
  required BuildContext context,
  required AttioColors colors,
  required String currentRole,
}) {
  final ctrl = TextEditingController(text: currentRole);
  return showDialog<String>(
    context: context,
    builder: (ctx) => AlertDialog(
      backgroundColor: colors.surfaceElevated,
      title: Text(
        'Chỉnh sửa chức vụ',
        style: TextStyle(
          fontSize: 18,
          fontWeight: FontWeight.w700,
          color: colors.ink,
        ),
      ),
      content: TextField(
        controller: ctrl,
        autofocus: true,
        style: TextStyle(color: colors.ink, fontSize: 14.5),
        decoration: _dialogInputDec(
          'Ví dụ: Sinh viên, Lớp trưởng, Bí thư...',
          colors,
        ),
      ),
      actions: [
        TextButton(
          onPressed: () => Navigator.of(ctx).pop(),
          child: Text('Hủy', style: TextStyle(color: colors.muted)),
        ),
        ElevatedButton(
          onPressed: () => Navigator.of(ctx).pop(ctrl.text.trim()),
          style: ElevatedButton.styleFrom(
            backgroundColor: colors.logoBg,
            foregroundColor: colors.logoInk,
            elevation: 0,
          ),
          child: const Text('Lưu'),
        ),
      ],
    ),
  );
}

enum AvatarPickAction { gallery, camera, remove }

Future<AvatarPickAction?> showAvatarPickerSheet({
  required BuildContext context,
  required AttioColors colors,
  required bool hasCustomAvatar,
}) {
  Widget row({
    required IconData icon,
    required String label,
    required VoidCallback onTap,
    Color? textColor,
  }) =>
      InkWell(
        onTap: onTap,
        child: Padding(
          padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 14),
          child: Row(
            children: [
              Icon(icon, size: 20, color: textColor ?? colors.ink),
              const SizedBox(width: 12),
              Text(
                label,
                style: TextStyle(
                  fontSize: 14.5,
                  fontWeight: FontWeight.w500,
                  color: textColor ?? colors.ink,
                ),
              ),
            ],
          ),
        ),
      );

  return showAttioBottomSheet<AvatarPickAction>(
    context: context,
    colors: colors,
    builder: (ctx) => Column(
      mainAxisSize: MainAxisSize.min,
      children: [
        _sheetHeader(
          context: ctx,
          colors: colors,
          icon: Icons.account_circle_rounded,
          iconBg: AttioColors.blue,
          title: 'Ảnh đại diện',
          subtitle: 'Chọn ảnh từ thiết bị hoặc đặt lại mặc định',
        ),
        AttioCard(
          colors: colors,
          child: Column(
            children: [
              row(
                icon: Icons.photo_library_outlined,
                label: 'Chọn ảnh từ Thư viện',
                onTap: () => Navigator.of(ctx).pop(AvatarPickAction.gallery),
              ),
              AttioHairlineDivider(colors: colors, indent: 16),
              row(
                icon: Icons.camera_alt_outlined,
                label: 'Chụp ảnh từ Camera',
                onTap: () => Navigator.of(ctx).pop(AvatarPickAction.camera),
              ),
              if (hasCustomAvatar) ...[
                AttioHairlineDivider(colors: colors, indent: 16),
                row(
                  icon: Icons.delete_outline_rounded,
                  label: 'Xóa ảnh / Về mặc định',
                  textColor: AttioColors.examRed,
                  onTap: () => Navigator.of(ctx).pop(AvatarPickAction.remove),
                ),
              ],
            ],
          ),
        ),
      ],
    ),
  );
}

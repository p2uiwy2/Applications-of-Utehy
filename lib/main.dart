import 'dart:io';

import 'package:connectivity_plus/connectivity_plus.dart';
import 'package:flutter/services.dart';
import 'package:image_picker/image_picker.dart';
import 'package:material_ui/material_ui.dart';
import 'package:package_info_plus/package_info_plus.dart';
import 'package:path_provider/path_provider.dart';

import 'models/models.dart';
import 'screens/ai_study_tab.dart';
import 'screens/exams_subpage.dart';
import 'screens/grades_subpage.dart';
import 'screens/home_tab.dart';
import 'screens/notifications_tab.dart';
import 'screens/profile_subpage.dart';
import 'screens/schedule_tab.dart';
import 'services/background_sync_service.dart';
import 'services/storage_service.dart';
import 'services/update_service.dart';
import 'services/utehy_portal_service.dart';
import 'theme/attio_theme.dart';
import 'widgets/common_sheets.dart';
import 'widgets/evaluation_webview_overlay.dart';
import 'widgets/liquid_glass_nav.dart';
import 'widgets/update_dialog.dart';

Future<void> main() async {
  WidgetsFlutterBinding.ensureInitialized();
  final storage = await StorageService.init();
  await BackgroundSyncService.initializeAndConfigure(
    enabled: storage.autoSyncEnabled,
  );
  runApp(UtehyApp(storage: storage));
}

class UtehyApp extends StatefulWidget {
  const UtehyApp({super.key, required this.storage});

  final StorageService storage;

  @override
  State<UtehyApp> createState() => _UtehyAppState();
}

class _UtehyAppState extends State<UtehyApp> {
  late bool _isDark;

  @override
  void initState() {
    super.initState();
    _isDark = widget.storage.isDark;
  }

  Future<void> _toggleTheme() async {
    setState(() => _isDark = !_isDark);
    await widget.storage.setDark(_isDark);
  }

  @override
  Widget build(BuildContext context) {
    final lightColors = const AttioColors(isDark: false);
    final darkColors = const AttioColors(isDark: true);
    final colors = _isDark ? darkColors : lightColors;
    SystemChrome.setSystemUIOverlayStyle(
      SystemUiOverlayStyle(
        statusBarColor: Colors.transparent,
        statusBarIconBrightness: _isDark ? Brightness.light : Brightness.dark,
        statusBarBrightness: _isDark ? Brightness.dark : Brightness.light,
        systemNavigationBarColor: colors.bg,
        systemNavigationBarIconBrightness:
            _isDark ? Brightness.light : Brightness.dark,
      ),
    );

    return MaterialApp(
      title: 'UTEHY · Hyute',
      debugShowCheckedModeBanner: false,
      themeMode: _isDark ? ThemeMode.dark : ThemeMode.light,
      theme: lightColors.toThemeData(),
      darkTheme: darkColors.toThemeData(),
      themeAnimationDuration: const Duration(milliseconds: 380),
      themeAnimationCurve: Curves.easeInOutCubic,
      home: MainShellScreen(
        storage: widget.storage,
        colors: colors,
        onToggleTheme: _toggleTheme,
      ),
    );
  }
}

class _OverlayConfig {
  const _OverlayConfig({
    required this.url,
    required this.title,
    this.isEvaluation = false,
    this.primaryActionLabel,
    this.onPrimaryAction,
  });

  final String url;
  final String title;
  final bool isEvaluation;
  final String? primaryActionLabel;
  final Future<void> Function(String cookieHeader)? onPrimaryAction;
}

class MainShellScreen extends StatefulWidget {
  const MainShellScreen({
    super.key,
    required this.storage,
    required this.colors,
    required this.onToggleTheme,
  });

  final StorageService storage;
  final AttioColors colors;
  final VoidCallback onToggleTheme;

  @override
  State<MainShellScreen> createState() => _MainShellScreenState();
}

class _MainShellScreenState extends State<MainShellScreen> {
  static const int _threeHoursMs = 3 * 60 * 60 * 1000;
  static const List<(String, int)> _newsCategories = [
    ('Tin mới', 5),
    ('Thông báo', 2),
    ('Văn bản', 1),
  ];
  static const List<String> _semesters = [
    'Hè 25-26',
    'HK1 26-27',
    'HK2 25-26',
    'HK1 25-26',
  ];

  static const List<HomeItemDef> _homeItems = [
    HomeItemDef(
      id: 'personal_info',
      title: 'Thông tin cá nhân',
      icon: Icons.badge_rounded,
      iconBg: AttioColors.sky,
      defaultPinned: true,
    ),
    HomeItemDef(
      id: 'grades',
      title: 'Môn học & Điểm',
      icon: Icons.menu_book_rounded,
      iconBg: AttioColors.blue,
    ),
    HomeItemDef(
      id: 'exams',
      title: 'Lịch thi sắp tới',
      icon: Icons.calendar_month_rounded,
      iconBg: AttioColors.orange,
    ),
    HomeItemDef(
      id: 'ai_study',
      title: 'Kho đề Học tập AI',
      icon: Icons.auto_awesome_rounded,
      iconBg: AttioColors.purple,
    ),
  ];

  late final UtehyPortalService _portal;
  final InlineWebViewHandle _webViewHandle = InlineWebViewHandle();

  // 0: Home, 1: Notifications, 2: Schedule, 3: AI Study, 4: Exams, 5: Grades, 6: Profile
  int _currentPage = 0;
  int _selectedNewsCat = 0;
  int _selectedWeekIndex = 0;
  int _calendarWeekOffset = 0;
  String _selectedDayFilter = 'ALL';

  bool _isSyncing = false;
  bool _isNewsLoading = false;
  bool _isScoreUnlocked = false;
  String? _newsError;
  List<NewsItem> _newsItems = const [];
  String _versionName = '2.0.8';

  _OverlayConfig? _webOverlay;
  DateTime? _lastBackPress;

  @override
  void initState() {
    super.initState();
    _portal = UtehyPortalService(storage: widget.storage)
      ..loadPersistedCookies();
    _selectedWeekIndex =
        ScheduleWeek.findCurrentWeekIndex(widget.storage.getScheduleWeeks());
    _loadPackageVersion();
    _loadNews(catIndex: 0);
    _checkAutoSync();
    _checkPendingOrLiveUpdate();
  }

  @override
  void dispose() {
    _portal.dispose();
    super.dispose();
  }

  Future<void> _loadPackageVersion() async {
    try {
      final info = await PackageInfo.fromPlatform();
      if (!mounted) return;
      setState(() => _versionName = info.version);
    } catch (_) {}
  }

  void _showSnack(String message) {
    if (!mounted) return;
    ScaffoldMessenger.of(context)
      ..hideCurrentSnackBar()
      ..showSnackBar(
        SnackBar(
          content: Text(message),
          behavior: SnackBarBehavior.floating,
          duration: const Duration(seconds: 2),
        ),
      );
  }

  // ===================== 1. POP SCOPE BACK NAVIGATION =====================

  Future<void> _handleBackPressed() async {
    if (_webOverlay != null) {
      final canBack = await (_webViewHandle.canGoBack?.call() ??
          Future.value(false));
      if (canBack) {
        await _webViewHandle.goBack?.call();
      } else if (mounted) {
        setState(() => _webOverlay = null);
      }
      return;
    }

    if (_currentPage != 0) {
      setState(() => _currentPage = 0);
      return;
    }

    final now = DateTime.now();
    if (_lastBackPress != null &&
        now.difference(_lastBackPress!) < const Duration(seconds: 2)) {
      await SystemNavigator.pop();
      return;
    }
    _lastBackPress = now;
    _showSnack('Nhấn lại lần nữa để thoát');
  }

  // ===================== DATA SYNC & AUTH =====================

  Future<void> _checkAutoSync() async {
    if (!widget.storage.autoSyncEnabled) return;
    final (u, p) = widget.storage.getCredentials();
    if (u.isEmpty || p.isEmpty) return;

    final nowMs = DateTime.now().millisecondsSinceEpoch;
    if (nowMs - widget.storage.lastSyncTs < _threeHoursMs) return;

    try {
      final conn = await Connectivity().checkConnectivity();
      if (conn.contains(ConnectivityResult.wifi)) {
        await _syncAll(showToast: false);
      }
    } catch (_) {}
  }

  Future<void> _syncAll({
    required bool showToast,
    bool forceRelogin = false,
  }) async {
    if (_isSyncing) return;
    final (user, pass) = widget.storage.getCredentials();
    if ((user.isEmpty || pass.isEmpty) &&
        widget.storage.getCookies().isEmpty) {
      if (showToast) _promptLogin();
      return;
    }

    setState(() => _isSyncing = true);
    final res = await _portal.syncAll(
      username: user,
      password: pass,
      forceRelogin: forceRelogin,
    );
    if (!mounted) return;
    setState(() {
      _isSyncing = false;
      if (res.success) {
        _selectedWeekIndex =
            ScheduleWeek.findCurrentWeekIndex(widget.storage.getScheduleWeeks());
        _calendarWeekOffset = 0;
      }
    });

    if (showToast) _showSnack(res.message);
    if (res.authFailed && showToast) {
      _promptLogin();
    }
  }

  Future<void> _syncGradesOnly() async {
    if (_isSyncing) return;
    final (user, pass) = widget.storage.getCredentials();
    setState(() => _isSyncing = true);
    final res = await _portal.syncGradesOnly(username: user, password: pass);
    if (!mounted) return;
    setState(() => _isSyncing = false);
    _showSnack(res.message);
    if (res.authFailed) {
      _promptLogin();
    }
  }

  Future<void> _loadNews({required int catIndex}) async {
    setState(() {
      _selectedNewsCat = catIndex;
      _isNewsLoading = true;
      _newsError = null;
    });
    try {
      final items = await _portal.fetchNews(_newsCategories[catIndex].$2);
      if (!mounted || _selectedNewsCat != catIndex) return;
      setState(() {
        _newsItems = items;
        _isNewsLoading = false;
      });
    } catch (_) {
      if (!mounted || _selectedNewsCat != catIndex) return;
      setState(() {
        _isNewsLoading = false;
        _newsError = 'Không tải được thông báo từ cổng trường. Kéo xuống để thử lại.';
      });
    }
  }

  void _promptLogin() {
    final (oldUser, _) = widget.storage.getCredentials();
    showLoginDialog(
      context: context,
      colors: widget.colors,
      initialUser: oldUser,
      onSaveAndSync: (u, p) async {
        await widget.storage.saveCredentials(u, p);
        setState(() {});
        await _syncAll(showToast: true, forceRelogin: true);
      },
      onLoginViaWeb: () {
        setState(() {
          _webOverlay = _OverlayConfig(
            url: UtehyPortalService.loginUrl,
            title: 'Đăng nhập cổng SV UTEHY',
            primaryActionLabel: 'Hoàn tất & Đồng bộ',
            onPrimaryAction: (cookieHeader) async {
              if (cookieHeader.isNotEmpty) {
                await _portal.mergeCookieHeader(cookieHeader);
              }
              if (!mounted) return;
              setState(() => _webOverlay = null);
              final (u, p) = widget.storage.getCredentials();
              setState(() => _isSyncing = true);
              final res = await _portal.syncAll(username: u, password: p);
              if (!mounted) return;
              setState(() => _isSyncing = false);
              _showSnack(res.message);
              if (res.authFailed) {
                _promptLogin();
              }
            },
          );
        });
      },
    );
  }

  void _openEvaluationWebView(String url) {
    setState(() {
      _webOverlay = _OverlayConfig(
        url: url,
        title: 'Đánh giá học phần / Khảo sát',
        isEvaluation: true,
        primaryActionLabel: 'Hoàn tất & Đồng bộ lại điểm',
        onPrimaryAction: (cookieHeader) async {
          if (cookieHeader.isNotEmpty) {
            await _portal.mergeCookieHeader(cookieHeader);
          }
          if (!mounted) return;
          setState(() => _webOverlay = null);
          await _syncGradesOnly();
        },
      );
    });
  }

  void _openPortalWeb(String title, String url) {
    setState(() {
      _webOverlay = _OverlayConfig(url: url, title: title);
    });
  }

  // ===================== FEATURE ACTIONS =====================

  Future<void> _onScoreClicked() async {
    if (_isScoreUnlocked) {
      setState(() => _currentPage = 5);
      return;
    }
    final savedPin = widget.storage.scorePin;
    final ok = await showPinDialog(
      context: context,
      colors: widget.colors,
      isCreating: savedPin.isEmpty,
      currentPin: savedPin,
      onSavePin: (pin) async {
        await widget.storage.saveScorePin(pin);
        _showSnack('Đã đặt mã PIN thành công!');
      },
    );
    if (ok && mounted) {
      setState(() {
        _isScoreUnlocked = true;
        _currentPage = 5;
      });
    }
  }

  void _openHomeItem(String id) {
    switch (id) {
      case 'personal_info':
        setState(() => _currentPage = 6);
        break;
      case 'grades':
        _onScoreClicked();
        break;
      case 'exams':
        setState(() => _currentPage = 4);
        break;
      case 'ai_study':
        setState(() => _currentPage = 3);
        break;
    }
  }

  Future<void> _onAddExam() async {
    final exam = await showAddExamSheet(
      context: context,
      colors: widget.colors,
    );
    if (exam == null) return;
    final list = widget.storage.getManualExams()..add(exam);
    await widget.storage.saveManualExams(list);
    if (!mounted) return;
    setState(() {});
    _showSnack('Đã thêm lịch thi "${exam.subjectName}"!');
  }

  Future<void> _onDeleteExam(ExamItem exam) async {
    final confirmed = await showDialog<bool>(
      context: context,
      builder: (ctx) => AlertDialog(
        backgroundColor: widget.colors.surfaceElevated,
        title: Text(
          'Xóa lịch thi',
          style: TextStyle(color: widget.colors.ink),
        ),
        content: Text(
          'Xóa môn "${exam.subjectName}" khỏi danh sách?',
          style: TextStyle(color: widget.colors.muted),
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.of(ctx).pop(false),
            child: Text('Hủy', style: TextStyle(color: widget.colors.muted)),
          ),
          ElevatedButton(
            onPressed: () => Navigator.of(ctx).pop(true),
            style: ElevatedButton.styleFrom(
              backgroundColor: AttioColors.examRed,
              foregroundColor: Colors.white,
              elevation: 0,
            ),
            child: const Text('Xóa'),
          ),
        ],
      ),
    );
    if (confirmed != true) return;

    if (exam.isManual) {
      final updated = widget.storage
          .getManualExams()
          .where((e) => e.id != exam.id)
          .toList();
      await widget.storage.saveManualExams(updated);
    }
    final deleted = widget.storage.getDeletedExamIds()..add(exam.id);
    await widget.storage.saveDeletedExamIds(deleted);
    if (!mounted) return;
    setState(() {});
    _showSnack('Đã xóa lịch thi');
  }

  Future<void> _pickSemester() async {
    final picked = await showDialog<String>(
      context: context,
      builder: (ctx) => SimpleDialog(
        backgroundColor: widget.colors.surfaceElevated,
        title: Text(
          'Chọn học kỳ',
          style: TextStyle(color: widget.colors.ink),
        ),
        children: _semesters
            .map(
              (s) => SimpleDialogOption(
                onPressed: () => Navigator.of(ctx).pop(s),
                child: Text(
                  s,
                  style: TextStyle(
                    fontWeight: s == widget.storage.selectedSemester
                        ? FontWeight.w700
                        : FontWeight.w400,
                    color: s == widget.storage.selectedSemester
                        ? AttioColors.blue
                        : widget.colors.ink,
                  ),
                ),
              ),
            )
            .toList(),
      ),
    );
    if (picked == null) return;
    await widget.storage.setSelectedSemester(picked);
    if (mounted) setState(() {});
  }

  Future<void> _checkPendingOrLiveUpdate() async {
    final pending =
        AppUpdateInfo.fromJsonString(widget.storage.pendingUpdateJson);
    if (pending != null) {
      await widget.storage.setPendingUpdateJson(null);
      if (mounted) {
        await showAppUpdateDialog(
          context: context,
          colors: widget.colors,
          info: pending,
        );
        return;
      }
    }
    await _checkForAppUpdate(manual: false);
  }

  Future<void> _checkForAppUpdate({required bool manual}) async {
    if (manual) _showSnack('Đang kiểm tra cập nhật...');
    final info = await UpdateService.checkForUpdate();
    if (!mounted) return;
    if (info == null) {
      if (manual) _showSnack('Bạn đang dùng phiên bản mới nhất!');
      return;
    }
    await showAppUpdateDialog(
      context: context,
      colors: widget.colors,
      info: info,
    );
  }

  Future<void> _onPickAvatar() async {
    final currentPath = widget.storage.avatarPath;
    final hasCustom =
        currentPath.isNotEmpty && File(currentPath).existsSync();
    final action = await showAvatarPickerSheet(
      context: context,
      colors: widget.colors,
      hasCustomAvatar: hasCustom,
    );
    if (action == null) return;

    if (action == AvatarPickAction.remove) {
      if (hasCustom) {
        try {
          await File(currentPath).delete();
        } catch (_) {}
      }
      await widget.storage.saveAvatarPath(null);
      if (mounted) setState(() {});
      _showSnack('Đã đặt lại ảnh đại diện mặc định');
      return;
    }

    try {
      final picker = ImagePicker();
      final picked = await picker.pickImage(
        source: action == AvatarPickAction.camera
            ? ImageSource.camera
            : ImageSource.gallery,
        maxWidth: 720,
        maxHeight: 720,
        imageQuality: 88,
      );
      if (picked == null) return;

      final docsDir = await getApplicationDocumentsDirectory();
      final destPath =
          '${docsDir.path}/avatar_${DateTime.now().millisecondsSinceEpoch}.jpg';
      await File(picked.path).copy(destPath);

      if (hasCustom && currentPath != destPath) {
        try {
          await File(currentPath).delete();
        } catch (_) {}
      }
      await widget.storage.saveAvatarPath(destPath);
      if (mounted) setState(() {});
      _showSnack('Đã cập nhật ảnh đại diện!');
    } catch (e) {
      _showSnack('Không thể chọn ảnh: $e');
    }
  }

  void _openSearchSheet() {
    showSearchSheet(
      context: context,
      colors: widget.colors,
      entries: [
        (
          'Thông tin cá nhân & Giảng viên',
          Icons.badge_outlined,
          () => setState(() => _currentPage = 6),
        ),
        (
          'Môn học & Điểm (PIN)',
          Icons.menu_book_outlined,
          _onScoreClicked,
        ),
        (
          'Lịch học hôm nay',
          Icons.calendar_today_outlined,
          () => setState(() => _currentPage = 2),
        ),
        (
          'Lịch thi sắp tới',
          Icons.event_note_outlined,
          () => setState(() => _currentPage = 4),
        ),
        (
          'Thông báo mới nhất',
          Icons.notifications_outlined,
          () => setState(() => _currentPage = 1),
        ),
        (
          'Học tập AI',
          Icons.auto_awesome_outlined,
          () => setState(() => _currentPage = 3),
        ),
        (
          'Cổng sinh viên UTEHY (Web)',
          Icons.language_rounded,
          () => _openPortalWeb('Cổng SV UTEHY', '${UtehyPortalService.baseUrl}/'),
        ),
      ],
    );
  }

  void _openQuickMenu() {
    showQuickMenuSheet(
      context: context,
      colors: widget.colors,
      versionName: _versionName,
      onToggleTheme: widget.onToggleTheme,
      onSyncAll: () => _syncAll(showToast: true),
      onLogin: _promptLogin,
      onOpenPortalWeb: () =>
          _openPortalWeb('Cổng SV UTEHY', '${UtehyPortalService.baseUrl}/'),
      onCheckUpdate: () => _checkForAppUpdate(manual: true),
    );
  }

  // ===================== BUILD =====================

  Widget _buildActivePage() {
    final c = widget.colors;
    final exams = widget.storage.getAllVisibleExams();
    final weeks = widget.storage.getScheduleWeeks();
    final gradeData = widget.storage.getGradeData();
    final profile = widget.storage.getProfile();
    final (savedUser, _) = widget.storage.getCredentials();

    switch (_currentPage) {
      case 1:
        return NotificationsTab(
          key: const ValueKey('page_1'),
          colors: c,
          categories: _newsCategories,
          selectedCategoryIndex: _selectedNewsCat,
          items: _newsItems,
          isLoading: _isNewsLoading,
          errorMessage: _newsError,
          onSelectCategory: (idx) => _loadNews(catIndex: idx),
          onRefresh: () => _loadNews(catIndex: _selectedNewsCat),
          onOpenArticle: (item) => _openPortalWeb(item.title, item.url),
        );
      case 2:
        return ScheduleTab(
          key: const ValueKey('page_2'),
          colors: c,
          selectedSemester: widget.storage.selectedSemester,
          syncTime: widget.storage.scheduleSyncTime,
          weeks: weeks,
          exams: exams,
          subjectNameMap: widget.storage.getSubjectNameMap(),
          selectedWeekIndex: _selectedWeekIndex,
          calendarWeekOffset: _calendarWeekOffset,
          selectedDayFilter: _selectedDayFilter,
          isSyncing: _isSyncing,
          onSync: () => _syncAll(showToast: true),
          onWeekChanged: (idx) => setState(() {
            _selectedWeekIndex = idx;
            _selectedDayFilter = 'ALL';
          }),
          onCalendarWeekOffsetChanged: (offset) => setState(() {
            _calendarWeekOffset = offset;
            _selectedDayFilter = 'ALL';
          }),
          onDayFilterChanged: (k) => setState(() => _selectedDayFilter = k),
          onAddExam: _onAddExam,
          onDeleteExam: _onDeleteExam,
        );
      case 3:
        return AiStudyTab(key: const ValueKey('page_3'), colors: c);
      case 4:
        return ExamsSubPage(
          key: const ValueKey('page_4'),
          colors: c,
          syncTime: widget.storage.examSyncTime,
          exams: exams,
          isSyncing: _isSyncing,
          onBack: () => setState(() => _currentPage = 0),
          onSync: () => _syncAll(showToast: true),
          onAddExam: _onAddExam,
          onDeleteExam: _onDeleteExam,
        );
      case 5:
        return GradesSubPage(
          key: const ValueKey('page_5'),
          colors: c,
          syncTime: widget.storage.gradeSyncTime,
          gradeData: gradeData,
          isSyncing: _isSyncing,
          onBack: () => setState(() => _currentPage = 0),
          onSync: () => _syncAll(showToast: true),
          onChangePin: () async {
            await showPinDialog(
              context: context,
              colors: c,
              isCreating: true,
              currentPin: widget.storage.scorePin,
              onSavePin: (pin) async {
                await widget.storage.saveScorePin(pin);
                _showSnack('Đã đổi mã PIN thành công!');
              },
            );
          },
          onOpenEvaluation: _openEvaluationWebView,
        );
      case 6:
        return ProfileSubPage(
          key: const ValueKey('page_6'),
          colors: c,
          syncTime: widget.storage.profileSyncTime,
          profile: profile,
          gradeSummary: gradeData.summary,
          savedUsername: savedUser,
          avatarPath: widget.storage.avatarPath,
          hiddenItemCount: widget.storage.getHiddenItems().length,
          groupedTeachers: widget.storage.getGroupedTeachersFromSchedule(),
          isSyncing: _isSyncing,
          autoSyncEnabled: widget.storage.autoSyncEnabled,
          lastSyncTimeText: widget.storage.scheduleSyncTime.isNotEmpty
              ? widget.storage.scheduleSyncTime
              : widget.storage.profileSyncTime,
          onBack: () => setState(() => _currentPage = 0),
          onSync: () => _syncAll(showToast: true),
          onAvatarTap: _onPickAvatar,
          onEditRole: () async {
            final newRole = await showEditRoleDialog(
              context: context,
              colors: c,
              currentRole: profile.role,
            );
            if (newRole == null) return;
            await widget.storage.saveRole(newRole);
            if (mounted) setState(() {});
          },
          onLoginTap: _promptLogin,
          onRestoreHidden: () async {
            await widget.storage.saveHiddenItems({});
            if (!mounted) return;
            setState(() {});
            _showSnack('Đã hiện lại tất cả các mục!');
          },
          onToggleAutoSync: (val) async {
            await widget.storage.setAutoSyncEnabled(val);
            await BackgroundSyncService.initializeAndConfigure(enabled: val);
            if (!mounted) return;
            setState(() {});
            _showSnack(
              val
                  ? 'Đã bật tự động đồng bộ mỗi 3 tiếng qua Wi-Fi'
                  : 'Đã tắt tự động đồng bộ nền',
            );
          },
          onCheckUpdate: () => _checkForAppUpdate(manual: true),
        );
      case 0:
      default:
        final pinned = widget.storage.getPinnedItems();
        final hidden = widget.storage.getHiddenItems();
        return HomeTab(
          key: const ValueKey('page_0'),
          colors: c,
          selectedSemester: widget.storage.selectedSemester,
          firstSyncedSubject: widget.storage.getFirstSyncedSubjectName(),
          visibleExamCount: exams.where((e) => !e.isPast()).length,
          studentDisplayName: widget.storage.getDisplayStudentName(),
          avatarPath: widget.storage.avatarPath,
          allItems: _homeItems,
          pinnedIds: pinned,
          hiddenIds: hidden,
          onBrandTap: _openQuickMenu,
          onThemeToggle: widget.onToggleTheme,
          onSemesterTap: _pickSemester,
          onAvatarTap: _onPickAvatar,
          onOpenPage: (idx) => setState(() => _currentPage = idx),
          onOpenItem: _openHomeItem,
          onItemLongPress: (item) {
            final isPinned = pinned.contains(item.id);
            showHomeItemContextSheet(
              context: context,
              colors: c,
              item: item,
              isPinned: isPinned,
              onTogglePin: () async {
                final next = widget.storage.getPinnedItems();
                if (isPinned) {
                  next.remove(item.id);
                } else {
                  next.add(item.id);
                }
                await widget.storage.savePinnedItems(next);
                if (!mounted) return;
                setState(() {});
                _showSnack(
                  isPinned ? 'Đã bỏ ghim' : 'Đã ghim lên Yêu thích',
                );
              },
              onHide: () async {
                final nextHidden = widget.storage.getHiddenItems()..add(item.id);
                final nextPinned = widget.storage.getPinnedItems()
                  ..remove(item.id);
                await widget.storage.saveHiddenItems(nextHidden);
                await widget.storage.savePinnedItems(nextPinned);
                if (!mounted) return;
                setState(() {});
                _showSnack(
                  'Đã ẩn "${item.title}". Có thể khôi phục trong Thông tin cá nhân.',
                );
              },
            );
          },
        );
    }
  }

  @override
  Widget build(BuildContext context) {
    final c = widget.colors;
    final activeNavIdx = (_currentPage >= 0 && _currentPage <= 3)
        ? _currentPage
        : 0;

    return PopScope(
      canPop: false,
      onPopInvokedWithResult: (didPop, _) {
        if (didPop) return;
        _handleBackPressed();
      },
      child: Scaffold(
        backgroundColor: c.bg,
        body: Stack(
          children: [
            Positioned.fill(
              child: AnimatedSwitcher(
                duration: const Duration(milliseconds: 200),
                transitionBuilder: (child, anim) => FadeTransition(
                  opacity: anim,
                  child: SlideTransition(
                    position: Tween<Offset>(
                      begin: const Offset(0, 0.02),
                      end: Offset.zero,
                    ).animate(anim),
                    child: child,
                  ),
                ),
                child: _buildActivePage(),
              ),
            ),
            Positioned(
              left: 0,
              right: 0,
              bottom: 0,
              child: LiquidGlassBottomNav(
                colors: c,
                activeIndex: activeNavIdx,
                onTabSelected: (idx) => setState(() => _currentPage = idx),
                onSearchTap: _openSearchSheet,
              ),
            ),
            if (_webOverlay != null)
              Positioned.fill(
                child: InlineWebViewOverlay(
                  colors: c,
                  url: _webOverlay!.url,
                  title: _webOverlay!.title,
                  portalService: _portal,
                  isEvaluation: _webOverlay!.isEvaluation,
                  primaryActionLabel: _webOverlay!.primaryActionLabel,
                  onPrimaryAction: _webOverlay!.onPrimaryAction,
                  handle: _webViewHandle,
                  onClose: () => setState(() => _webOverlay = null),
                ),
              ),
          ],
        ),
      ),
    );
  }
}

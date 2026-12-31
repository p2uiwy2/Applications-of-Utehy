import 'dart:io';
import 'package:material_ui/material_ui.dart';

/// Attio Minimalist design tokens matching the original Kotlin app.
/// Light: bg #F7F7F8, card #FFFFFF, border ~6% black (#0F000000)
/// Dark:  bg #0A0A0C, card #161618, border ~8% white (#14FFFFFF)
class AttioColors {
  const AttioColors({required this.isDark});

  final bool isDark;

  // Accent palette
  static const Color blue = Color(0xFF2F6FED);
  static const Color classBlue = Color(0xFF2563EB);
  static const Color royalBlue = Color(0xFF3B82F6);
  static const Color orange = Color(0xFFF97316);
  static const Color sky = Color(0xFF0EA5E9);
  static const Color purple = Color(0xFF8B5CF6);
  static const Color teal = Color(0xFF0D9488);
  static const Color examRed = Color(0xFFDC2626);

  Color get bg => isDark ? const Color(0xFF0A0A0C) : const Color(0xFFF7F7F8);
  Color get surface =>
      isDark ? const Color(0xFF161618) : const Color(0xFFFFFFFF);
  Color get surfaceElevated =>
      isDark ? const Color(0xFF1E1E22) : const Color(0xFFFFFFFF);
  Color get border =>
      isDark ? const Color(0x14FFFFFF) : const Color(0x0F000000);
  Color get divider =>
      isDark ? const Color(0x12FFFFFF) : const Color(0x0D000000);
  Color get ink => isDark ? const Color(0xFFF5F5F7) : const Color(0xFF111114);
  Color get muted => isDark ? const Color(0xFF9898A0) : const Color(0xFF6B7280);
  Color get subtle =>
      isDark ? const Color(0xFF6E6E77) : const Color(0xFF9CA3AF);
  Color get pillBg =>
      isDark ? const Color(0xFF1F1F23) : const Color(0xFFECECEE);
  Color get logoBg =>
      isDark ? const Color(0xFFFFFFFF) : const Color(0xFF111114);
  Color get logoInk =>
      isDark ? const Color(0xFF111114) : const Color(0xFFFFFFFF);

  // Liquid Glass floating bottom nav
  Color get glassBg =>
      isDark ? const Color(0xCC1A1A1E) : const Color(0xCCF7F7F9);
  Color get glassBorder =>
      isDark ? const Color(0x28FFFFFF) : const Color(0x1E000000);
  Color get glassActivePill =>
      isDark ? const Color(0x26FFFFFF) : const Color(0x14000000);
  Color get ripple =>
      isDark ? const Color(0x22FFFFFF) : const Color(0x12000000);

  Color softTint(Color light, Color dark) => isDark ? dark : light;

  Color get softPurple =>
      softTint(const Color(0xFFEEEBFF), const Color(0xFF251E40));
  Color get softNeutral =>
      softTint(const Color(0xFFF1F2F4), const Color(0xFF232328));
  Color get softOrange =>
      softTint(const Color(0xFFFFF1E6), const Color(0xFF332114));
  Color get softTeal =>
      softTint(const Color(0xFFE6F4F1), const Color(0xFF132926));
  Color get softRed =>
      softTint(const Color(0xFFFEE2E2), const Color(0xFF331818));
  Color get softBlue =>
      softTint(const Color(0xFFEFF6FF), const Color(0xFF172554));

  ThemeData toThemeData() {
    return ThemeData(
      useMaterial3: true,
      brightness: isDark ? Brightness.dark : Brightness.light,
      scaffoldBackgroundColor: bg,
      colorScheme: ColorScheme(
        brightness: isDark ? Brightness.dark : Brightness.light,
        primary: blue,
        onPrimary: Colors.white,
        secondary: teal,
        onSecondary: Colors.white,
        error: examRed,
        onError: Colors.white,
        surface: surface,
        onSurface: ink,
      ),
      dividerColor: divider,
      splashColor: ripple,
      highlightColor: ripple.withValues(alpha: 0.06),
      dialogTheme: DialogThemeData(
        backgroundColor: surfaceElevated,
        shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(20)),
      ),
      bottomSheetTheme: BottomSheetThemeData(
        backgroundColor: bg,
        modalBackgroundColor: bg,
        shape: const RoundedRectangleBorder(
          borderRadius: BorderRadius.vertical(top: Radius.circular(24)),
        ),
      ),
    );
  }
}

class AttioSquircleIcon extends StatelessWidget {
  const AttioSquircleIcon({
    super.key,
    required this.icon,
    required this.bgColor,
    this.iconColor = Colors.white,
    this.size = 30,
    this.iconSize = 16,
    this.radius = 8,
  });

  final IconData icon;
  final Color bgColor;
  final Color iconColor;
  final double size;
  final double iconSize;
  final double radius;

  @override
  Widget build(BuildContext context) {
    return Container(
      width: size,
      height: size,
      decoration: BoxDecoration(
        color: bgColor,
        borderRadius: BorderRadius.circular(radius),
      ),
      alignment: Alignment.center,
      child: Icon(icon, color: iconColor, size: iconSize),
    );
  }
}

class AttioCard extends StatelessWidget {
  const AttioCard({
    super.key,
    required this.colors,
    required this.child,
    this.radius = 16,
    this.padding,
    this.borderColor,
    this.fillColor,
  });

  final AttioColors colors;
  final Widget child;
  final double radius;
  final EdgeInsetsGeometry? padding;
  final Color? borderColor;
  final Color? fillColor;

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: padding,
      decoration: BoxDecoration(
        color: fillColor ?? colors.surface,
        borderRadius: BorderRadius.circular(radius),
        border: Border.all(color: borderColor ?? colors.border, width: 1),
      ),
      clipBehavior: Clip.antiAlias,
      child: child,
    );
  }
}

class AttioSectionLabel extends StatelessWidget {
  const AttioSectionLabel({
    super.key,
    required this.text,
    required this.colors,
    this.topPadding = 18,
  });

  final String text;
  final AttioColors colors;
  final double topPadding;

  @override
  Widget build(BuildContext context) {
    return Padding(
      padding: EdgeInsets.fromLTRB(2, topPadding, 0, 10),
      child: Text(
        text,
        style: TextStyle(
          fontSize: 13.5,
          fontWeight: FontWeight.w500,
          color: colors.muted,
        ),
      ),
    );
  }
}

class AttioHairlineDivider extends StatelessWidget {
  const AttioHairlineDivider({
    super.key,
    required this.colors,
    this.indent = 56,
  });

  final AttioColors colors;
  final double indent;

  @override
  Widget build(BuildContext context) {
    return Padding(
      padding: EdgeInsets.only(left: indent),
      child: Container(height: 1, color: colors.divider),
    );
  }
}

class ProfileAvatar extends StatelessWidget {
  const ProfileAvatar({
    super.key,
    required this.colors,
    required this.avatarPath,
    required this.displayName,
    this.size = 34,
    this.onTap,
    this.showEditBadge = false,
  });

  final AttioColors colors;
  final String avatarPath;
  final String displayName;
  final double size;
  final VoidCallback? onTap;
  final bool showEditBadge;

  String get _initial {
    final trimmed = displayName.trim();
    if (trimmed.isEmpty || trimmed == 'Chưa đăng nhập') return 'U';
    final parts = trimmed.split(RegExp(r'\s+'));
    final lastWord = parts.last;
    return lastWord.isNotEmpty ? lastWord[0].toUpperCase() : 'U';
  }

  @override
  Widget build(BuildContext context) {
    final hasFile = avatarPath.isNotEmpty && File(avatarPath).existsSync();
    final avatar = Container(
      width: size,
      height: size,
      decoration: BoxDecoration(
        shape: BoxShape.circle,
        color: colors.logoBg,
        border: Border.all(color: colors.border, width: 1.2),
      ),
      clipBehavior: Clip.antiAlias,
      alignment: Alignment.center,
      child: hasFile
          ? Image.file(
              File(avatarPath),
              width: size,
              height: size,
              fit: BoxFit.cover,
              errorBuilder: (_, _, _) => _fallbackLetter(),
            )
          : _fallbackLetter(),
    );

    final widgetWithBadge = showEditBadge
        ? Stack(
            clipBehavior: Clip.none,
            children: [
              avatar,
              Positioned(
                right: -2,
                bottom: -2,
                child: Container(
                  width: size * 0.34,
                  height: size * 0.34,
                  decoration: BoxDecoration(
                    color: AttioColors.blue,
                    shape: BoxShape.circle,
                    border: Border.all(color: colors.surface, width: 2),
                  ),
                  child: Icon(
                    Icons.camera_alt_rounded,
                    size: size * 0.18,
                    color: Colors.white,
                  ),
                ),
              ),
            ],
          )
        : avatar;

    if (onTap == null) return widgetWithBadge;
    return InkWell(
      onTap: onTap,
      customBorder: const CircleBorder(),
      child: widgetWithBadge,
    );
  }

  Widget _fallbackLetter() => Text(
        _initial,
        style: TextStyle(
          fontSize: size * 0.42,
          fontWeight: FontWeight.w800,
          color: colors.logoInk,
        ),
      );
}

import 'dart:convert';
import 'package:http/http.dart' as http;
import 'package:package_info_plus/package_info_plus.dart';

class AppUpdateInfo {
  const AppUpdateInfo({
    required this.versionCode,
    required this.versionName,
    required this.note,
    required this.downloadUrl,
  });

  final int versionCode;
  final String versionName;
  final String note;
  final String downloadUrl;
}

class UpdateService {
  const UpdateService._();

  static const String _versionJsonUrl =
      'https://raw.githubusercontent.com/p2uiwy2/Applications-of-Utehy/main/version.json';

  static Future<AppUpdateInfo?> checkForUpdate() async {
    try {
      final res = await http
          .get(Uri.parse(_versionJsonUrl))
          .timeout(const Duration(seconds: 6));
      if (res.statusCode != 200) return null;

      final json = jsonDecode(utf8.decode(res.bodyBytes));
      if (json is! Map) return null;

      final latestCode = (json['versionCode'] is int)
          ? json['versionCode'] as int
          : int.tryParse(json['versionCode']?.toString() ?? '') ?? 0;
      final latestName = (json['versionName'] ?? '').toString().trim();
      final note = (json['note'] ?? 'Có phiên bản mới.').toString().trim();
      final url = (json['url'] ?? '').toString().trim();

      final info = await PackageInfo.fromPlatform();
      final currentCode = int.tryParse(info.buildNumber) ?? 0;

      if (latestCode > currentCode && url.isNotEmpty) {
        return AppUpdateInfo(
          versionCode: latestCode,
          versionName: latestName,
          note: note,
          downloadUrl: url,
        );
      }
      return null;
    } catch (_) {
      return null;
    }
  }
}

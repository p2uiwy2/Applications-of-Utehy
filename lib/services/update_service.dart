import 'dart:convert';
import 'dart:io';
import 'package:dio/dio.dart';
import 'package:open_filex/open_filex.dart';
import 'package:package_info_plus/package_info_plus.dart';
import 'package:path_provider/path_provider.dart';
import 'package:permission_handler/permission_handler.dart';

class AppUpdateInfo {
  const AppUpdateInfo({
    required this.tagName,
    required this.versionName,
    required this.changelog,
    required this.downloadUrl,
    this.fileName = 'app-release.apk',
  });

  final String tagName;
  final String versionName;
  final String changelog;
  final String downloadUrl;
  final String fileName;

  Map<String, dynamic> toJson() => {
        'tagName': tagName,
        'versionName': versionName,
        'changelog': changelog,
        'downloadUrl': downloadUrl,
        'fileName': fileName,
      };

  String toJsonString() => jsonEncode(toJson());

  static AppUpdateInfo? fromJsonString(String? raw) {
    if (raw == null || raw.trim().isEmpty) return null;
    try {
      final map = jsonDecode(raw);
      if (map is Map<String, dynamic>) {
        final url = (map['downloadUrl'] ?? '').toString().trim();
        if (url.isEmpty) return null;
        return AppUpdateInfo(
          tagName: (map['tagName'] ?? '').toString(),
          versionName: (map['versionName'] ?? '').toString(),
          changelog: (map['changelog'] ?? '').toString(),
          downloadUrl: url,
          fileName: (map['fileName'] ?? 'app-release.apk').toString(),
        );
      }
    } catch (_) {}
    return null;
  }
}

class UpdateService {
  const UpdateService._();

  static const String _latestReleaseApi =
      'https://api.github.com/repos/p2uiwy2/Applications-of-Utehy/releases/latest';

  static List<int> _parseVersionNumbers(String raw) {
    final cleaned = raw.trim().replaceFirst(RegExp(r'^[^0-9]*'), '');
    final matches = RegExp(r'\d+').allMatches(cleaned);
    return matches.map((m) => int.tryParse(m.group(0)!) ?? 0).toList();
  }

  static bool isNewerVersion(String remoteTag, String currentVersion) {
    final remoteParts = _parseVersionNumbers(remoteTag);
    final currentParts = _parseVersionNumbers(currentVersion);
    if (remoteParts.isEmpty) return false;

    final maxLen = remoteParts.length > currentParts.length
        ? remoteParts.length
        : currentParts.length;
    for (var i = 0; i < maxLen; i++) {
      final r = i < remoteParts.length ? remoteParts[i] : 0;
      final c = i < currentParts.length ? currentParts[i] : 0;
      if (r > c) return true;
      if (r < c) return false;
    }
    return false;
  }

  static Future<AppUpdateInfo?> checkForUpdate() async {
    try {
      final dio = Dio(
        BaseOptions(
          connectTimeout: const Duration(seconds: 8),
          receiveTimeout: const Duration(seconds: 8),
          headers: {'Accept': 'application/vnd.github+json'},
        ),
      );
      final res = await dio.get<Map<String, dynamic>>(_latestReleaseApi);
      if (res.statusCode != 200 || res.data == null) return null;

      final data = res.data!;
      final tagName = (data['tag_name'] ?? '').toString().trim();
      final changelog = (data['body'] ?? 'Có phiên bản mới sẵn sàng cài đặt.')
          .toString()
          .trim();

      var apkUrl = '';
      var apkName = 'app-release.apk';
      final assets = data['assets'];
      if (assets is List) {
        for (final asset in assets) {
          if (asset is Map) {
            final name = (asset['name'] ?? '').toString();
            final url = (asset['browser_download_url'] ?? '').toString().trim();
            if (name.toLowerCase().endsWith('.apk') && url.isNotEmpty) {
              apkUrl = url;
              apkName = name;
              break;
            }
          }
        }
      }

      if (tagName.isEmpty || apkUrl.isEmpty) return null;

      final info = await PackageInfo.fromPlatform();
      final currentVer = info.version.trim();
      if (!isNewerVersion(tagName, currentVer)) return null;

      final cleanVersionName =
          tagName.replaceFirst(RegExp(r'^[^0-9]*'), '').trim();
      return AppUpdateInfo(
        tagName: tagName,
        versionName: cleanVersionName.isNotEmpty ? cleanVersionName : tagName,
        changelog: changelog,
        downloadUrl: apkUrl,
        fileName: apkName,
      );
    } catch (_) {
      return null;
    }
  }

  static Future<String?> downloadAndInstallApk(
    AppUpdateInfo info, {
    required void Function(int received, int total, double bytesPerSec)
        onProgress,
    CancelToken? cancelToken,
  }) async {
    try {
      if (Platform.isAndroid) {
        var status = await Permission.requestInstallPackages.status;
        if (!status.isGranted) {
          status = await Permission.requestInstallPackages.request();
        }
        if (!status.isGranted) {
          if (status.isPermanentlyDenied) {
            await openAppSettings();
          }
          return 'Vui lòng bật quyền "Cài đặt ứng dụng không rõ nguồn gốc" cho Hyute rồi nhấn "Tải & Cài đặt ngay" lại.';
        }
      }

      final tempDir = await getTemporaryDirectory();
      final savePath = '${tempDir.path}/${info.fileName}';
      final file = File(savePath);
      if (await file.exists()) {
        await file.delete();
      }

      final dio = Dio(
        BaseOptions(
          connectTimeout: const Duration(seconds: 15),
          receiveTimeout: const Duration(minutes: 5),
          followRedirects: true,
          maxRedirects: 5,
        ),
      );

      final stopwatch = Stopwatch()..start();
      var lastBytes = 0;
      var lastMs = 0;
      var currentSpeed = 0.0;

      await dio.download(
        info.downloadUrl,
        savePath,
        cancelToken: cancelToken,
        onReceiveProgress: (received, total) {
          final elapsedMs = stopwatch.elapsedMilliseconds;
          final deltaMs = elapsedMs - lastMs;
          if (deltaMs >= 300) {
            final deltaBytes = received - lastBytes;
            currentSpeed = (deltaBytes * 1000.0) / deltaMs;
            lastBytes = received;
            lastMs = elapsedMs;
          }
          onProgress(received, total, currentSpeed);
        },
      );

      if (!await file.exists() || await file.length() == 0) {
        return 'File APK tải về bị lỗi hoặc trống. Vui lòng thử lại.';
      }

      final result = await OpenFilex.open(
        savePath,
        type: 'application/vnd.android.package-archive',
      );
      if (result.type != ResultType.done) {
        return 'Không mở được trình cài đặt APK: ${result.message}';
      }
      return null;
    } on DioException catch (e) {
      if (CancelToken.isCancel(e)) {
        return 'Đã hủy tải bản cập nhật.';
      }
      return 'Lỗi tải bản cập nhật: ${e.message ?? 'Kiểm tra kết nối mạng'}';
    } catch (e) {
      return 'Không thể cập nhật: $e';
    }
  }
}

import 'package:dio/dio.dart';
import 'package:material_ui/material_ui.dart';
import '../services/update_service.dart';
import '../theme/attio_theme.dart';

Future<void> showAppUpdateDialog({
  required BuildContext context,
  required AttioColors colors,
  required AppUpdateInfo info,
}) {
  return showDialog<void>(
    context: context,
    barrierDismissible: false,
    builder: (ctx) => _UpdateDialog(colors: colors, info: info),
  );
}

class _UpdateDialog extends StatefulWidget {
  const _UpdateDialog({required this.colors, required this.info});

  final AttioColors colors;
  final AppUpdateInfo info;

  @override
  State<_UpdateDialog> createState() => _UpdateDialogState();
}

class _UpdateDialogState extends State<_UpdateDialog> {
  bool _isDownloading = false;
  int _received = 0;
  int _total = 0;
  double _speedBps = 0;
  String? _errorMsg;
  CancelToken? _cancelToken;

  String _formatBytes(int bytes) {
    if (bytes <= 0) return '0 B';
    const kb = 1024.0;
    const mb = kb * 1024.0;
    if (bytes >= mb) return '${(bytes / mb).toStringAsFixed(1)} MB';
    return '${(bytes / kb).toStringAsFixed(0)} KB';
  }

  String _formatSpeed(double bps) {
    if (bps <= 0) return '...';
    const kb = 1024.0;
    const mb = kb * 1024.0;
    if (bps >= mb) return '${(bps / mb).toStringAsFixed(1)} MB/s';
    return '${(bps / kb).toStringAsFixed(0)} KB/s';
  }

  Future<void> _startDownload() async {
    final token = CancelToken();
    setState(() {
      _isDownloading = true;
      _errorMsg = null;
      _received = 0;
      _total = 0;
      _speedBps = 0;
      _cancelToken = token;
    });

    final err = await UpdateService.downloadAndInstallApk(
      widget.info,
      cancelToken: token,
      onProgress: (r, t, speed) {
        if (!mounted) return;
        setState(() {
          _received = r;
          _total = t;
          _speedBps = speed;
        });
      },
    );

    if (!mounted) return;
    if (err != null) {
      setState(() {
        _isDownloading = false;
        _errorMsg = err;
      });
    } else {
      Navigator.of(context).pop();
    }
  }

  @override
  Widget build(BuildContext context) {
    final c = widget.colors;
    final progress = (_total > 0) ? (_received / _total).clamp(0.0, 1.0) : null;
    final pct = (_total > 0) ? ((_received * 100) / _total).round() : 0;

    return AlertDialog(
      backgroundColor: c.surfaceElevated,
      title: Row(
        children: [
          AttioSquircleIcon(
            icon: Icons.system_update_rounded,
            bgColor: AttioColors.blue,
            size: 32,
            iconSize: 18,
            radius: 9,
          ),
          const SizedBox(width: 10),
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(
                  'Phiên bản mới ${widget.info.versionName}',
                  style: TextStyle(
                    fontSize: 16.5,
                    fontWeight: FontWeight.w700,
                    color: c.ink,
                  ),
                ),
                Text(
                  widget.info.tagName,
                  style: TextStyle(fontSize: 11.5, color: c.muted),
                ),
              ],
            ),
          ),
        ],
      ),
      content: Column(
        mainAxisSize: MainAxisSize.min,
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          ConstrainedBox(
            constraints: const BoxConstraints(maxHeight: 190),
            child: SingleChildScrollView(
              child: Text(
                widget.info.changelog,
                style: TextStyle(fontSize: 13, color: c.muted, height: 1.4),
              ),
            ),
          ),
          if (_isDownloading) ...[
            const SizedBox(height: 16),
            ClipRRect(
              borderRadius: BorderRadius.circular(6),
              child: LinearProgressIndicator(
                value: progress,
                minHeight: 7,
                backgroundColor: c.pillBg,
                valueColor:
                    const AlwaysStoppedAnimation<Color>(AttioColors.blue),
              ),
            ),
            const SizedBox(height: 8),
            Row(
              mainAxisAlignment: MainAxisAlignment.spaceBetween,
              children: [
                Text(
                  _total > 0
                      ? '$pct% · ${_formatBytes(_received)} / ${_formatBytes(_total)}'
                      : 'Đang kết nối...',
                  style: TextStyle(
                    fontSize: 12,
                    fontWeight: FontWeight.w600,
                    color: c.ink,
                  ),
                ),
                Text(
                  _formatSpeed(_speedBps),
                  style: TextStyle(fontSize: 12, color: c.muted),
                ),
              ],
            ),
          ],
          if (_errorMsg != null) ...[
            const SizedBox(height: 12),
            Text(
              _errorMsg!,
              style: const TextStyle(
                fontSize: 12.5,
                color: AttioColors.examRed,
                fontWeight: FontWeight.w600,
              ),
            ),
          ],
        ],
      ),
      actions: _isDownloading
          ? [
              TextButton(
                onPressed: () => _cancelToken?.cancel(),
                child: Text('Hủy tải', style: TextStyle(color: c.muted)),
              ),
            ]
          : [
              TextButton(
                onPressed: () => Navigator.of(context).pop(),
                child: Text('Để sau', style: TextStyle(color: c.muted)),
              ),
              ElevatedButton(
                onPressed: _startDownload,
                style: ElevatedButton.styleFrom(
                  backgroundColor: AttioColors.blue,
                  foregroundColor: Colors.white,
                  elevation: 0,
                  shape: RoundedRectangleBorder(
                    borderRadius: BorderRadius.circular(10),
                  ),
                ),
                child: const Text('Tải & Cài đặt ngay'),
              ),
            ],
    );
  }
}

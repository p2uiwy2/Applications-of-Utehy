import 'package:flutter/services.dart';
import 'package:material_ui/material_ui.dart';
import 'package:webview_flutter/webview_flutter.dart';
import '../services/utehy_portal_service.dart';
import '../theme/attio_theme.dart';

/// Controller exposed to MainShellScreen so PopScope can ask the active
/// inline WebView overlay to navigate back or close cleanly.
class InlineWebViewHandle {
  Future<bool> Function()? canGoBack;
  Future<void> Function()? goBack;
}

/// Inline WebView overlay sharing session cookies via WebViewCookieManager.
/// Supports both:
/// - Course evaluation / survey mode (`isEvaluation: true`) with "Hoàn tất & Đồng bộ lại điểm"
/// - General portal / news / web-login mode (`onCaptureCookiesAndSync` optional)
class InlineWebViewOverlay extends StatefulWidget {
  const InlineWebViewOverlay({
    super.key,
    required this.colors,
    required this.url,
    required this.title,
    required this.portalService,
    required this.onClose,
    this.isEvaluation = false,
    this.primaryActionLabel,
    this.onPrimaryAction,
    this.handle,
  });

  final AttioColors colors;
  final String url;
  final String title;
  final UtehyPortalService portalService;
  final VoidCallback onClose;
  final bool isEvaluation;
  final String? primaryActionLabel;
  final Future<void> Function(String cookieHeader)? onPrimaryAction;
  final InlineWebViewHandle? handle;

  @override
  State<InlineWebViewOverlay> createState() => _InlineWebViewOverlayState();
}

class _InlineWebViewOverlayState extends State<InlineWebViewOverlay> {
  static const MethodChannel _cookieChannel =
      MethodChannel('vn.edu.utehy.utehy_app/cookies');

  WebViewController? _controller;
  double _progress = 0;
  bool _ready = false;

  @override
  void initState() {
    super.initState();
    _initWebView();
  }

  Future<void> _initWebView() async {
    // Push all http-session cookies into native WebView cookie store first
    await widget.portalService.syncCookiesToWebView();

    final controller = WebViewController()
      ..setJavaScriptMode(JavaScriptMode.unrestricted)
      ..setBackgroundColor(widget.colors.bg)
      ..setNavigationDelegate(
        NavigationDelegate(
          onProgress: (p) {
            if (!mounted) return;
            setState(() => _progress = p / 100.0);
          },
          onPageFinished: (_) async {
            // Keep cookie jar updated in case WebView refreshed session cookies
            await _syncCookiesBackQuietly();
          },
        ),
      )
      ..loadRequest(Uri.parse(widget.url));

    widget.handle?.canGoBack = controller.canGoBack;
    widget.handle?.goBack = controller.goBack;

    if (!mounted) return;
    setState(() {
      _controller = controller;
      _ready = true;
    });
  }

  Future<String> _readAllCookies() async {
    final parts = <String>[];
    try {
      final nativeCookies = await _cookieChannel.invokeMethod<String>(
        'getCookies',
        {'url': UtehyPortalService.baseUrl},
      );
      if (nativeCookies != null && nativeCookies.trim().isNotEmpty) {
        parts.add(nativeCookies.trim());
      }
    } catch (_) {}

    final c = _controller;
    if (c != null) {
      try {
        final raw = await c.runJavaScriptReturningResult('document.cookie');
        var str = raw.toString().trim();
        if (str.startsWith('"') && str.endsWith('"') && str.length >= 2) {
          str = str.substring(1, str.length - 1);
        }
        if (str.isNotEmpty && str != 'null') {
          parts.add(str);
        }
      } catch (_) {}
    }

    return parts.join('; ');
  }

  Future<void> _syncCookiesBackQuietly() async {
    final cookieStr = await _readAllCookies();
    if (cookieStr.isNotEmpty) {
      await widget.portalService.mergeCookieHeader(cookieStr);
    }
  }

  @override
  void dispose() {
    widget.handle?.canGoBack = null;
    widget.handle?.goBack = null;
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final c = widget.colors;
    final primaryText = widget.primaryActionLabel ??
        (widget.isEvaluation ? 'Hoàn tất & Đồng bộ lại điểm' : null);

    return ColoredBox(
      color: c.bg,
      child: SafeArea(
        child: Column(
          children: [
            Container(
              padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 8),
              decoration: BoxDecoration(
                color: c.surface,
                border: Border(bottom: BorderSide(color: c.divider, width: 1)),
              ),
              child: Row(
                children: [
                  TextButton.icon(
                    onPressed: widget.onClose,
                    icon: Icon(Icons.close_rounded, size: 18, color: c.muted),
                    label: Text(
                      'Đóng',
                      style: TextStyle(
                        fontSize: 13.5,
                        fontWeight: FontWeight.w600,
                        color: c.muted,
                      ),
                    ),
                    style: TextButton.styleFrom(
                      padding: const EdgeInsets.symmetric(
                        horizontal: 8,
                        vertical: 6,
                      ),
                      minimumSize: Size.zero,
                      tapTargetSize: MaterialTapTargetSize.shrinkWrap,
                    ),
                  ),
                  const SizedBox(width: 6),
                  Expanded(
                    child: Text(
                      widget.title,
                      maxLines: 1,
                      overflow: TextOverflow.ellipsis,
                      style: TextStyle(
                        fontSize: 13.5,
                        fontWeight: FontWeight.w700,
                        color: c.ink,
                      ),
                    ),
                  ),
                  if (primaryText != null && widget.onPrimaryAction != null) ...[
                    const SizedBox(width: 8),
                    ElevatedButton(
                      onPressed: () async {
                        final cookieStr = await _readAllCookies();
                        await widget.onPrimaryAction!(cookieStr);
                      },
                      style: ElevatedButton.styleFrom(
                        backgroundColor: AttioColors.teal,
                        foregroundColor: Colors.white,
                        elevation: 0,
                        padding: const EdgeInsets.symmetric(
                          horizontal: 12,
                          vertical: 8,
                        ),
                        minimumSize: Size.zero,
                        tapTargetSize: MaterialTapTargetSize.shrinkWrap,
                        shape: RoundedRectangleBorder(
                          borderRadius: BorderRadius.circular(16),
                        ),
                      ),
                      child: Text(
                        primaryText,
                        style: const TextStyle(
                          fontSize: 12,
                          fontWeight: FontWeight.w700,
                        ),
                      ),
                    ),
                  ],
                ],
              ),
            ),
            if (_progress < 1.0)
              LinearProgressIndicator(
                value: _progress > 0 ? _progress : null,
                minHeight: 2,
                color: AttioColors.blue,
                backgroundColor: c.divider,
              ),
            Expanded(
              child: _ready && _controller != null
                  ? WebViewWidget(controller: _controller!)
                  : Center(
                      child: CircularProgressIndicator(color: AttioColors.blue),
                    ),
            ),
          ],
        ),
      ),
    );
  }
}

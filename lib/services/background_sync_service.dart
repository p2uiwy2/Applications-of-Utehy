import 'package:connectivity_plus/connectivity_plus.dart';
import 'package:material_ui/material_ui.dart';
import 'package:workmanager/workmanager.dart';
import 'storage_service.dart';
import 'update_service.dart';
import 'utehy_portal_service.dart';

@pragma('vm:entry-point')
void callbackDispatcher() {
  Workmanager().executeTask((task, inputData) async {
    try {
      WidgetsFlutterBinding.ensureInitialized();
      final storage = await StorageService.init();
      if (!storage.autoSyncEnabled) return true;

      final conn = await Connectivity().checkConnectivity();
      if (!conn.contains(ConnectivityResult.wifi)) return true;

      final (u, p) = storage.getCredentials();
      if ((u.isNotEmpty && p.isNotEmpty) || storage.getCookies().isNotEmpty) {
        final portal = UtehyPortalService(storage: storage);
        try {
          await portal.syncAll(username: u, password: p);
        } finally {
          portal.dispose();
        }
      }

      final updateInfo = await UpdateService.checkForUpdate();
      if (updateInfo != null) {
        await storage.setPendingUpdateJson(updateInfo.toJsonString());
      }
    } catch (_) {}
    return true;
  });
}

class BackgroundSyncService {
  const BackgroundSyncService._();

  static const String uniqueTaskName = 'utehy_periodic_wifi_sync';
  static const String taskName = 'utehyPeriodicWifiSyncTask';
  static bool _initialized = false;

  static Future<void> initializeAndConfigure({required bool enabled}) async {
    try {
      if (!_initialized) {
        await Workmanager().initialize(callbackDispatcher);
        _initialized = true;
      }
      if (enabled) {
        await Workmanager().registerPeriodicTask(
          uniqueTaskName,
          taskName,
          frequency: const Duration(hours: 3),
          constraints: Constraints(networkType: NetworkType.unmetered),
          existingWorkPolicy: ExistingPeriodicWorkPolicy.keep,
        );
      } else {
        await Workmanager().cancelByUniqueName(uniqueTaskName);
      }
    } catch (_) {}
  }
}

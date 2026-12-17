import 'dart:async';
import 'dart:io';

import 'package:flutter/foundation.dart';
import 'package:localsend_app/util/native/channel/android_channel.dart';
import 'package:localsend_app/util/native/platform_check.dart';
import 'package:localsend_isolates/model/dto/file_dto.dart';
import 'package:localsend_isolates/util/file_size_helper.dart';
import 'package:logging/logging.dart';
import 'package:window_manager/window_manager.dart';

final _logger = Logger('BackgroundNotification');

/// Tracks whether the Flutter UI is currently in the foreground (used primarily on Android).
bool isAppInForeground = true;

/// Returns true if the app is currently hidden/minimized or in the background.
Future<bool> isAppInBackground() async {
  if (checkPlatform([TargetPlatform.android, TargetPlatform.iOS])) {
    return !isAppInForeground;
  }
  if (checkPlatformIsDesktop()) {
    try {
      return await windowManager.isMinimized() || !(await windowManager.isVisible()) || !(await windowManager.isFocused());
    } catch (_) {
      return false;
    }
  }
  return false;
}

Future<void> notifyIncomingRequest({
  required String sessionId,
  required String senderAlias,
  required List<FileDto> files,
}) async {
  final totalSize = files.fold<int>(0, (sum, f) => sum + f.size);
  final summary = files.length == 1
      ? '${files.first.fileName} (${totalSize.asReadableFileSize})'
      : '${files.length} files (${totalSize.asReadableFileSize})';

  if (checkPlatform([TargetPlatform.android])) {
    await showIncomingRequestNotificationAndroid(
      sessionId: sessionId,
      senderAlias: senderAlias,
      summary: summary,
    );
  } else if (checkPlatform([TargetPlatform.windows])) {
    unawaited(_showWindowsToast(title: 'Incoming from $senderAlias', body: summary));
  } else if (checkPlatform([TargetPlatform.linux])) {
    unawaited(_showLinuxNotification(title: 'Incoming from $senderAlias', body: summary));
  }
}

Future<void> cancelIncomingRequestNotification() async {
  if (checkPlatform([TargetPlatform.android])) {
    await cancelIncomingRequestNotificationAndroid();
  }
}

Future<void> notifyIncomingMessage({
  required String senderAlias,
  required String message,
}) async {
  if (checkPlatform([TargetPlatform.android])) {
    await showMessageNotificationAndroid(
      senderAlias: senderAlias,
      message: message,
    );
  } else if (checkPlatform([TargetPlatform.windows])) {
    unawaited(_showWindowsToast(title: 'Message from $senderAlias', body: message));
  } else if (checkPlatform([TargetPlatform.linux])) {
    unawaited(_showLinuxNotification(title: 'Message from $senderAlias', body: message));
  }
}

Future<void> notifyTransferComplete({
  required String senderAlias,
  required int fileCount,
  required String? firstFileName,
  required String? filePath,
  required bool savedToGallery,
}) async {
  final title = 'Received from $senderAlias';
  final locationSuffix = savedToGallery ? ' · Saved to Gallery' : '';
  final body = fileCount == 1 && firstFileName != null
      ? '$firstFileName$locationSuffix'
      : '$fileCount files saved$locationSuffix';

  if (checkPlatform([TargetPlatform.android])) {
    await showTransferCompleteNotificationAndroid(
      title: title,
      body: body,
      filePath: filePath,
      savedToGallery: savedToGallery,
    );
  } else if (checkPlatform([TargetPlatform.windows])) {
    unawaited(_showWindowsToast(title: title, body: body));
  } else if (checkPlatform([TargetPlatform.linux])) {
    unawaited(_showLinuxNotification(title: title, body: body));
  }
}

String _escapeXml(String input) {
  return input
      .replaceAll('&', '&amp;')
      .replaceAll('<', '&lt;')
      .replaceAll('>', '&gt;')
      .replaceAll('"', '&quot;')
      .replaceAll("'", '&apos;');
}

String _escapePsSingleQuoted(String input) {
  return input.replaceAll("'", "''");
}

Future<void> _showWindowsToast({required String title, required String body}) async {
  try {
    final safeTitle = _escapePsSingleQuoted(_escapeXml(title));
    final safeBody = _escapePsSingleQuoted(_escapeXml(body));
    final script = '''
[Windows.UI.Notifications.ToastNotificationManager, Windows.UI.Notifications, ContentType = WindowsRuntime] | Out-Null
[Windows.Data.Xml.Dom.XmlDocument, Windows.Data.Xml.Dom.XmlDocument, ContentType = WindowsRuntime] | Out-Null
\$xml = New-Object Windows.Data.Xml.Dom.XmlDocument
\$xml.LoadXml('<toast><visual><binding template="ToastText02"><text id="1">$safeTitle</text><text id="2">$safeBody</text></binding></visual></toast>')
\$toast = New-Object Windows.UI.Notifications.ToastNotification \$xml
[Windows.UI.Notifications.ToastNotificationManager]::CreateToastNotifier('LocalSend+').Show(\$toast)
''';
    await Process.run(
      'powershell',
      ['-NoProfile', '-NonInteractive', '-WindowStyle', 'Hidden', '-Command', script],
    );
  } catch (e) {
    _logger.warning('Failed to show Windows toast notification', e);
  }
}

Future<void> _showLinuxNotification({required String title, required String body}) async {
  try {
    await Process.run('notify-send', ['-a', 'LocalSend+', title, body]);
  } catch (e) {
    _logger.warning('Failed to show Linux notification', e);
  }
}

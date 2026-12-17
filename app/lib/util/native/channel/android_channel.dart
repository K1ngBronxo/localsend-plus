import 'package:dart_mappable/dart_mappable.dart';
import 'package:flutter/services.dart';
import 'package:logging/logging.dart';

part 'android_channel.mapper.dart';

const _methodChannel = MethodChannel('org.localsend.localsend_app/localsend');
final _logger = Logger('AndroidSaf');

/// From Android 10 and above, we need to use the Storage Access Framework (SAF) to access files due to the scoped storage.
/// SAF itself is available from Android 4.4 (API level 19).
/// We implemented our own algorithm to build encode and decode content URIs.
/// Older versions might also work but the encoded content URI is not guaranteed to work with our algorithm.
const contentUriMinSdk = 27;

Future<PickDirectoryResult?> pickDirectoryAndroid() async {
  final result = await _methodChannel.invokeMethod<Map>('pickDirectory');
  if (result == null) {
    return null;
  }

  return PickDirectoryResultMapper.fromJson({
    'directoryUri': result['directoryUri'],
    'files': (result['files'] as List).map((e) => FileInfoMapper.fromJson((e as Map).cast<String, dynamic>())).toList(),
  });
}

Future<String?> pickDirectoryPathAndroid() async {
  final result = await _methodChannel.invokeMethod<String>('pickDirectoryPath');
  return result;
}

Future<List<FileInfo>?> pickFilesAndroid() async {
  final result = await _methodChannel.invokeMethod<List>('pickFiles');
  if (result == null) {
    return null;
  }

  return result.map((e) => FileInfoMapper.fromJson((e as Map).cast<String, dynamic>())).toList();
}

/// Returns the global "Download" directory, e.g. /storage/emulated/0/Download.
Future<String?> getDownloadsDirectoryAndroid() async {
  try {
    return await _methodChannel.invokeMethod<String>('getDownloadsDirectory');
  } catch (e) {
    _logger.warning('Could not get downloads directory', e);
    return null;
  }
}

Future<bool> getSystemAnimationsStatusAndroid() async {
  return await _methodChannel.invokeMethod('isAnimationsEnabled') ?? true;
}

/// Requests the "Nearby devices" permission gating local network access on Android 17+.
/// Returns true when granted or when running on an older Android version.
Future<bool> requestLocalNetworkPermissionAndroid() async {
  try {
    return await _methodChannel.invokeMethod<bool>('requestLocalNetworkPermission') ?? false;
  } catch (e) {
    _logger.warning('Could not request local network permission', e);
    return false;
  }
}

Future<void> openContentUri({
  required String uri,
}) async {
  _logger.info('Opening content URI: $uri');
  await _methodChannel.invokeMethod('openContentUri', {
    'uri': uri,
  });
}

/// Tells MainActivity that the Dart side is now subscribed to the share_handler media stream,
/// so share intents that were held back during app start can be replayed.
Future<void> flushPendingShareIntentsAndroid() async {
  try {
    await _methodChannel.invokeMethod('shareIntentReady');
  } catch (e) {
    _logger.warning('Could not flush pending share intents', e);
  }
}

Future<void> openGallery() async {
  _logger.info('Opening gallery');
  await _methodChannel.invokeMethod('openGallery');
}

/// Registers a handler for notification button actions (Accept / Decline / Open) from Android.
void setAndroidNotificationActionHandler(Future<void> Function(Map<String, dynamic> payload) handler) {
  _methodChannel.setMethodCallHandler((call) async {
    if (call.method == 'onNotificationAction' && call.arguments is Map) {
      await handler((call.arguments as Map).cast<String, dynamic>());
    }
  });
}

Future<void> showIncomingRequestNotificationAndroid({
  required String sessionId,
  required String senderAlias,
  required String summary,
}) async {
  try {
    await _methodChannel.invokeMethod('showIncomingRequestNotification', {
      'sessionId': sessionId,
      'senderAlias': senderAlias,
      'summary': summary,
    });
  } catch (e) {
    _logger.warning('Could not show incoming request notification', e);
  }
}

Future<void> cancelIncomingRequestNotificationAndroid() async {
  try {
    await _methodChannel.invokeMethod('cancelIncomingRequestNotification');
  } catch (e) {
    _logger.warning('Could not cancel incoming request notification', e);
  }
}

Future<void> showMessageNotificationAndroid({
  required String senderAlias,
  required String message,
}) async {
  try {
    await _methodChannel.invokeMethod('showMessageNotification', {
      'senderAlias': senderAlias,
      'message': message,
    });
  } catch (e) {
    _logger.warning('Could not show message notification', e);
  }
}

Future<void> showTransferCompleteNotificationAndroid({
  required String title,
  required String body,
  required String? filePath,
  required bool savedToGallery,
}) async {
  try {
    await _methodChannel.invokeMethod('showTransferCompleteNotification', {
      'title': title,
      'body': body,
      'filePath': filePath,
      'savedToGallery': savedToGallery,
    });
  } catch (e) {
    _logger.warning('Could not show transfer complete notification', e);
  }
}

Future<bool> isIgnoringBatteryOptimizationsAndroid() async {
  try {
    return await _methodChannel.invokeMethod<bool>('isIgnoringBatteryOptimizations') ?? false;
  } catch (e) {
    _logger.warning('Could not check battery optimization status', e);
    return false;
  }
}

Future<bool> requestIgnoreBatteryOptimizationsAndroid() async {
  try {
    return await _methodChannel.invokeMethod<bool>('requestIgnoreBatteryOptimizations') ?? false;
  } catch (e) {
    _logger.warning('Could not request battery optimization exemption', e);
    return false;
  }
}

@MappableClass()
class PickDirectoryResult with PickDirectoryResultMappable {
  final String directoryUri;
  final List<FileInfo> files;

  PickDirectoryResult({
    required this.directoryUri,
    required this.files,
  });
}

@MappableClass()
class FileInfo with FileInfoMappable {
  final String name;
  final int size;
  final String uri;

  /// RFC 3339 in UTC. Null when the document provider does not know it.
  final String? lastModified;

  FileInfo({
    required this.name,
    required this.size,
    required this.uri,
    required this.lastModified,
  });
}

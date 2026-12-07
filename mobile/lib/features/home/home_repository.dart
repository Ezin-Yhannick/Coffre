import 'package:mfa_app/core/api/api_error.dart';
import 'package:mfa_app/core/api/coffre_api_client.dart';

import 'home_user_model.dart';
import '../journal/audit_entry_model.dart';

abstract class HomeRepository {
  Future<HomeUser> getUser();
  Future<CurrentDevice> getCurrentDevice();
  Future<HomeStats> getStats();
  Future<List<AuditEntry>> getRecentActivity();
}

class HomeMockRepository implements HomeRepository {
  @override
  Future<HomeUser> getUser() async {
    await Future.delayed(const Duration(milliseconds: 400));
    return const HomeUser(
      id: 'u_1',
      prenom: 'Pédro',
      nom: 'Responsable Mobile',
      email: 'pedro@coffre.app',
      avatarInitials: 'PR',
    );
  }

  @override
  Future<CurrentDevice> getCurrentDevice() async {
    await Future.delayed(const Duration(milliseconds: 400));
    return const CurrentDevice(
      name: 'Google Pixel 8',
      os: 'Android 15',
      ipMasked: '197.•••.•••.14',
      connectedAt: 'à l\'instant',
    );
  }

  @override
  Future<HomeStats> getStats() async {
    await Future.delayed(const Duration(milliseconds: 400));
    return const HomeStats(appareils: 3, connexions: 14, alertes: 2);
  }

  @override
  Future<List<AuditEntry>> getRecentActivity() async {
    await Future.delayed(const Duration(milliseconds: 400));
    return [
      AuditEntry(
        id: 'a_1',
        type: AuditType.connexion,
        label: 'Connexion réussie',
        device: 'Google Pixel 8',
        ipMasked: '197.•••.•••.14',
        date: DateTime.now().subtract(const Duration(minutes: 12)),
        ville: 'Cotonou',
      ),
      AuditEntry(
        id: 'a_2',
        type: AuditType.appareil,
        label: 'Nouvel appareil ajouté',
        device: 'Samsung Galaxy S24',
        ipMasked: '41.•••.•••.88',
        date: DateTime.now().subtract(const Duration(hours: 3)),
        ville: 'Porto-Novo',
      ),
      AuditEntry(
        id: 'a_3',
        type: AuditType.echec,
        label: 'Échec d\'authentification',
        device: 'Inconnu',
        ipMasked: '105.•••.•••.33',
        date: DateTime.now().subtract(const Duration(hours: 5)),
        ville: 'Parakou',
      ),
      AuditEntry(
        id: 'a_4',
        type: AuditType.motDePasse,
        label: 'Mot de passe modifié',
        device: 'Google Pixel 8',
        ipMasked: '197.•••.•••.14',
        date: DateTime.now().subtract(const Duration(days: 1)),
        ville: 'Cotonou',
      ),
    ];
  }
}

class HomeApiRepository implements HomeRepository {
  final CoffreApiClient api;

  HomeApiRepository({CoffreApiClient? api}) : api = api ?? CoffreApiClient();

  static AuditType _auditEventToType(String event) {
    switch (event) {
      case 'LOGIN_OK':
      case 'OTP_OK':
      case 'BACKUP_CODE_USED':
        return AuditType.connexion;
      case 'LOGIN_FAIL':
      case 'OTP_FAIL':
      case 'QR_DENIED':
      case 'BACKUP_CODE_FAILED':
        return AuditType.echec;
      case 'QR_CREATED':
      case 'QR_APPROVED':
      case 'DEVICE_ADDED':
      case 'DEVICE_REMOVED':
      case 'DEVICE_TRUSTED':
        return AuditType.appareil;
      case 'PASSWORD_CHANGED':
        return AuditType.motDePasse;
      default:
        return AuditType.connexion;
    }
  }

  static String _maskIp(String? ip) {
    if (ip == null || ip.isEmpty) return '•••.•••.•••.•••';
    final parts = ip.split('.');
    if (parts.length == 4) {
      return '${parts[0]}.•••.•••.${parts[3]}';
    }
    return '•••.•••.•••.•••';
  }

  @override
  Future<HomeUser> getUser() async {
    final data = await api.get('/me');
    if (data == null) throw const ApiError(500, 'Réponse vide');
    return HomeUser(
      id: data['id'] as String? ?? '',
      prenom: data['firstName'] as String? ?? '',
      nom: data['lastName'] as String? ?? '',
      email: data['email'] as String? ?? '',
      avatarInitials: data['avatar_initials'] as String? ??
          '${data['firstName']?.isNotEmpty == true ? data['firstName'][0] : ''}${data['lastName']?.isNotEmpty == true ? data['lastName'][0] : ''}',
    );
  }

  @override
  Future<CurrentDevice> getCurrentDevice() async {
    // Pas d'endpoint /me/device dans le contrat : on prend le premier appareil marqué current dans /me/devices.
    final data = await api.get('/me/devices');
    final items = (data?['items'] as List?) ?? const [];
    final current = items.firstWhere(
      (item) => item['current'] == true,
      orElse: () => items.isNotEmpty ? items.first : <String, dynamic>{},
    );
    return CurrentDevice(
      name: '${current['brand'] ?? ''} ${current['model'] ?? ''}'.trim().isEmpty
          ? 'Appareil inconnu'
          : '${current['brand'] ?? ''} ${current['model'] ?? ''}',
      os: current['osVersion'] as String? ?? 'Inconnu',
      ipMasked: _maskIp(current['lastIp'] as String?),
      connectedAt: current['lastSeenAt'] != null
          ? _relativeDate(DateTime.parse(current['lastSeenAt'] as String))
          : 'à l\'instant',
    );
  }

  @override
  Future<HomeStats> getStats() async {
    // Pas d'endpoint /me/stats dans le contrat : dérivé de /me/devices et /me/audit.
    final devicesData = await api.get('/me/devices');
    final devices = (devicesData?['items'] as List?) ?? const [];
    final auditData = await api.get('/me/audit', query: {'page': 0, 'size': 5});
    final auditItems = (auditData?['items'] as List?) ?? const [];
    int alertes = 0;
    for (final item in auditItems) {
      final event = item['event'] as String?;
      if (event == 'LOGIN_FAIL' ||
          event == 'OTP_FAIL' ||
          event == 'QR_DENIED') {
        alertes++;
      }
    }
    return HomeStats(
      appareils: devices.length,
      connexions: auditItems.where((item) {
        final event = item['event'] as String?;
        return event == 'LOGIN_OK' || event == 'OTP_OK';
      }).length,
      alertes: alertes,
    );
  }

  @override
  Future<List<AuditEntry>> getRecentActivity() async {
    final data = await api.get('/me/audit', query: {'page': 0, 'size': 5});
    final items = (data?['items'] as List?) ?? const [];
    return items.map((item) {
      return AuditEntry(
        id: item['id']?.toString() ?? '',
        type: _auditEventToType(item['event'] as String? ?? 'LOGIN_OK'),
        label: _labelForEvent(item['event'] as String? ?? 'LOGIN_OK'),
        device: item['deviceId'] != null
            ? 'Appareil ${item['deviceId']}'
            : 'Inconnu',
        ipMasked: _maskIp(item['ip'] as String?),
        date: DateTime.parse(item['createdAt'] as String),
        ville: '',
      );
    }).toList();
  }

  static String _labelForEvent(String event) {
    switch (event) {
      case 'LOGIN_OK':
        return 'Connexion réussie';
      case 'LOGIN_FAIL':
        return 'Échec d\'authentification';
      case 'OTP_OK':
        return 'Code OTP validé';
      case 'OTP_FAIL':
        return 'Code OTP invalide';
      case 'QR_CREATED':
        return 'Défi QR généré';
      case 'QR_APPROVED':
        return 'QR approuvé';
      case 'QR_DENIED':
        return 'QR refusé';
      case 'DEVICE_ADDED':
        return 'Nouvel appareil ajouté';
      case 'DEVICE_REMOVED':
        return 'Appareil retiré';
      case 'DEVICE_TRUSTED':
        return 'Appareil marqué de confiance';
      case 'PASSWORD_CHANGED':
        return 'Mot de passe modifié';
      case 'BACKUP_CODES_GENERATED':
        return 'Codes de secours régénérés';
      case 'BACKUP_CODE_USED':
        return 'Code de secours utilisé';
      case 'BACKUP_CODE_FAILED':
        return 'Code de secours invalide';
      default:
        return 'Activité';
    }
  }

  static String _relativeDate(DateTime date) {
    final now = DateTime.now();
    final diff = now.difference(date);
    if (diff.inDays >= 1) return 'il y a ${diff.inDays}j';
    if (diff.inHours >= 1) return 'il y a ${diff.inHours}h';
    if (diff.inMinutes >= 1) return 'il y a ${diff.inMinutes}min';
    return 'à l\'instant';
  }
}

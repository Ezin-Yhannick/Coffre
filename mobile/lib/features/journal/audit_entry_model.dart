import 'package:mfa_app/core/api/coffre_api_client.dart';

enum AuditType { connexion, echec, appareil, motDePasse }

class AuditEntry {
  final String id;
  final AuditType type;
  final String label;
  final String device;
  final String ipMasked;
  final DateTime date;
  final String ville;

  AuditEntry({
    required this.id,
    required this.type,
    required this.label,
    required this.device,
    required this.ipMasked,
    required this.date,
    required this.ville,
  });

  factory AuditEntry.fromJson(Map<String, dynamic> json) {
    return AuditEntry(
      id: json['id'] as String,
      type: _parseType(json['type'] as String),
      label: json['label'] as String,
      device: json['device'] as String,
      ipMasked: json['ip_masked'] as String,
      date: DateTime.parse(json['date'] as String),
      ville: json['ville'] as String? ?? '',
    );
  }

  /// Crée un AuditEntry depuis la réponse JSON du contrat API (AuditEntryResponse).
  /// Le contrat utilise : id (int64), event (enum), deviceId, ip, details, createdAt.
  /// Pas de label ni de ville : ils sont dérivés.
  factory AuditEntry.fromApiEntry(Map<String, dynamic> json) {
    final event = json['event'] as String? ?? 'LOGIN_OK';
    return AuditEntry(
      id: json['id']?.toString() ?? '',
      type: _parseEvent(event),
      label: _labelForEvent(event),
      device:
          json['deviceId'] != null ? 'Appareil ${json['deviceId']}' : 'Inconnu',
      ipMasked: _maskIp(json['ip'] as String?),
      date: DateTime.parse(json['createdAt'] as String),
      ville: '',
    );
  }

  static AuditType _parseEvent(String event) {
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

  static String _maskIp(String? ip) {
    if (ip == null || ip.isEmpty) return '•••.•••.•••.•••';
    final parts = ip.split('.');
    if (parts.length == 4) {
      return '${parts[0]}.•••.•••.${parts[3]}';
    }
    return '•••.•••.•••.•••';
  }

  static AuditType _parseType(String value) {
    switch (value) {
      case 'connexion':
        return AuditType.connexion;
      case 'echec':
        return AuditType.echec;
      case 'appareil':
        return AuditType.appareil;
      case 'mot_de_passe':
        return AuditType.motDePasse;
      default:
        return AuditType.connexion;
    }
  }
}

abstract class JournalRepository {
  Future<List<AuditEntry>> getAudit({int page = 1, int limit = 10});
}

class JournalMockRepository implements JournalRepository {
  final List<AuditEntry> _all = [
    AuditEntry(
      id: 'j_1',
      type: AuditType.connexion,
      label: 'Connexion réussie',
      device: 'Google Pixel 8',
      ipMasked: '197.•••.•••.14',
      ville: 'Cotonou',
      date: DateTime(2026, 11, 27, 9, 15),
    ),
    AuditEntry(
      id: 'j_2',
      type: AuditType.echec,
      label: 'Échec d\'authentification',
      device: 'Inconnu',
      ipMasked: '105.•••.•••.33',
      ville: 'Parakou',
      date: DateTime(2026, 11, 27, 8, 42),
    ),
    AuditEntry(
      id: 'j_3',
      type: AuditType.appareil,
      label: 'Nouvel appareil ajouté',
      device: 'Samsung Galaxy S24',
      ipMasked: '41.•••.•••.88',
      ville: 'Porto-Novo',
      date: DateTime(2026, 11, 26, 14, 30),
    ),
    AuditEntry(
      id: 'j_4',
      type: AuditType.motDePasse,
      label: 'Mot de passe modifié',
      device: 'Google Pixel 8',
      ipMasked: '197.•••.•••.14',
      ville: 'Cotonou',
      date: DateTime(2026, 11, 25, 11, 0),
    ),
    AuditEntry(
      id: 'j_5',
      type: AuditType.connexion,
      label: 'Connexion réussie',
      device: 'Apple iPhone 15',
      ipMasked: '213.•••.•••.77',
      ville: 'Djougou',
      date: DateTime(2026, 11, 24, 16, 45),
    ),
    AuditEntry(
      id: 'j_6',
      type: AuditType.echec,
      label: 'Échec d\'authentification',
      device: 'Inconnu',
      ipMasked: '91.•••.•••.22',
      ville: 'Bohicon',
      date: DateTime(2026, 11, 23, 10, 10),
    ),
    AuditEntry(
      id: 'j_7',
      type: AuditType.appareil,
      label: 'Appareil retiré',
      device: 'Xiaomi Redmi Note 13',
      ipMasked: '105.•••.•••.33',
      ville: 'Parakou',
      date: DateTime(2026, 11, 22, 9, 0),
    ),
    AuditEntry(
      id: 'j_8',
      type: AuditType.connexion,
      label: 'Connexion réussie',
      device: 'Google Pixel 8',
      ipMasked: '197.•••.•••.14',
      ville: 'Cotonou',
      date: DateTime(2026, 11, 21, 18, 20),
    ),
    AuditEntry(
      id: 'j_9',
      type: AuditType.motDePasse,
      label: 'Mot de passe modifié',
      device: 'Samsung Galaxy S24',
      ipMasked: '41.•••.•••.88',
      ville: 'Porto-Novo',
      date: DateTime(2026, 11, 20, 12, 5),
    ),
    AuditEntry(
      id: 'j_10',
      type: AuditType.echec,
      label: 'Échec d\'authentification',
      device: 'Inconnu',
      ipMasked: '176.•••.•••.11',
      ville: 'Natitingou',
      date: DateTime(2026, 11, 19, 7, 30),
    ),
  ];

  @override
  Future<List<AuditEntry>> getAudit({int page = 1, int limit = 10}) async {
    await Future.delayed(const Duration(milliseconds: 400));
    final start = (page - 1) * limit;
    if (start >= _all.length) return const [];
    final end = (start + limit) < _all.length ? start + limit : _all.length;
    return _all.sublist(start, end);
  }
}

class JournalApiRepository implements JournalRepository {
  final CoffreApiClient api;

  JournalApiRepository({CoffreApiClient? api}) : api = api ?? CoffreApiClient();

  // Contrat : GET /me/audit?event=&page=&size=
  // page API démarre à 0, size max 100.
  @override
  Future<List<AuditEntry>> getAudit({int page = 1, int limit = 10}) async {
    final apiPage = (page - 1).clamp(0, 1000);
    final apiSize = limit.clamp(1, 100);
    final data = await api.get(
      '/me/audit',
      query: {'page': apiPage, 'size': apiSize},
    );
    final items = (data?['items'] as List?) ?? const [];
    return items
        .map((item) => AuditEntry.fromApiEntry(item as Map<String, dynamic>))
        .toList();
  }
}

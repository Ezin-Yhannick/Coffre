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
  // Contrat : GET /me/audit?page=&limit=
  // À brancher par Mélina sur api_client.dart / docs/api-contract.yaml.
  @override
  Future<List<AuditEntry>> getAudit({int page = 1, int limit = 10}) async {
    throw UnimplementedError('GET /me/audit — à implémenter par Mélina');
  }
}

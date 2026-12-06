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
  // Contrat : GET /me, GET /me/device, GET /me/stats, GET /me/audit?limit=5
  // À brancher par Mélina sur api_client.dart / docs/api-contract.yaml.
  @override
  Future<HomeUser> getUser() async {
    throw UnimplementedError('GET /me — à implémenter par Mélina (api_client)');
  }

  @override
  Future<CurrentDevice> getCurrentDevice() async {
    throw UnimplementedError('GET /me/device — à implémenter par Mélina');
  }

  @override
  Future<HomeStats> getStats() async {
    throw UnimplementedError('GET /me/stats — à implémenter par Mélina');
  }

  @override
  Future<List<AuditEntry>> getRecentActivity() async {
    throw UnimplementedError('GET /me/audit — à implémenter par Mélina');
  }
}

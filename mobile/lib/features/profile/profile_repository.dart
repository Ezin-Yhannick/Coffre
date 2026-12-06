import 'profile_model.dart';

abstract class ProfileRepository {
  Future<Profile> getProfile();
  Future<void> updateProfile(Profile profile);
  Future<void> changerMotDePasse(String actuel, String nouveau);
}

class ProfileMockRepository implements ProfileRepository {
  @override
  Future<Profile> getProfile() async {
    await Future.delayed(const Duration(milliseconds: 400));
    return const Profile(
      id: 'u_1',
      prenom: 'Pédro',
      nom: 'Responsable Mobile',
      email: 'pedro@coffre.app',
      telephone: '+229 90 12 34 56',
      emailVerifie: true,
      avatarInitials: 'PR',
    );
  }

  @override
  Future<void> updateProfile(Profile profile) async {
    await Future.delayed(const Duration(milliseconds: 400));
  }

  @override
  Future<void> changerMotDePasse(String actuel, String nouveau) async {
    await Future.delayed(const Duration(milliseconds: 400));
    // Simulation de succès. Le mot de passe n'est jamais logué ni conservé.
  }
}

class ProfileApiRepository implements ProfileRepository {
  // Contrat : GET /me, PUT /me, PUT /me/password
  // À brancher par Mélina sur api_client.dart / docs/api-contract.yaml.
  @override
  Future<Profile> getProfile() async {
    throw UnimplementedError('GET /me — à implémenter par Mélina');
  }

  @override
  Future<void> updateProfile(Profile profile) async {
    throw UnimplementedError('PUT /me — à implémenter par Mélina');
  }

  @override
  Future<void> changerMotDePasse(String actuel, String nouveau) async {
    throw UnimplementedError('PUT /me/password — à implémenter par Mélina');
  }
}

import 'package:mfa_app/core/api/api_error.dart';
import 'package:mfa_app/core/api/coffre_api_client.dart';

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
  final CoffreApiClient api;

  ProfileApiRepository({CoffreApiClient? api}) : api = api ?? CoffreApiClient();

  // Contrat : GET /me, PUT /me, PUT /me/password

  @override
  Future<Profile> getProfile() async {
    final data = await api.get('/me');
    if (data == null) throw const ApiError(500, 'Réponse vide');
    return Profile(
      id: data['id'] as String? ?? '',
      prenom: data['firstName'] as String? ?? '',
      nom: data['lastName'] as String? ?? '',
      email: data['email'] as String? ?? '',
      telephone: data['telephone'] as String?,
      emailVerifie: data['email_verifie'] as bool? ?? false,
      avatarInitials: data['avatar_initials'] as String? ??
          '${data['firstName']?.isNotEmpty == true ? data['firstName'][0] : ''}${data['lastName']?.isNotEmpty == true ? data['lastName'][0] : ''}',
    );
  }

  @override
  Future<void> updateProfile(Profile profile) async {
    await api.put(
      '/me',
      body: {
        'firstName': profile.prenom,
        'lastName': profile.nom,
        'email': profile.email,
        'telephone': profile.telephone,
      },
    );
  }

  @override
  Future<void> changerMotDePasse(String actuel, String nouveau) async {
    // Le mot de passe n'est jamais logué ni conservé dans l'état.
    await api.put(
      '/me/password',
      body: {
        'currentPassword': actuel,
        'newPassword': nouveau,
      },
    );
  }
}

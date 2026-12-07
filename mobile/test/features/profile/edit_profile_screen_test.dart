import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:mfa_app/core/theme/app_theme.dart';
import 'package:mfa_app/features/profile/edit_profile_screen.dart';
import 'package:mfa_app/features/profile/profile_model.dart';
import 'package:mfa_app/features/profile/profile_repository.dart';

class FakeProfileRepository extends ProfileRepository {
  @override
  Future<Profile> getProfile() async => throw UnimplementedError();

  @override
  Future<void> updateProfile(Profile profile) async {}

  @override
  Future<void> changerMotDePasse(String actuel, String nouveau) async {}
}

Widget wrap(Widget child, ThemeData theme) => MaterialApp(
      theme: theme,
      home: child,
    );

final _profile = Profile(
  id: 'u_1',
  prenom: 'Pédro',
  nom: 'Responsable Mobile',
  email: 'pedro@coffre.app',
  telephone: '+229 90 12 34 56',
  emailVerifie: true,
  avatarInitials: 'PR',
);

void main() {
  group('EditProfileScreen', () {
    testWidgets('se rend en clair sans erreur', (tester) async {
      await tester.pumpWidget(wrap(
        EditProfileScreen(
            initialProfile: _profile, repository: FakeProfileRepository()),
        AppTheme.light(),
      ));
      await tester.pumpAndSettle();
      expect(find.text('Mes informations'), findsOneWidget);
    });

    testWidgets('se rend en sombre sans erreur', (tester) async {
      await tester.pumpWidget(wrap(
        EditProfileScreen(
            initialProfile: _profile, repository: FakeProfileRepository()),
        AppTheme.dark(),
      ));
      await tester.pumpAndSettle();
      expect(find.text('Mes informations'), findsOneWidget);
    });

    testWidgets('affiche les champs de formulaire', (tester) async {
      await tester.pumpWidget(wrap(
        EditProfileScreen(
            initialProfile: _profile, repository: FakeProfileRepository()),
        AppTheme.light(),
      ));
      await tester.pumpAndSettle();
      expect(find.text('Prénom'), findsOneWidget);
      expect(find.text('Nom'), findsOneWidget);
      expect(find.text('Email'), findsOneWidget);
      expect(find.text('Téléphone (facultatif)'), findsOneWidget);
    });

    testWidgets('affiche le bouton enregistrer et annuler', (tester) async {
      await tester.pumpWidget(wrap(
        EditProfileScreen(
            initialProfile: _profile, repository: FakeProfileRepository()),
        AppTheme.light(),
      ));
      await tester.pumpAndSettle();
      expect(find.text('Enregistrer les modifications'), findsOneWidget);
      expect(find.text('Annuler'), findsOneWidget);
    });
  });
}

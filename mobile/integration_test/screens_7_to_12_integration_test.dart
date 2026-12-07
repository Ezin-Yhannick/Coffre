import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:mfa_app/core/theme/app_theme.dart';
import 'package:mfa_app/features/home/home_screen.dart';
import 'package:mfa_app/features/devices/devices_screen.dart';
import 'package:mfa_app/features/journal/journal_screen.dart';
import 'package:mfa_app/features/profile/profile_screen.dart';
import 'package:mfa_app/features/profile/edit_profile_screen.dart';
import 'package:mfa_app/features/profile/change_password_screen.dart';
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

final _profile = Profile(
  id: 'u_1',
  prenom: 'Pédro',
  nom: 'Responsable Mobile',
  email: 'pedro@coffre.app',
  telephone: '+229 90 12 34 56',
  emailVerifie: true,
  avatarInitials: 'PR',
);

Widget wrap(Widget child, ThemeData theme) => MaterialApp(
      theme: theme,
      home: child,
    );

void main() {
  group('Intégration écrans 7-12 (mode Mock)', () {
    testWidgets('7 - HomeScreen se rend en clair (Mock)', (tester) async {
      await tester.pumpWidget(wrap(const HomeScreen(), AppTheme.light()));
      await tester.pumpAndSettle();
      expect(find.textContaining('Bienvenue'), findsOneWidget);
      expect(find.text('Cet appareil'), findsOneWidget);
      expect(find.text('Appareils'), findsOneWidget);
    });

    testWidgets('7 - HomeScreen se rend en sombre (Mock)', (tester) async {
      await tester.pumpWidget(wrap(const HomeScreen(), AppTheme.dark()));
      await tester.pumpAndSettle();
      expect(find.textContaining('Bienvenue'), findsOneWidget);
    });

    testWidgets('8 - DevicesScreen se rend en clair (Mock)', (tester) async {
      await tester.pumpWidget(wrap(
        const DevicesScreen(),
        AppTheme.light(),
      ));
      await tester.pumpAndSettle();
      expect(find.text('Appareils'), findsOneWidget);
      expect(find.text('Google Pixel 8'), findsOneWidget);
    });

    testWidgets('8 - DevicesScreen se rend en sombre (Mock)', (tester) async {
      await tester.pumpWidget(wrap(
        const DevicesScreen(),
        AppTheme.dark(),
      ));
      await tester.pumpAndSettle();
      expect(find.text('Appareils'), findsOneWidget);
    });

    testWidgets('9 - JournalScreen se rend en clair (Mock)', (tester) async {
      await tester.pumpWidget(wrap(const JournalScreen(), AppTheme.light()));
      await tester.pumpAndSettle();
      expect(find.text('Journal'), findsOneWidget);
      expect(find.text('Connexion réussie').first, findsOneWidget);
    });

    testWidgets('9 - JournalScreen se rend en sombre (Mock)', (tester) async {
      await tester.pumpWidget(wrap(const JournalScreen(), AppTheme.dark()));
      await tester.pumpAndSettle();
      expect(find.text('Journal').first, findsOneWidget);
    });

    testWidgets('10 - ProfileScreen se rend en clair (Mock)', (tester) async {
      await tester.pumpWidget(wrap(
        ProfileScreen(onLogout: () {}),
        AppTheme.light(),
      ));
      await tester.pumpAndSettle();
      expect(find.text('Pédro Responsable Mobile'), findsOneWidget);
      expect(find.text('Compte vérifié'), findsOneWidget);
    });

    testWidgets('10 - ProfileScreen se rend en sombre (Mock)', (tester) async {
      await tester.pumpWidget(wrap(
        ProfileScreen(onLogout: () {}),
        AppTheme.dark(),
      ));
      await tester.pumpAndSettle();
      expect(find.text('Profil').first, findsOneWidget);
    });

    testWidgets('11 - EditProfileScreen se rend en clair (Mock)',
        (tester) async {
      await tester.pumpWidget(wrap(
        EditProfileScreen(
          initialProfile: _profile,
          repository: FakeProfileRepository(),
        ),
        AppTheme.light(),
      ));
      await tester.pumpAndSettle();
      expect(find.text('Mes informations'), findsOneWidget);
      expect(find.text('Prénom'), findsOneWidget);
      expect(find.text('Enregistrer les modifications'), findsOneWidget);
    });

    testWidgets('11 - EditProfileScreen se rend en sombre (Mock)',
        (tester) async {
      await tester.pumpWidget(wrap(
        EditProfileScreen(
          initialProfile: _profile,
          repository: FakeProfileRepository(),
        ),
        AppTheme.dark(),
      ));
      await tester.pumpAndSettle();
      expect(find.text('Mes informations').first, findsOneWidget);
    });

    testWidgets('12 - ChangePasswordScreen se rend en clair (Mock)',
        (tester) async {
      await tester.pumpWidget(wrap(
        ChangePasswordScreen(repository: FakeProfileRepository()),
        AppTheme.light(),
      ));
      await tester.pumpAndSettle();
      expect(find.text('Mot de passe').first, findsOneWidget);
      expect(find.text('Mot de passe actuel'), findsOneWidget);
      expect(find.text('Nouveau mot de passe'), findsOneWidget);
      expect(find.text('Confirmer le nouveau mot de passe'), findsOneWidget);
    });

    testWidgets('12 - ChangePasswordScreen se rend en sombre (Mock)',
        (tester) async {
      await tester.pumpWidget(wrap(
        ChangePasswordScreen(repository: FakeProfileRepository()),
        AppTheme.dark(),
      ));
      await tester.pumpAndSettle();
      expect(find.text('Mot de passe').first, findsOneWidget);
    });
  });
}

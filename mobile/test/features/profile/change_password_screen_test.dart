import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:mfa_app/core/theme/app_theme.dart';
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

Widget wrap(Widget child, ThemeData theme) => MaterialApp(
      theme: theme,
      home: child,
    );

void main() {
  group('ChangePasswordScreen', () {
    testWidgets('se rend en clair sans erreur', (tester) async {
      await tester.pumpWidget(wrap(
        ChangePasswordScreen(repository: FakeProfileRepository()),
        AppTheme.light(),
      ));
      await tester.pumpAndSettle();
      expect(find.text('Mot de passe').first, findsOneWidget);
    });

    testWidgets('se rend en sombre sans erreur', (tester) async {
      await tester.pumpWidget(wrap(
        ChangePasswordScreen(repository: FakeProfileRepository()),
        AppTheme.dark(),
      ));
      await tester.pumpAndSettle();
      expect(find.text('Mot de passe').first, findsOneWidget);
    });

    testWidgets('affiche les 3 champs de mot de passe', (tester) async {
      await tester.pumpWidget(wrap(
        ChangePasswordScreen(repository: FakeProfileRepository()),
        AppTheme.light(),
      ));
      await tester.pumpAndSettle();
      expect(find.text('Mot de passe actuel'), findsOneWidget);
      expect(find.text('Nouveau mot de passe'), findsOneWidget);
      expect(find.text('Confirmer le nouveau mot de passe'), findsOneWidget);
    });

    testWidgets('affiche la case déconnecter autres appareils', (tester) async {
      await tester.pumpWidget(wrap(
        ChangePasswordScreen(repository: FakeProfileRepository()),
        AppTheme.light(),
      ));
      await tester.pumpAndSettle();
      expect(find.text('Déconnecter mes autres appareils'), findsOneWidget);
    });

    testWidgets('affiche la note OTP', (tester) async {
      await tester.pumpWidget(wrap(
        ChangePasswordScreen(repository: FakeProfileRepository()),
        AppTheme.light(),
      ));
      await tester.pumpAndSettle();
      expect(find.textContaining('code envoyé par email'), findsOneWidget);
    });
  });
}

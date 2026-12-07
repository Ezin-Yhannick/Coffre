import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:mfa_app/core/theme/app_theme.dart';
import 'package:mfa_app/features/profile/profile_screen.dart';

Widget wrap(Widget child, ThemeData theme) => MaterialApp(
      theme: theme,
      home: child,
    );

void main() {
  group('ProfileScreen', () {
    testWidgets('se rend en clair sans erreur', (tester) async {
      await tester.pumpWidget(wrap(
        ProfileScreen(onLogout: () {}),
        AppTheme.light(),
      ));
      await tester.pumpAndSettle();
      expect(find.text('Profil').first, findsOneWidget);
    });

    testWidgets('se rend en sombre sans erreur', (tester) async {
      await tester.pumpWidget(wrap(
        ProfileScreen(onLogout: () {}),
        AppTheme.dark(),
      ));
      await tester.pumpAndSettle();
      expect(find.text('Profil').first, findsOneWidget);
    });

    testWidgets('affiche la carte identité', (tester) async {
      await tester.pumpWidget(wrap(
        ProfileScreen(onLogout: () {}),
        AppTheme.light(),
      ));
      await tester.pumpAndSettle();
      expect(find.text('Pédro Responsable Mobile'), findsOneWidget);
      expect(find.text('pedro@coffre.app'), findsOneWidget);
      expect(find.text('Compte vérifié'), findsOneWidget);
    });

    testWidgets('affiche les lignes de réglages', (tester) async {
      await tester.pumpWidget(wrap(
        ProfileScreen(onLogout: () {}),
        AppTheme.light(),
      ));
      await tester.pumpAndSettle();
      expect(find.text('Modifier mes informations'), findsOneWidget);
      expect(find.text('Changer le mot de passe'), findsOneWidget);
      expect(find.text('Verrouillage biométrique'), findsOneWidget);
      expect(find.text('Notifications'), findsOneWidget);
    });

    testWidgets('bouton déconnexion ouvre une confirmation', (tester) async {
      await tester.pumpWidget(wrap(
        ProfileScreen(onLogout: () {}),
        AppTheme.light(),
      ));
      await tester.pumpAndSettle();
      await tester.scrollUntilVisible(
        find.text('Se déconnecter'),
        500.0,
        scrollable: find.byType(Scrollable),
      );
      await tester.tap(find.text('Se déconnecter').first);
      await tester.pump();
      expect(
          find.text('Voulez-vous vraiment vous déconnecter ?'), findsOneWidget);
    });
  });
}

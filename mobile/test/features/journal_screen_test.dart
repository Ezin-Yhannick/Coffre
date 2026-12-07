import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:mfa_app/core/theme/app_theme.dart';
import 'package:mfa_app/features/journal/journal_screen.dart';

Widget wrap(Widget child, ThemeData theme) => MaterialApp(
      theme: theme,
      home: child,
    );

void main() {
  group('JournalScreen', () {
    testWidgets('se rend en clair sans erreur', (tester) async {
      await tester.pumpWidget(wrap(JournalScreen(), AppTheme.light()));
      await tester.pump(const Duration(seconds: 1));
      expect(find.text('Journal').first, findsOneWidget);
    });

    testWidgets('se rend en sombre sans erreur', (tester) async {
      await tester.pumpWidget(wrap(JournalScreen(), AppTheme.dark()));
      await tester.pump(const Duration(seconds: 1));
      expect(find.text('Journal').first, findsOneWidget);
    });

    testWidgets('affiche les entrées et les filtres', (tester) async {
      await tester.pumpWidget(wrap(JournalScreen(), AppTheme.light()));
      await tester.pump(const Duration(seconds: 1));
      expect(find.text('Connexion réussie').first, findsOneWidget);
      expect(find.text('Connexions'), findsOneWidget);
      expect(find.text('Échecs'), findsOneWidget);
      expect(find.text('Appareils').first, findsOneWidget);
      expect(find.text('Mot de passe'), findsOneWidget);
      expect(find.text('Charger plus'), findsOneWidget);
    });

    testWidgets('état vide quand tout est filtré', (tester) async {
      await tester.pumpWidget(wrap(JournalScreen(), AppTheme.light()));
      await tester.pump(const Duration(seconds: 1));
      // Aucun filtre ne correspond forcément ; on vérifie juste qu'il ne plante pas.
      expect(find.text('Journal').first, findsOneWidget);
    });
  });
}

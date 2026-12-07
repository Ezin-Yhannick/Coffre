import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:mfa_app/core/theme/app_theme.dart';
import 'package:mfa_app/features/home/home_screen.dart';

Widget wrap(Widget child, ThemeData theme) => MaterialApp(
      theme: theme,
      home: child,
    );

void main() {
  group('HomeScreen', () {
    testWidgets('se rend en clair sans erreur', (tester) async {
      await tester.pumpWidget(wrap(HomeScreen(), AppTheme.light()));
      await tester.pump(const Duration(seconds: 1));
      expect(find.textContaining('Bienvenue'), findsOneWidget);
    });

    testWidgets('se rend en sombre sans erreur', (tester) async {
      await tester.pumpWidget(wrap(HomeScreen(), AppTheme.dark()));
      await tester.pump(const Duration(seconds: 1));
      expect(find.textContaining('Bienvenue'), findsOneWidget);
    });

    testWidgets('affiche la carte appareil et les stats', (tester) async {
      await tester.pumpWidget(wrap(HomeScreen(), AppTheme.light()));
      await tester.pump(const Duration(seconds: 1));
      expect(find.text('Cet appareil'), findsOneWidget);
      expect(find.text('Google Pixel 8'), findsOneWidget);
      expect(find.text('Appareils').first, findsOneWidget);
      expect(find.text('Connexions'), findsOneWidget);
      expect(find.text('Alertes'), findsOneWidget);
    });
  });
}

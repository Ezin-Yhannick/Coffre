import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:mfa_app/core/theme/app_theme.dart';
import 'package:mfa_app/widgets/bottom_nav.dart';

Widget wrap(Widget child, ThemeData theme) => MaterialApp(
      theme: theme,
      home: Scaffold(body: child),
    );

void main() {
  group('BottomNav', () {
    testWidgets('se rend en clair sans erreur', (tester) async {
      await tester.pumpWidget(wrap(
        BottomNav(currentIndex: 0, onTap: (_) {}),
        AppTheme.light(),
      ));
      expect(find.text('Accueil'), findsOneWidget);
      expect(find.text('Appareils'), findsOneWidget);
      expect(find.text('Journal'), findsOneWidget);
      expect(find.text('Profil'), findsOneWidget);
    });

    testWidgets('se rend en sombre sans erreur', (tester) async {
      await tester.pumpWidget(wrap(
        BottomNav(currentIndex: 2, onTap: (_) {}),
        AppTheme.dark(),
      ));
      expect(find.text('Journal'), findsOneWidget);
    });

    testWidgets('appelle onTap au clic sur un onglet', (tester) async {
      int? tapped;
      await tester.pumpWidget(wrap(
        BottomNav(currentIndex: 0, onTap: (i) => tapped = i),
        AppTheme.light(),
      ));
      await tester.tap(find.text('Profil').last);
      expect(tapped, 3);
    });
  });
}

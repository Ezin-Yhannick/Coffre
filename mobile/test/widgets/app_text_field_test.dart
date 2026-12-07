import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:mfa_app/core/theme/app_theme.dart';
import 'package:mfa_app/widgets/app_text_field.dart';

void main() {
  group('AppTextField', () {
    Widget wrap(Widget child, ThemeData theme) => MaterialApp(
          theme: theme,
          home: Scaffold(body: child),
        );

    testWidgets('se rend en clair sans erreur', (tester) async {
      await tester.pumpWidget(wrap(
        const AppTextField(
            label: 'Email', hint: 'exemple@mail.fr', icon: Icons.email),
        AppTheme.light(),
      ));
      expect(find.text('Email'), findsOneWidget);
    });

    testWidgets('se rend en sombre sans erreur', (tester) async {
      await tester.pumpWidget(wrap(
        const AppTextField(
            label: 'Email', hint: 'exemple@mail.fr', icon: Icons.email),
        AppTheme.dark(),
      ));
      expect(find.text('Email'), findsOneWidget);
    });

    testWidgets('message d\'erreur affiché', (tester) async {
      await tester.pumpWidget(wrap(
        const AppTextField(label: 'Mot de passe', errorText: 'Champ requis'),
        AppTheme.light(),
      ));
      expect(find.text('Champ requis'), findsOneWidget);
    });

    testWidgets('bascule afficher/masquer sans erreur', (tester) async {
      await tester.pumpWidget(wrap(
        const AppTextField(
            label: 'Mot de passe', obscureText: true, icon: Icons.lock),
        AppTheme.light(),
      ));
      expect(find.byIcon(Icons.visibility_off), findsOneWidget);
      await tester.tap(find.byIcon(Icons.visibility_off));
      await tester.pump();
      expect(find.byIcon(Icons.visibility), findsOneWidget);
    });
  });
}

import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:mfa_app/core/theme/app_theme.dart';
import 'package:mfa_app/widgets/primary_button.dart';

void main() {
  group('PrimaryButton', () {
    Widget wrap(Widget child, ThemeData theme) => MaterialApp(
          theme: theme,
          home: Scaffold(body: child),
        );

    testWidgets('se rend en clair sans erreur', (tester) async {
      await tester.pumpWidget(wrap(
        const PrimaryButton(label: 'Connexion', onPressed: null),
        AppTheme.light(),
      ));
      expect(find.text('Connexion'), findsOneWidget);
    });

    testWidgets('se rend en sombre sans erreur', (tester) async {
      await tester.pumpWidget(wrap(
        const PrimaryButton(label: 'Connexion', onPressed: null),
        AppTheme.dark(),
      ));
      expect(find.text('Connexion'), findsOneWidget);
    });

    testWidgets('état loading affiche un spinner', (tester) async {
      await tester.pumpWidget(wrap(
        const PrimaryButton(
            label: 'Chargement', onPressed: null, loading: true),
        AppTheme.light(),
      ));
      expect(find.byType(CircularProgressIndicator), findsOneWidget);
    });

    testWidgets('variante outlined se rend sans erreur', (tester) async {
      await tester.pumpWidget(wrap(
        const PrimaryButton(
          label: 'Annuler',
          onPressed: null,
          variant: PrimaryButtonVariant.outlined,
        ),
        AppTheme.light(),
      ));
      expect(find.text('Annuler'), findsOneWidget);
    });
  });
}

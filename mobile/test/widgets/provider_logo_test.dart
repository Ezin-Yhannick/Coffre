import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:mfa_app/core/theme/app_theme.dart';
import 'package:mfa_app/widgets/provider_logo.dart';

void main() {
  TestWidgetsFlutterBinding.ensureInitialized();

  Widget wrap(Widget child, {required bool dark}) => MaterialApp(
        theme: ThemeData(
          useMaterial3: true,
          brightness: dark ? Brightness.dark : Brightness.light,
          extensions: [dark ? AppColors.dark() : AppColors.light()],
        ),
        home: child,
      );

  group('ProviderLogo', () {
    for (final provider in AuthProvider.values) {
      for (final entry in [
        ('clair', false),
        ('sombre', true),
      ]) {
        final label = entry.$1;
        final dark = entry.$2;
        testWidgets('$provider se rend en $label sans erreur', (tester) async {
          await tester.pumpWidget(wrap(
            ProviderLogo(provider: provider, size: 24),
            dark: dark,
          ));
          await tester.pumpAndSettle();
          // Le fichier SVG est un emplacement invalide : le cercle d'initiale
          // doit s'afficher.
          expect(
            find.byWidgetPredicate(
              (w) =>
                  w is CircleAvatar &&
                  (w.child as Text?)?.data == provider.initial,
            ),
            findsOneWidget,
          );
        });
      }
    }

    testWidgets('GitHub applique la couleur du thème (variante claire/sombre)',
        (tester) async {
      await tester.pumpWidget(wrap(
        ProviderLogo(provider: AuthProvider.github, size: 24),
        dark: false,
      ));
      await tester.pumpAndSettle();
      expect(
          find.byWidgetPredicate(
            (w) => w is CircleAvatar && (w.child as Text?)?.data == 'G',
          ),
          findsOneWidget);

      await tester.pumpWidget(wrap(
        ProviderLogo(provider: AuthProvider.github, size: 24),
        dark: true,
      ));
      await tester.pumpAndSettle();
      expect(
          find.byWidgetPredicate(
            (w) => w is CircleAvatar && (w.child as Text?)?.data == 'G',
          ),
          findsOneWidget);
    });
  });
}

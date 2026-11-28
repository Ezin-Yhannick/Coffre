import 'package:flutter/material.dart';
import 'package:go_router/go_router.dart';

// Mélina : remplacer les placeholders par les vrais écrans au fur et à mesure.
final GoRouter appRouter = GoRouter(
  initialLocation: '/',
  routes: [
    GoRoute(path: '/', builder: (_, __) => const _Placeholder('Accueil (splash)')),
    GoRoute(path: '/register', builder: (_, __) => const _Placeholder('Inscription')),
    GoRoute(path: '/login', builder: (_, __) => const _Placeholder('Connexion')),
    GoRoute(path: '/otp', builder: (_, __) => const _Placeholder('Code email')),
    GoRoute(path: '/qr', builder: (_, __) => const _Placeholder('QR code')),
    GoRoute(path: '/scanner', builder: (_, __) => const _Placeholder('Mode Scanner')),
    GoRoute(path: '/home', builder: (_, __) => const _Placeholder('Accueil connecté')),
    GoRoute(path: '/devices', builder: (_, __) => const _Placeholder('Appareils')),
    GoRoute(path: '/journal', builder: (_, __) => const _Placeholder('Journal')),
    GoRoute(path: '/profile', builder: (_, __) => const _Placeholder('Profil')),
    GoRoute(path: '/profile/edit', builder: (_, __) => const _Placeholder('Modifier mes informations')),
    GoRoute(path: '/profile/password', builder: (_, __) => const _Placeholder('Changer le mot de passe')),
  ],
);

class _Placeholder extends StatelessWidget {
  const _Placeholder(this.title);
  final String title;

  @override
  Widget build(BuildContext context) {
    return Scaffold(body: Center(child: Text(title, style: Theme.of(context).textTheme.headlineSmall)));
  }
}

import 'package:flutter/material.dart';

import 'core/theme/app_theme.dart';
import 'router.dart';

void main() {
  runApp(const MfaApp());
}

class MfaApp extends StatelessWidget {
  const MfaApp({super.key});

  @override
  Widget build(BuildContext context) {
    return MaterialApp.router(
      title: 'Coffre',
      debugShowCheckedModeBanner: false,
      theme: AppTheme.light,
      darkTheme: AppTheme.dark,
      themeMode: ThemeMode.system, // le thème suit le téléphone
      routerConfig: appRouter,
    );
  }
}

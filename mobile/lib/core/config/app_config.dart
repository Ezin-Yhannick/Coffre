/// Pédro : configuration de l'application.
/// Utiliser `flutter run --dart-define=USE_MOCK=false` pour activer le vrai backend.
class AppConfig {
  AppConfig._();
  static const bool useMock =
      bool.fromEnvironment('USE_MOCK', defaultValue: true);
}

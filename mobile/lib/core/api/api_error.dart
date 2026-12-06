/// Pédro : erreur métier renvoyée par CoffreApiClient.
/// Jamais de données sensibles dans le message (pas de mot de passe, pas de token).
class ApiError implements Exception {
  final int statusCode;
  final String message;

  const ApiError(this.statusCode, this.message);

  @override
  String toString() => 'ApiError($statusCode: $message)';
}

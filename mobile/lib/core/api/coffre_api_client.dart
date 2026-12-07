import 'dart:convert';

import 'package:http/http.dart' as http;

import 'package:mfa_app/core/api/api_error.dart';
import 'package:mfa_app/core/api/api_client.dart';

/// Pédro : client HTTP vers le backend MFA.
///
/// Mélina doit affecter [authToken] depuis son stockage sécurisé (flutter_secure_storage).
/// Ce fichier est dans mon dossier ; je ne touche pas à api_client.dart (Mélina).
class CoffreApiClient {
  CoffreApiClient({http.Client? client}) : _client = client ?? http.Client();

  final http.Client _client;

  /// Jeton d'accès fourni par Mélina (jamais lu ni stocké par moi).
  String? authToken;

  /// Callback appelé par les repositories quand une réponse 401 est reçue.
  /// Mélina doit assigner ce callback pour gérer la déconnexion / renouvellement.
  void Function()? onUnauthorized;

  Map<String, String> _headers({bool json = true}) {
    final headers = <String, String>{};
    if (json) headers['Content-Type'] = 'application/json';
    if (headers.containsKey('Accept') == false) {
      headers['Accept'] = 'application/json';
    }
    if (authToken != null && authToken!.isNotEmpty) {
      headers['Authorization'] = 'Bearer $authToken';
    }
    return headers;
  }

  Future<Map<String, dynamic>?> _decodeBody(http.Response response) {
    if (response.body.isEmpty) return Future.value(null);
    return Future.value(jsonDecode(response.body) as Map<String, dynamic>);
  }

  /// Requête générique. Lance [ApiError] en cas d'erreur HTTP.
  Future<Map<String, dynamic>?> request({
    required String method,
    required String path,
    Map<String, dynamic>? query,
    Object? body,
  }) async {
    final uri = Uri.parse('$apiBaseUrl$path').replace(queryParameters: query);
    final headers = _headers(json: body != null);

    http.Response response;
    switch (method.toUpperCase()) {
      case 'GET':
        response = await _client.get(uri, headers: headers);
      case 'POST':
        response = await _client.post(
          uri,
          headers: headers,
          body: body != null ? jsonEncode(body) : null,
        );
      case 'PUT':
        response = await _client.put(
          uri,
          headers: headers,
          body: body != null ? jsonEncode(body) : null,
        );
      case 'DELETE':
        response = await _client.delete(uri, headers: headers);
      case 'PATCH':
        response = await _client.patch(
          uri,
          headers: headers,
          body: body != null ? jsonEncode(body) : null,
        );
      default:
        throw ApiError(0, 'Méthode HTTP non supportée : $method');
    }

    switch (response.statusCode) {
      case 200:
      case 201:
      case 204:
        return await _decodeBody(response);
      case 401:
        onUnauthorized?.call();
        throw ApiError(401, 'Non authentifié');
      case 403:
        throw ApiError(403, 'Accès interdit');
      case 404:
        throw ApiError(404, 'Ressource introuvable');
      case 429:
        throw ApiError(429, 'Trop de tentatives, réessayez plus tard');
      case 500:
      case 502:
      case 503:
      case 504:
        throw ApiError(
            response.statusCode, 'Erreur serveur, réessayez plus tard');
      default:
        final decoded = await _decodeBody(response);
        final msg =
            decoded?['message'] ?? 'Erreur inattendue (${response.statusCode})';
        throw ApiError(response.statusCode, msg);
    }
  }

  Future<Map<String, dynamic>?> get(String path,
          {Map<String, dynamic>? query}) =>
      request(method: 'GET', path: path, query: query);

  Future<Map<String, dynamic>?> post(String path, {Object? body}) =>
      request(method: 'POST', path: path, body: body);

  Future<Map<String, dynamic>?> put(String path, {Object? body}) =>
      request(method: 'PUT', path: path, body: body);

  Future<Map<String, dynamic>?> delete(String path) =>
      request(method: 'DELETE', path: path);

  void dispose() {
    _client.close();
  }
}

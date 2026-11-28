// Mélina : client HTTP vers le backend.
// Émulateur Android : l'hôte de la machine est joignable via 10.0.2.2.
const String apiBaseUrl = String.fromEnvironment('API_URL', defaultValue: 'http://10.0.2.2:8080/api');

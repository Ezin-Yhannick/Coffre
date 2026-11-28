# Coffre : application mobile à triple authentification

Projet de Sécurité des systèmes et applications : application mobile Flutter avec triple authentification
(email + mot de passe, OTP email, QR code scanné par un appareil de confiance) et backend Spring Boot.

## Démarrage (backend, base de données, mails de test)

```bash
cp .env.example .env
docker compose up --build
```

- API : http://localhost:8080/api/health
- Mails de test (OTP) : http://localhost:8025

## Application mobile

Flutter n'a pas encore généré les dossiers Android et iOS. Une seule fois, dans `mobile/` :

```bash
cd mobile
flutter create . --project-name mfa_app --org com.example --platforms android,ios
flutter pub get
flutter run --dart-define=API_URL=http://10.0.2.2:8080/api   # émulateur Android Studio
```

Pour un vrai téléphone, remplacer `10.0.2.2` par l'adresse IP de l'ordinateur sur le réseau local.

## Organisation

Voir le document de plan : arborescence, tâches de chacun, planning.

- Branches : `feature/<nom>-<sujet>`, pull request relue par un autre membre, `docker compose up` avant fusion.
- Ne jamais committer `.env`.

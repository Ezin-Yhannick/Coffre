# À revoir (Coffre, backend Yannick)

Liste des points à reprendre plus tard. Cocher quand c'est fait.

## Décisions de conception

- [x] **Inscription : premier appareil de confiance** (décidé le 2026-12-09, backend et `docs/api-contract.yaml` faits au lot 6c ; reste l'application mobile)
  - À l'inscription, après le code OTP (qui prouve que l'email appartient à l'utilisateur), le premier appareil devient automatiquement un appareil de confiance et l'utilisateur reçoit directement sa session. Pas d'étape QR pour ce tout premier appareil.
  - Aux connexions suivantes, depuis un nouvel appareil, les trois facteurs s'appliquent : mot de passe, OTP, puis QR approuvé par un appareil de confiance.
  - Si l'utilisateur perd son appareil de confiance, il passe par les codes de secours (table `backup_codes`, migration V4).
  - Fait côté backend (`AuthService.register`/`login`/`verifyOtp`, `DeviceService`, `BackupCodeService`).
  - `docs/api-contract.yaml` mis à jour ; l'application mobile devra refléter ce cas (la réponse de `/otp/verify` peut contenir une session au lieu d'un jeton d'étape).

## Sécurité et robustesse

- [ ] **Échec d'envoi du mail** (`OtpService` / `MailService`) : pour l'instant l'erreur remonte et l'inscription ou la connexion échoue plutôt que de laisser l'utilisateur attendre un code qui ne viendra jamais. À améliorer (message clair, nouvel essai, file d'attente).
- [ ] **Erreurs inattendues** : ajouter dans `GlobalExceptionHandler` un `@ExceptionHandler(Exception.class)` qui renvoie un 500 générique sans détail technique, et journalise la cause côté serveur.
- [ ] **Limiteur de débit en mémoire** : réinitialisé au redémarrage, non partagé entre plusieurs instances, clé basée sur `getRemoteAddr` (derrière un proxy, toutes les requêtes auraient la même IP). À remplacer par une solution partagée (Redis ou proxy) si on déploie en plusieurs instances.
- [ ] **Changement d'adresse email** : l'email n'est pas modifiable pour l'instant. Si on l'ajoute, exiger une vérification par code envoyé à la nouvelle adresse.
- [ ] **Changement de mot de passe** : coupe toutes les sessions (`logoutAll`). Ajouter un test d'intégration pour le confirmer.
- [ ] **Clés JWT séparées** : utiliser une clé distincte pour les jetons d'étape et pour les jetons d'accès (aujourd'hui, un seul secret `JWT_SECRET`). Penser à la rotation des clés.

## Tests et vérifications

- [x] Flux OTP testé à la main : inscription, connexion, code reçu dans Mailpit, `/otp/verify` renvoie le jeton d'étape `QR` (2026-12-09).
- [x] `mvn test` : 26 tests verts après la correction d'`AuthServiceTest` (2026-12-09).
- [x] Cas d'erreur testés à la main : mauvais code, code invalide, jeton absent, mauvaise étape, mauvais mot de passe (2026-12-09).
- [x] Base vérifiée : compte `ACTIVE`, mot de passe haché en Argon2id (2026-12-09).
- [x] Limiteur de débit vérifié : réponse 429 avec `Retry-After` (2026-12-09).
- [ ] Tester `docker compose up --build` complet (le service `backend` publie le port 8080 : conflit possible avec d'autres projets).
- [ ] Ajouter des tests d'intégration (Testcontainers) pour les contrôleurs et les migrations Flyway.

## Intégration avec l'équipe

- [x] **Majuste** : `POST /api/auth/qr/approve` (authentifié par jeton d'accès) déclenche l'émission de session via `QrWebSocketHandler` -> `SessionQrTokenIssuer.issueFor` (`REQUIRES_NEW`) -> `SessionService.create(user, deviceId)`.
- [ ] **Mélina et Pédro** : après `/refresh`, remplacer les deux jetons ; après `PUT /api/me/password` (204), effacer les jetons et revenir à l'écran de connexion ; le champ téléphone vaut `null`, pas `""` ; `API_URL` doit pointer vers le bon port.

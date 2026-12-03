# TP – API REST sécurisée (Spring Boot, PostgreSQL, JWT, Swagger)

API JSON de gestion de **produits** et d'**utilisateurs**. Authentification par email / mot de passe, jeton **JWT (HS256)**, rôles **USER** et **ADMIN**, persistance **PostgreSQL**, démonstration via **Swagger UI**.

## 1. Versions utilisées

| Composant | Version |
|---|---|
| Java | 17 (`<java.version>17</java.version>`) |
| Spring Boot | 3.3.5 |
| Maven | 3.9.x |
| Spring Web | géré par Spring Boot 3.3.5 |
| Sécurité | Spring Security 6.3.x (géré par Spring Boot) |
| JPA | Spring Data JPA / Hibernate 6.5.x (géré par Spring Boot) |
| PostgreSQL | serveur 16 ; pilote JDBC géré par Spring Boot |
| JWT | jjwt 0.12.6 |
| Documentation | springdoc-openapi-starter-webmvc-ui 2.6.0 |
| Tests | JUnit 5, Spring Security Test, Testcontainers (PostgreSQL 16) |

Vérifier le JDK utilisé par Maven : `mvn -v` (ligne « Java version : 17… »).

## 2. Préparer PostgreSQL (base vierge)

Avec un compte d'administration PostgreSQL (le mot de passe de `tp_api` est une valeur **locale** à choisir) :

```bash
psql -U postgres -v tp_api_password='<mot_de_passe_local_a_definir>' -f scripts/01-create-db.sql
```

Le script exécute :

```sql
CREATE ROLE tp_api WITH LOGIN PASSWORD :'tp_api_password' NOSUPERUSER NOCREATEDB NOCREATEROLE NOREPLICATION;
CREATE DATABASE tp_rest OWNER tp_api;
\connect tp_rest
GRANT USAGE, CREATE ON SCHEMA public TO tp_api;   -- droits sur le schéma choisi (public)
```

`tp_api` est propriétaire de `tp_rest`, n'est ni superutilisateur ni autorisé à créer des bases ou rôles. **Spring Boot se connecte uniquement avec `tp_api`.**

## 3. Variables d'environnement

| Variable | Exemple documentaire (sans secret réel) | Usage |
|---|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5432/tp_rest` | URL JDBC → `spring.datasource.url` |
| `DB_USERNAME` | `tp_api` | → `spring.datasource.username` |
| `DB_PASSWORD` | `<mot_de_passe_local_a_definir>` | → `spring.datasource.password` |
| `JWT_SECRET_BASE64` | `<cle_base64_generee_localement>` | Clé de signature JWT |
| `JWT_TTL_SECONDS` | `900` | Validité (15 min) |
| `SPRING_PROFILES_ACTIVE` | `tp` | Profil d'exécution du TP |

Aucun mot de passe ni clé de secours n'est codé en dur. L'application **refuse de démarrer** si `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` ou `JWT_SECRET_BASE64` manque, ou si la clé décodée fait moins de 32 octets.

### Générer la clé JWT (≥ 32 octets aléatoires, encodés en Base64)

```bash
openssl rand -base64 32                       # Linux / macOS / Git Bash
# PowerShell :
[Convert]::ToBase64String((1..32 | ForEach-Object { Get-Random -Maximum 256 }) -as [byte[]])
# Vérifier la taille après décodage (doit afficher 32) :
echo -n "<cle>" | base64 -d | wc -c
```

Une phrase ou une suite de 32 caractères choisie à la main ne convient pas.

### Fichier `.env`

Copier `.env.example` vers `.env` (ignoré par Git) et remplacer les marqueurs. **Spring Boot ne lit pas `.env` automatiquement** : il faut charger les valeurs dans l'environnement du shell avant de lancer :

```bash
set -a; . ./.env; set +a          # bash / zsh
```
Sous PowerShell : `$env:DB_URL="jdbc:postgresql://localhost:5432/tp_rest"` etc. (une ligne par variable).

## 4. Démarrer

```bash
set -a; . ./.env; set +a
mvn spring-boot:run
# ou : mvn clean package && java -jar target/tp-rest-api-1.0.0.jar
```

Swagger UI : **http://localhost:8080/swagger-ui/index.html** (à adapter au port / contexte).
Document OpenAPI : http://localhost:8080/v3/api-docs. Swagger n'est activé que avec le profil `tp`.

### Pourquoi `ddl-auto=update` (profil tp uniquement) ?

`update` compare les entités au schéma existant et **ajoute** ce qui manque sans supprimer les tables ni les lignes : les données survivent aux redémarrages. `create` supprime puis recrée le schéma au démarrage et `create-drop` le supprime aussi à l'arrêt : les données seraient perdues. `update` **ne remplace pas de vraies migrations** et ne corrige pas les contraintes déjà présentes ; hors profil `tp`, la valeur est `none`. Complément SQL reproductible (contraintes `price > 0` et email en minuscules), à lancer après le premier démarrage :

```bash
psql -U tp_api -d tp_rest -f scripts/02-schema-complement.sql
```

Contrôle du schéma : `psql -U tp_api -d tp_rest -c "\d users" -c "\d products"` (contrainte d'unicité `uk_users_email`).

## 5. Premier ADMIN (profil `bootstrap`)

Aucun endpoint d'initialisation public, aucun mot de passe par défaut. Procédure, **une seule instance** :

1. Définir localement des variables temporaires (mots de passe à choisir, jamais commités) :
   ```bash
   export BOOTSTRAP_ADMIN_NAME="Admin Principal"
   export BOOTSTRAP_ADMIN_EMAIL="admin@example.test"
   export BOOTSTRAP_ADMIN_PASSWORD="<mot_de_passe_admin_a_definir>"
   export SPRING_PROFILES_ACTIVE=tp,bootstrap
   mvn spring-boot:run
   ```
2. Au démarrage, le compte est créé (mêmes validations et même hachage BCrypt que toute création) **seulement si aucun ADMIN n'existe**. Si un ADMIN existe, rien n'est modifié. Si aucun ADMIN n'existe mais que l'email est déjà pris, l'initialisation s'arrête avec un message explicite, sans promouvoir ni modifier le compte existant.
3. Arrêter l'application, **retirer le profil bootstrap et les variables** :
   ```bash
   unset BOOTSTRAP_ADMIN_NAME BOOTSTRAP_ADMIN_EMAIL BOOTSTRAP_ADMIN_PASSWORD
   export SPRING_PROFILES_ACTIVE=tp
   mvn spring-boot:run
   ```

### Créer un USER de test

Via Swagger (`POST /api/auth/register`) ou :

```bash
curl -s -X POST http://localhost:8080/api/auth/register -H 'Content-Type: application/json' \
  -d '{"name":"Awa Diop","email":"awa.diop@example.test","password":"<mot_de_passe_user_a_definir>"}'
```
Le serveur attribue `USER` ; fournir `role` renvoie 400.

## 6. URI de l'API

| Méthode | Chemin | Fonction | Accès | Succès |
|---|---|---|---|---|
| POST | `/api/auth/register` | Inscrire un compte USER | Public | 201 |
| POST | `/api/auth/login` | Authentifier et émettre un JWT | Public | 200 |
| GET | `/api/products` | Lister les produits | USER ou ADMIN | 200 |
| GET | `/api/products/{id}` | Consulter un produit | USER ou ADMIN | 200 |
| POST | `/api/products` | Créer un produit | ADMIN | 201 |
| PUT | `/api/products/{id}` | Modifier un produit | ADMIN | 200 |
| DELETE | `/api/products/{id}` | Supprimer un produit | ADMIN | 204 |
| GET | `/api/users` | Lister les utilisateurs | ADMIN | 200 |
| GET | `/api/users/{id}` | Consulter un utilisateur | ADMIN | 200 |
| POST | `/api/users` | Créer un utilisateur et son rôle | ADMIN | 201 |
| PUT | `/api/users/{id}` | Modifier un utilisateur | ADMIN | 200 |
| DELETE | `/api/users/{id}` | Supprimer un utilisateur | ADMIN | 204 |

Erreurs : `{"status":400,"message":"Données invalides","errors":{"price":"Le prix doit être strictement positif"}}` (400, 401, 403, 404, 409, même format partout, y compris Spring Security).

## 7. Choix de sécurité

- **Sans session** (`STATELESS`), sans formulaire de connexion, sans HTTP Basic.
- **CSRF désactivé** : l'API n'utilise aucun cookie d'authentification ; le JWT n'est transmis que dans l'en-tête `Authorization: Bearer <token>`, qu'un site tiers ne peut pas faire ajouter par le navigateur de la victime. Sans cookie d'authentification, il n'y a pas de requête « forgeable » à protéger.
- **JWT HS256**, durée 900 s (`JWT_TTL_SECONDS`), clé externalisée. Contenu : `sub` (id utilisateur), `iat`, `exp` – ni mot de passe ni hachage. Vérifiés avant authentification : signature, algorithme HS256, expiration. Tokens non signés, modifiés ou mal formés → 401.
- **Rôle lu en base à chaque requête** : un compte supprimé → 401 ; un compte rétrogradé perd ses droits ADMIN dès la requête suivante. Rôles → autorités `ROLE_USER` / `ROLE_ADMIN` (`hasRole("ADMIN")` ajoute le préfixe `ROLE_`).
- **BCrypt** pour tous les mots de passe ; mot de passe jamais modifié (espaces conservés), jamais renvoyé ni journalisé. Limite de 72 caractères **et** 72 octets UTF‑8 (limite réelle de BCrypt).
- Connexion : email inconnu et mauvais mot de passe donnent le même 401 générique (avec comparaison BCrypt factice pour égaliser les temps).
- Email : unicité vérifiée dans le service (message lisible → 409) **et** par la contrainte PostgreSQL `uk_users_email` (écritures concurrentes) ; seule cette contrainte est convertie en 409, les autres erreurs SQL restent des 500 génériques sans détail.
- **Limites de révocation (hors périmètre du TP)** : pas de renouvellement (refresh) ni de révocation après changement de mot de passe ; un token déjà émis reste valide jusqu'à expiration (15 min) tant que le compte existe, avec ses droits actuels.

## 8. Tests

```bash
mvn test        # Docker requis (Testcontainers démarre un PostgreSQL 16 séparé de la démo)
```

- `ValidationTest`, `JwtServiceTest` : tests unitaires (limites des champs, clé trop courte, token expiré / altéré / non signé).
- `AuthIntegrationTest`, `ProductIntegrationTest`, `UserAdminIntegrationTest` : tests d'intégration avec la **vraie configuration de sécurité** sur PostgreSQL (rôles, 400/401/403/404/409, base inchangée après refus, absence de `password`/hachage, changement de mot de passe, suppression de compte et changement de rôle avec un token déjà émis, documentation publique, absence de session).
- `PersistenceIntegrationTest` : mapping, persistance, et **doublon d'email normalisé refusé par PostgreSQL** en contournant le service.
- `BootstrapAdminRunnerTest` : création, ADMIN déjà présent, email déjà pris.

## 9. Parcours de démonstration Swagger (10 min)

1. Ouvrir Swagger sans token ; `POST /api/auth/register` → rôle `USER`.
2. `POST /api/auth/login` → copier `accessToken`.
3. **Authorize** : coller le JWT **seul** (sans « Bearer », Swagger l'ajoute).
4. `GET /api/products` → 200 ; `POST /api/products` et `GET /api/users` → 403.
5. Retirer l'autorisation, se connecter en ADMIN, remplacer le token : CRUD produit, puis CRUD utilisateur.
6. Retirer l'autorisation : `GET /api/products` → 401. Montrer une erreur de validation (400) et un conflit d'email (409).

Vérifier dans l'onglet réseau un seul en-tête `Authorization: Bearer <token>`. **Masquer tokens et mots de passe** dans toute capture.

## 10. Structure

`entity` (JPA) · `dto` (requêtes/réponses) · `repository` · `service` (règles métier, validation) · `controller` · `security` (JWT, filtre, config) · `exception` (format d'erreur commun) · `config` (OpenAPI, bootstrap).

# Novera — Serveur (Spring Boot)

Reçoit la synchronisation du desktop, la stocke dans PostgreSQL et expose un **espace parents**
en lecture seule (`/parents/`).

## Démarrer avec Docker

```bash
export NOVERA_API_KEY="$(openssl rand -hex 24)"
export NOVERA_TOKEN_SECRET="$(openssl rand -hex 32)"
docker compose up --build
```

Serveur sur http://localhost:8080 — espace parents sur http://localhost:8080/parents/.
Dans le desktop (Synchronisation), saisir l'adresse du serveur et la valeur de `NOVERA_API_KEY`.

## Sans Docker

Java 21, Maven, une base PostgreSQL, puis :

```bash
export NOVERA_DB_URL=jdbc:postgresql://localhost:5432/novera NOVERA_DB_USER=novera NOVERA_DB_PASSWORD=...
export NOVERA_API_KEY=... NOVERA_TOKEN_SECRET=...   # secret : 16 caractères minimum
mvn spring-boot:run
```

`NOVERA_API_KEY` et `NOVERA_TOKEN_SECRET` sont obligatoires : le serveur refuse de démarrer sans.

## API

| Route | Accès | Rôle |
|---|---|---|
| `GET /api/health` | public | Le serveur répond-il ? |
| `GET /api/sync/ping` | clé `X-Api-Key` | Test de la clé |
| `POST /api/sync/batch` | clé | Reçoit un lot `{deviceId, operations[]}` ; répond `{accepted[], rejected[]}` |
| `GET /api/records/{table}?limit=&after=` | clé | Lit les données synchronisées |
| `POST /api/parents/login` | public (5 échecs / 10 min) | Identifiant + mot de passe → jeton 2 h |
| `GET /api/parents/me` | jeton parent | Élève, moyennes et solde de scolarité de l'année active |

## Stockage

Une seule table `sync_records (table_name, record_id, payload jsonb, deleted, …)`. Les opérations
sont des *upserts* : renvoyer un lot est sans danger. Les suppressions sont conservées (`deleted = true`).
Seules 14 tables métier sont acceptées ; les comptes utilisateurs du desktop n'en font pas partie.

## Tests

`mvn test` — tests de la validation des opérations, des jetons, de la limitation de tentatives,
du masquage des champs sensibles, du choix de l'année et du calcul du solde.

## Solde de scolarité (espace parents)

Même règle que le desktop (`PaiementService.calculerSolde`, `SubventionEtatService`, `SoldeEtudiant`),
reproduite dans `parents/ScolariteCalcul` :

- frais normaux = somme des `frais_scolarite` de la classe de l'élève pour l'année active ;
- réduction = `reduction_palier_cep` ou `reduction_palier_bepc` (`configuration_subvention_etat`)
  si l'élève est `affecte_etat` et que `subvention_active` vaut 1, sinon 0 ;
- frais dus = frais normaux × (1 − réduction / 100) ; payé = somme des `paiements` de l'année active ;
- reste à payer = max(0, frais dus − payé) ; trop-perçu = max(0, payé − frais dus) ;
- statut : `payé` si plus rien n'est dû, `partiellement` si un paiement existe, sinon `impayé`.

Réponse `scolarite` de `/api/parents/me` : `fraisDeLaClasse`, `reductionPourcentage`, `reductionMontant`,
`fraisDus`, `totalPaye`, `resteAPayer`, `tropPercu`, `statut`.

## Limites actuelles

- Un poste desktop par école (voir le README du desktop).
- Solde : les frais et paiements sans année scolaire (synchronisés avant la migration « année
  scolaire » du desktop) sont comptés dans l'année active ; si aucune année n'est connue
  (configuration de l'école jamais synchronisée et aucune moyenne datée), toutes les années sont
  additionnées. Le desktop, lui, ne compte que l'année active.
- Pas encore d'historique des paiements ni de reçus, ni de bulletin PDF, dans l'espace parents.
- Un compte parent est lié à un seul élève (`parents.etudiant_id`).
- Prévoir HTTPS devant le serveur (reverse proxy) avant toute mise en production.

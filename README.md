# grh-backend (Java 17 + Spring Boot 3 + PostgreSQL)

## Lancer
1. Créer la base `grh` : exécuter les scripts SQL de `db/taloha` puis de `db/achat` dans l'ordre donné
   dans [TEST_PROCESSUS_ACHAT.md](TEST_PROCESSUS_ACHAT.md), section « 0.1 Base de données ».
2. Mettre ton mot de passe dans src/main/resources/application.properties
3. mvn spring-boot:run   (IDE : activer le plugin Lombok + "annotation processing")
4. Ouvrir http://localhost:8080  (interface Thymeleaf)
5. API REST testable avec requests.http

Détails sur la connexion et la base : voir AUTHENTIFICATION_ET_BASE.md

## Comptes de test (mot de passe : motdepasse123)
rh@entreprise.mg          -> Administrateur RH : crée les contrats      (/admin/...)
hery.rabe@mail.mg         -> Candidat          : consulte et signe      (/candidat/...)
dg@entreprise.mg          -> Direction générale: valide les contrats    (/dg/...)

## Front Thymeleaf
controller/web/   AuthWeb, AdminContratWeb, AdminEmployeWeb, AdminIntegrationWeb,
                  CandidatContratWeb, CandidatIntegrationWeb, DgContratWeb (@Controller)
web/              SessionUser + AuthInterceptor (accès par rôle)
templates/        login, fragments (en-tête, menu par rôle, messages, badges, confirmation), contrat-detail (commun),
                  admin/{candidats,contrats,contrat-form,travailleur-form,employes,historique-employes,integration},
                  candidat/{contrats,integration}, dg/contrats, proposition/*
static/css/       app.css  (Bootstrap 5 + Open Sans + Font Awesome, chargés par CDN dans fragments.html)
static/js/        app.js   (confirmations, recherche dans les tableaux, validation)

## Architecture (par table : 5 fichiers)
model/       entité JPA (@Entity)            -> 46 classes + Identifiable
repository/  Spring Data JpaRepository
dao/         DAO générique (EntityManager / JPQL) + 1 DAO par entité
service/     GenericService (CRUD) + 1 service par entité
controller/  GenericController (REST CRUD /api/<table-en-kebab-case>)
exception/   404 / 409 / 403 / 400 centralisés
config/      CORS

Écrits à la main : service/ContratCandidatService + controller/ContratCandidatController
(workflow Créé -> Signé -> Validé) et service/EmbaucheService (embauche à la validation du contrat :
création -> le candidat devient employé ; remplacement -> l'occupant est suspendu et archivé, le candidat prend sa place).

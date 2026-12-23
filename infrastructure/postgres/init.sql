-- Une base et un utilisateur par service (ADR-04). Mot de passe : variable
-- SERVICES_DB_PASSWORD du conteneur, venue de .env. Exécuté seulement à la création du volume.
\getenv service_password SERVICES_DB_PASSWORD
CREATE USER auth_service WITH PASSWORD :'service_password';
CREATE DATABASE auth_db OWNER auth_service;
CREATE USER doctor_service WITH PASSWORD :'service_password';
CREATE DATABASE doctor_db OWNER doctor_service;
CREATE USER appointment_service WITH PASSWORD :'service_password';
CREATE DATABASE appointment_db OWNER appointment_service;
CREATE USER notification_service WITH PASSWORD :'service_password';
CREATE DATABASE notification_db OWNER notification_service;
CREATE USER assistant_service WITH PASSWORD :'service_password';
CREATE DATABASE assistant_db OWNER assistant_service;

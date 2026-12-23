-- Une base et un utilisateur par service (ADR-04). Mot de passe : celui
-- de POSTGRES_PASSWORD, venu de .env (rendu). Exécuté seulement à la création du volume.
\getenv pw POSTGRES_PASSWORD
CREATE USER auth_service WITH PASSWORD :'pw';
CREATE DATABASE auth_db OWNER auth_service;
CREATE USER doctor_service WITH PASSWORD :'pw';
CREATE DATABASE doctor_db OWNER doctor_service;
CREATE USER appointment_service WITH PASSWORD :'pw';
CREATE DATABASE appointment_db OWNER appointment_service;
CREATE USER notification_service WITH PASSWORD :'pw';
CREATE DATABASE notification_db OWNER notification_service;
CREATE USER assistant_service WITH PASSWORD :'pw';
CREATE DATABASE assistant_db OWNER assistant_service;

-- Une base et un utilisateur par service (ADR-04). Mots de passe : à remplacer via OpenBao.
CREATE USER auth_service WITH PASSWORD 'changeme';
CREATE DATABASE auth_db OWNER auth_service;
CREATE USER doctor_service WITH PASSWORD 'changeme';
CREATE DATABASE doctor_db OWNER doctor_service;
CREATE USER appointment_service WITH PASSWORD 'changeme';
CREATE DATABASE appointment_db OWNER appointment_service;
CREATE USER notification_service WITH PASSWORD 'changeme';
CREATE DATABASE notification_db OWNER notification_service;
CREATE USER assistant_service WITH PASSWORD 'changeme';
CREATE DATABASE assistant_db OWNER assistant_service;

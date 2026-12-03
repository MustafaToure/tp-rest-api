-- Execute avec un compte d'administration PostgreSQL :
--   psql -U postgres -v tp_api_password='<mot_de_passe_local_a_definir>' -f scripts/01-create-db.sql
CREATE ROLE tp_api WITH LOGIN PASSWORD :'tp_api_password'
    NOSUPERUSER NOCREATEDB NOCREATEROLE NOREPLICATION;

CREATE DATABASE tp_rest OWNER tp_api;

\connect tp_rest
-- Droits pour creer et utiliser ses tables dans le schema public
GRANT USAGE, CREATE ON SCHEMA public TO tp_api;

-- Ejecutar como administrador, mediante psql interactivo.
BEGIN;
CREATE ROLE narco_api LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE NOREPLICATION;
GRANT CONNECT ON DATABASE narcomonitor TO narco_api;
GRANT USAGE ON SCHEMA public TO narco_api;
GRANT SELECT ON public.roles TO narco_api;
COMMIT;
\password narco_api

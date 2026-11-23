BEGIN;
GRANT SELECT ON public.usuarios TO narco_api;
GRANT INSERT (rol_id,nombre,correo,password_hash), UPDATE (activo) ON public.usuarios TO narco_api;
COMMIT;

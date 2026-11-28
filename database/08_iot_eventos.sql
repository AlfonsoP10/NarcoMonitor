BEGIN;
SET LOCAL lock_timeout='5s';
GRANT INSERT(id,usuario_id,tipo,fecha) ON public.alertas TO narco_api;
GRANT INSERT(id,usuario_id,tipo,fecha_inicio,fecha_fin) ON public.episodios TO narco_api;
COMMIT;

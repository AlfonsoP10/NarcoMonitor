BEGIN;
GRANT SELECT, INSERT, UPDATE ON public.eventos TO narco_api;
REVOKE DELETE, TRUNCATE ON public.eventos FROM narco_api;
COMMIT;

BEGIN;

CREATE OR REPLACE FUNCTION public.proteger_administrador()
RETURNS trigger
LANGUAGE plpgsql
SET search_path = pg_catalog, public
AS $$
BEGIN
    IF EXISTS (
        SELECT 1
        FROM public.roles
        WHERE id = OLD.rol_id
          AND nombre = 'ADMIN'
    ) THEN

        IF TG_OP = 'DELETE' THEN
            RAISE EXCEPTION 'ADMIN_NO_ELIMINABLE';
        END IF;

        IF NEW.activo IS DISTINCT FROM TRUE THEN
            RAISE EXCEPTION 'ADMIN_NO_DESACTIVABLE';
        END IF;

        IF NEW.rol_id IS DISTINCT FROM OLD.rol_id THEN
            RAISE EXCEPTION 'ADMIN_ROL_PROTEGIDO';
        END IF;

    END IF;

    IF TG_OP = 'DELETE' THEN
        RETURN OLD;
    END IF;

    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS proteger_administrador
ON public.usuarios;

CREATE TRIGGER proteger_administrador
BEFORE UPDATE OR DELETE ON public.usuarios
FOR EACH ROW
EXECUTE FUNCTION public.proteger_administrador();

COMMIT;

BEGIN;
SET LOCAL lock_timeout = '5s';
CREATE OR REPLACE FUNCTION public.registrar_alerta_ocular() RETURNS trigger
LANGUAGE plpgsql SECURITY INVOKER SET search_path = pg_catalog, public AS $$
BEGIN
    IF NEW.alarma_activada THEN
        INSERT INTO public.alertas(id, usuario_id, tipo, fecha)
        VALUES (NEW.id, NEW.usuario_id, 'CIERRE_OCULAR_PROLONGADO', NEW.fecha_inicio)
        ON CONFLICT (id) DO NOTHING;
        IF NOT EXISTS (SELECT 1 FROM public.alertas WHERE id = NEW.id AND usuario_id = NEW.usuario_id AND tipo = 'CIERRE_OCULAR_PROLONGADO' AND fecha = NEW.fecha_inicio) THEN
            RAISE EXCEPTION 'Conflicto de identidad de alerta ocular';
        END IF;
    END IF;
    RETURN NEW;
END;
$$;
DROP TRIGGER IF EXISTS alerta_ocular_evento ON public.eventos;
CREATE TRIGGER alerta_ocular_evento AFTER INSERT OR UPDATE ON public.eventos
FOR EACH ROW EXECUTE FUNCTION public.registrar_alerta_ocular();
INSERT INTO public.alertas(id, usuario_id, tipo, fecha)
SELECT id, usuario_id, 'CIERRE_OCULAR_PROLONGADO', fecha_inicio FROM public.eventos WHERE alarma_activada
ON CONFLICT (id) DO NOTHING;
DO $$ BEGIN
IF EXISTS (SELECT 1 FROM public.eventos e JOIN public.alertas a ON a.id=e.id WHERE e.alarma_activada AND (a.usuario_id<>e.usuario_id OR a.tipo<>'CIERRE_OCULAR_PROLONGADO' OR a.fecha<>e.fecha_inicio)) THEN
RAISE EXCEPTION 'Conflicto de identidad en historial'; END IF;
END $$;
COMMIT;

BEGIN;

-- Restringir las actualizaciones de eventos.
REVOKE UPDATE ON TABLE public.eventos FROM narco_api;

REVOKE UPDATE (
    id,
    usuario_id,
    fecha_inicio,
    umbral_ear
) ON TABLE public.eventos FROM narco_api;

GRANT UPDATE (
    fecha_fin,
    duracion_ms,
    ear_minimo,
    alarma_activada,
    estado,
    motivo_finalizacion
) ON TABLE public.eventos TO narco_api;

-- Restringir la insercion de sesiones.
REVOKE INSERT ON TABLE public.sesiones FROM narco_api;

REVOKE INSERT (
    fecha_revocacion
) ON TABLE public.sesiones FROM narco_api;

GRANT INSERT (
    id,
    usuario_id,
    fecha_creacion,
    fecha_expiracion
) ON TABLE public.sesiones TO narco_api;

COMMIT;

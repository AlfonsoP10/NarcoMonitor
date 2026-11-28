
BEGIN;

CREATE TABLE public.sesiones (
    id UUID PRIMARY KEY,

    usuario_id UUID NOT NULL,

    fecha_creacion TIMESTAMPTZ NOT NULL
        DEFAULT CURRENT_TIMESTAMP,

    fecha_expiracion TIMESTAMPTZ NOT NULL,

    fecha_revocacion TIMESTAMPTZ,

    CONSTRAINT fk_sesiones_usuario
        FOREIGN KEY (usuario_id)
        REFERENCES public.usuarios(id)
        ON DELETE CASCADE,

    CONSTRAINT chk_sesiones_expiracion
        CHECK (fecha_expiracion > fecha_creacion),

    CONSTRAINT chk_sesiones_revocacion
        CHECK (
            fecha_revocacion IS NULL
            OR fecha_revocacion >= fecha_creacion
        )
);

CREATE INDEX idx_sesiones_usuario
    ON public.sesiones (usuario_id);

CREATE INDEX idx_sesiones_expiracion
    ON public.sesiones (fecha_expiracion);

CREATE INDEX idx_sesiones_usuario_activas
    ON public.sesiones (
        usuario_id,
        fecha_expiracion
    )
    WHERE fecha_revocacion IS NULL;

REVOKE ALL ON TABLE public.sesiones
    FROM PUBLIC;

REVOKE ALL ON TABLE public.sesiones
    FROM narco_api;

GRANT SELECT, INSERT
    ON TABLE public.sesiones
    TO narco_api;

GRANT UPDATE (fecha_revocacion)
    ON TABLE public.sesiones
    TO narco_api;

COMMIT;

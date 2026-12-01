\set ON_ERROR_STOP on
\getenv api_password NARCO_API_PASSWORD
BEGIN;

CREATE TABLE roles (
 id integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
 nombre varchar(30) NOT NULL UNIQUE,
 descripcion text
);
INSERT INTO roles(nombre,descripcion) VALUES ('ADMIN','Administrador'),('USUARIO','Usuario de monitoreo');
CREATE TABLE usuarios (
 id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
 rol_id integer NOT NULL REFERENCES roles(id),
 nombre varchar(120) NOT NULL,
 correo varchar(254) NOT NULL,
 password_hash text NOT NULL,
 activo boolean NOT NULL DEFAULT true,
 fecha_creacion timestamptz NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX usuarios_correo_unico ON usuarios(lower(correo));
CREATE TABLE eventos (
 id uuid PRIMARY KEY,
 usuario_id uuid NOT NULL REFERENCES usuarios(id),
 fecha_inicio timestamptz NOT NULL,
 fecha_fin timestamptz,
 duracion_ms bigint NOT NULL CHECK (duracion_ms >= 0),
 ear_minimo real NOT NULL CHECK (ear_minimo >= 0 AND ear_minimo < 'Infinity'::real),
 umbral_ear real NOT NULL CHECK (umbral_ear > 0 AND umbral_ear < 'Infinity'::real),
 alarma_activada boolean NOT NULL,
 estado varchar(20) NOT NULL CHECK (estado IN ('EN_CURSO','FINALIZADO','INTERRUMPIDO')),
 motivo_finalizacion text,
 CHECK (fecha_fin IS NULL OR fecha_fin >= fecha_inicio)
);
CREATE INDEX eventos_usuario_fecha ON eventos(usuario_id, fecha_inicio DESC);
CREATE TABLE sesiones_monitoreo (
 id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
 usuario_id uuid NOT NULL REFERENCES usuarios(id),
 fecha_inicio timestamptz NOT NULL,
 fecha_fin timestamptz,
 duracion_ms bigint CHECK (duracion_ms >= 0),
 CHECK (fecha_fin IS NULL OR fecha_fin >= fecha_inicio)
);
CREATE INDEX sesiones_usuario_fecha ON sesiones_monitoreo(usuario_id, fecha_inicio DESC);

-- Ejecutar como administrador, mediante psql interactivo.

CREATE ROLE narco_api LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE NOREPLICATION;

GRANT USAGE ON SCHEMA public TO narco_api;
GRANT SELECT ON public.roles TO narco_api;



GRANT SELECT ON public.usuarios TO narco_api;
GRANT INSERT (rol_id,nombre,correo,password_hash), UPDATE (activo) ON public.usuarios TO narco_api;


GRANT SELECT, INSERT, UPDATE ON public.eventos TO narco_api;
REVOKE DELETE, TRUNCATE ON public.eventos FROM narco_api;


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


SET LOCAL lock_timeout = '5s';
CREATE TABLE public.dispositivos_iot (
 id uuid PRIMARY KEY DEFAULT gen_random_uuid(), usuario_id uuid NOT NULL REFERENCES public.usuarios(id),
 nombre varchar(80) NOT NULL CHECK (length(trim(nombre))>0), tipo varchar(40) NOT NULL,
 fecha_creacion timestamptz NOT NULL DEFAULT now(), fecha_desvinculacion timestamptz,
 UNIQUE(usuario_id,id), CHECK(fecha_desvinculacion IS NULL OR fecha_desvinculacion>=fecha_creacion)
);
CREATE TABLE public.lecturas_sensor (
 id uuid PRIMARY KEY, usuario_id uuid NOT NULL, dispositivo_id uuid NOT NULL,
 magnitud varchar(40) NOT NULL, unidad varchar(20) NOT NULL, valor double precision NOT NULL CHECK(valor > '-Infinity'::float8 AND valor < 'Infinity'::float8),
 fecha_medicion timestamptz NOT NULL, fecha_recepcion timestamptz NOT NULL DEFAULT now(),
 FOREIGN KEY(usuario_id,dispositivo_id) REFERENCES public.dispositivos_iot(usuario_id,id)
);
CREATE INDEX lecturas_dispositivo_fecha ON public.lecturas_sensor(usuario_id,dispositivo_id,fecha_medicion DESC,id);
CREATE TABLE public.alertas (
 id uuid PRIMARY KEY, usuario_id uuid NOT NULL REFERENCES public.usuarios(id),
 tipo varchar(40) NOT NULL, fecha timestamptz NOT NULL, fecha_reconocimiento timestamptz,
 CHECK(fecha_reconocimiento IS NULL OR fecha_reconocimiento>=fecha)
);
CREATE INDEX alertas_usuario_fecha ON public.alertas(usuario_id,fecha DESC,id);
CREATE TABLE public.episodios (
 id uuid PRIMARY KEY, usuario_id uuid NOT NULL REFERENCES public.usuarios(id),
 fecha_inicio timestamptz NOT NULL, fecha_fin timestamptz NOT NULL CHECK(fecha_fin>=fecha_inicio),
 tipo varchar(40) NOT NULL
);
CREATE INDEX episodios_usuario_fecha ON public.episodios(usuario_id,fecha_inicio DESC,id);
CREATE TABLE public.preferencias_usuario (
 usuario_id uuid PRIMARY KEY REFERENCES public.usuarios(id), tema varchar(10) NOT NULL DEFAULT 'CLARO' CHECK(tema IN ('CLARO','OSCURO')),
 actualizado_en timestamptz NOT NULL DEFAULT now()
);
REVOKE ALL ON public.dispositivos_iot,public.lecturas_sensor,public.alertas,public.episodios,public.preferencias_usuario FROM PUBLIC,narco_api;
GRANT SELECT ON public.dispositivos_iot,public.lecturas_sensor,public.alertas,public.episodios,public.preferencias_usuario TO narco_api;
GRANT INSERT(usuario_id,nombre,tipo), UPDATE(fecha_desvinculacion) ON public.dispositivos_iot TO narco_api;
GRANT INSERT(id,usuario_id,dispositivo_id,magnitud,unidad,valor,fecha_medicion) ON public.lecturas_sensor TO narco_api;
GRANT UPDATE(fecha_reconocimiento) ON public.alertas TO narco_api;
GRANT INSERT(usuario_id,tema), UPDATE(tema,actualizado_en) ON public.preferencias_usuario TO narco_api;


SET LOCAL lock_timeout='5s';
GRANT INSERT(id,usuario_id,tipo,fecha) ON public.alertas TO narco_api;
GRANT INSERT(id,usuario_id,tipo,fecha_inicio,fecha_fin) ON public.episodios TO narco_api;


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

SELECT format('GRANT CONNECT ON DATABASE %I TO narco_api', current_database()) \gexec
ALTER ROLE narco_api PASSWORD :'api_password';
COMMIT;

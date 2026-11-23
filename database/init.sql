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
COMMIT;

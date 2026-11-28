import bcrypt from 'bcryptjs';
import jwt from 'jsonwebtoken';
import { randomUUID, createHmac } from 'node:crypto';
import { rateLimit } from 'express-rate-limit';
import { pool } from './db.js';

const secret = process.env.JWT_SECRET;

if (!secret || secret.length < 64) {
    throw new Error(
        'JWT_SECRET debe tener al menos 64 caracteres'
    );
}

const JWT_ISSUER = 'narcomonitor';
const JWT_AUDIENCE = 'narcomonitor-client';
const JWT_DURACION_SEGUNDOS = 3600;

const base = `
    SELECT
        u.id,
        u.nombre,
        u.correo,
        u.activo,
        r.nombre AS rol
    FROM public.usuarios u
    JOIN public.roles r ON r.id = u.rol_id
`;

const dummy = await bcrypt.hash(
    'dummy-password-not-an-account',
    12
);

const limit = rateLimit({
    windowMs: 15 * 60 * 1000,
    limit: 20,
    standardHeaders: true,
    legacyHeaders: false,
    message: {
        error: 'DEMASIADOS_INTENTOS'
    }
});

// Límite adicional por cuenta, incluso para correos inexistentes.
const limiteCuenta = rateLimit({
    windowMs: 15 * 60 * 1000,
    limit: 10,
    standardHeaders: true,
    legacyHeaders: false,
    keyGenerator: req => createHmac('sha256', secret)
        .update(req.body.correo.toLowerCase()).digest('hex'),
    skip: req => !email(req.body?.correo) || !pass(req.body?.password),
    message: { error: 'DEMASIADOS_INTENTOS' }
});

const email = x =>
    typeof x === 'string' &&
    x.length <= 254 &&
    /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(x);

const pass = x =>
    typeof x === 'string' &&
    x.length >= 12 &&
    Buffer.byteLength(x, 'utf8') <= 72;

const uuid = x =>
    typeof x === 'string' &&
    /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i.test(x);

function noCache(req, res, next) {
    res.set('Cache-Control', 'no-store');
    res.set('Pragma', 'no-cache');
    next();
}

function tokenInvalido(res) {
    return res.status(401).json({
        error: 'TOKEN_INVALIDO'
    });
}

export async function auth(req, res, next) {
    res.set('Cache-Control', 'no-store');
    res.set('Pragma', 'no-cache');

    let claims;

    try {
        const match = /^Bearer ([^ ]+)$/.exec(
            req.get('authorization') || ''
        );

        if (!match) {
            return tokenInvalido(res);
        }

        claims = jwt.verify(match[1], secret, {
            algorithms: ['HS256'],
            issuer: JWT_ISSUER,
            audience: JWT_AUDIENCE
        });

        if (
            !claims ||
            typeof claims !== 'object' ||
            !uuid(claims.sub) ||
            !uuid(claims.jti) ||
            !Number.isInteger(claims.exp)
        ) {
            return tokenInvalido(res);
        }

    } catch {
        return tokenInvalido(res);
    }

    const { rows } = await pool.query(
        `
        ${base}
        JOIN public.sesiones s
            ON s.usuario_id = u.id
        WHERE u.id = $1
          AND s.id = $2
          AND s.fecha_revocacion IS NULL
          AND s.fecha_expiracion > CURRENT_TIMESTAMP
        `,
        [claims.sub, claims.jti]
    );

    if (!rows.length) {
        return tokenInvalido(res);
    }

    if (!rows[0].activo) {
        return res.status(401).json({
            error: 'CUENTA_NO_DISPONIBLE'
        });
    }

    req.usuario = rows[0];
    req.sesionId = claims.jti;

    next();
}

function admin(req, res, next) {
    if (req.usuario.rol !== 'ADMIN') {
        return res.status(403).json({
            error: 'ACCESO_DENEGADO'
        });
    }

    next();
}

export function installAuth(app) {

    app.use('/api/auth', noCache);

    // REGISTRO DE USUARIOS

    app.post('/api/auth/register', limit, async (req, res) => {
        const { nombre, correo, password } = req.body || {};

        if (
            typeof nombre !== 'string' ||
            !nombre.trim() ||
            nombre.trim().length > 120 ||
            !email(correo) ||
            !pass(password)
        ) {
            return res.status(400).json({
                error: 'DATOS_INVALIDOS'
            });
        }

        const hash = await bcrypt.hash(password, 12);

        try {
            const { rows } = await pool.query(
                `
                INSERT INTO public.usuarios (
                    rol_id,
                    nombre,
                    correo,
                    password_hash
                )
                VALUES (
                    (
                        SELECT id
                        FROM public.roles
                        WHERE nombre = 'USUARIO'
                    ),
                    $1,
                    $2,
                    $3
                )
                RETURNING id, nombre, correo, activo
                `,
                [
                    nombre.trim(),
                    correo.toLowerCase(),
                    hash
                ]
            );

            res.status(201).json({
                usuario: {
                    ...rows[0],
                    rol: 'USUARIO'
                }
            });

        } catch (e) {
            if (e.code === '23505') {
                return res.status(409).json({
                    error: 'CORREO_REGISTRADO'
                });
            }

            throw e;
        }
    });

    // INICIO DE SESIÓN

    app.post('/api/auth/login', limit, limiteCuenta, async (req, res) => {
        const { correo, password } = req.body || {};

        if (!email(correo) || !pass(password)) {
            return res.status(400).json({
                error: 'DATOS_INVALIDOS'
            });
        }

        const { rows } = await pool.query(
            `
            SELECT
                u.id,
                u.nombre,
                u.correo,
                u.activo,
                u.password_hash,
                r.nombre AS rol
            FROM public.usuarios u
            JOIN public.roles r ON r.id = u.rol_id
            WHERE lower(u.correo) = $1
            `,
            [correo.toLowerCase()]
        );

        const u = rows[0];

        const valid = await bcrypt.compare(
            password,
            u?.password_hash || dummy
        );

        if (!u || !u.activo || !valid) {
            return res.status(401).json({
                error: 'CREDENCIALES_INVALIDAS'
            });
        }

        const c = await pool.connect();
        try {
            await c.query('BEGIN');
            const { rows: actuales } = await c.query(`
                SELECT u.id, u.nombre, u.correo, u.activo, u.password_hash, r.nombre AS rol
                FROM public.usuarios u JOIN public.roles r ON r.id = u.rol_id
                WHERE u.id = $1 FOR SHARE OF u`, [u.id]);
            const actual = actuales[0];
            if (!actual || !actual.activo || actual.password_hash !== u.password_hash ||
                actual.correo.toLowerCase() !== correo.toLowerCase()) {
                await c.query('ROLLBACK');
                return res.status(401).json({ error: 'CREDENCIALES_INVALIDAS' });
            }
            const { password_hash, ...usuario } = actual;

            const sesionId = randomUUID();

            const token = jwt.sign(
                { rol: actual.rol },
                secret,
                {
                    algorithm: 'HS256',
                    subject: u.id,
                    jwtid: sesionId,
                    issuer: JWT_ISSUER,
                    audience: JWT_AUDIENCE,
                    expiresIn: JWT_DURACION_SEGUNDOS
                }
            );

            const claims = jwt.decode(token);

            await c.query(
                `
                INSERT INTO public.sesiones (
                    id,
                    usuario_id,
                    fecha_creacion,
                    fecha_expiracion
                )
                VALUES (
                    $1,
                    $2,
                    to_timestamp($3),
                    to_timestamp($4)
                )
                `,
                [
                    sesionId,
                    u.id,
                    claims.iat,
                    claims.exp
                ]
            );

            await c.query('COMMIT');
            res.json({
                token,
                usuario
            });
        } catch (err) {
            await c.query('ROLLBACK');
            throw err;
        } finally {
            c.release();
        }
    });

    // VERIFICACIÓN DE SESIÓN

    app.get('/api/auth/me', auth, (req, res) => {
        res.json({
            usuario: req.usuario
        });
    });

    // CIERRE DE SESIÓN Y REVOCACIÓN DEL JWT

    app.post('/api/auth/logout', auth, async (req, res) => {
        await pool.query(
            `
            UPDATE public.sesiones
            SET fecha_revocacion = CURRENT_TIMESTAMP
            WHERE id = $1
              AND usuario_id = $2
              AND fecha_revocacion IS NULL
            `,
            [
                req.sesionId,
                req.usuario.id
            ]
        );

        res.json({
            estado: 'OK',
            mensaje: 'SESION_CERRADA'
        });
    });

    // CONSULTA ADMINISTRATIVA DE USUARIOS

    app.get(
        '/api/admin/usuarios',
        auth,
        admin,
        async (req, res) => {
            const { rows } = await pool.query(
                `
                ${base}
                ORDER BY u.fecha_creacion DESC
                LIMIT 100
                `
            );

            res.json({
                usuarios: rows
            });
        }
    );

    // ACTIVACIÓN Y DESACTIVACIÓN DE USUARIOS

    app.patch(
        '/api/admin/usuarios/:id/estado',
        auth,
        admin,
        async (req, res) => {
            const { id } = req.params;
            const { activo } = req.body || {};

            if (!uuid(id) || typeof activo !== 'boolean') {
                return res.status(400).json({
                    error: 'DATOS_INVALIDOS'
                });
            }

            const c = await pool.connect();

            try {
                await c.query('BEGIN');

                const { rows } = await c.query(
                    `
                    UPDATE public.usuarios
                    SET activo = $1
                    WHERE id = $2
                      AND rol_id = (
                          SELECT id
                          FROM public.roles
                          WHERE nombre = 'USUARIO'
                      )
                    RETURNING id, activo
                    `,
                    [activo, id]
                );

                if (!rows.length) {
                    await c.query('ROLLBACK');

                    return res.status(404).json({
                        error: 'USUARIO_NO_ENCONTRADO'
                    });
                }

                if (!activo) {
                    await c.query(
                        `
                        UPDATE public.sesiones
                        SET fecha_revocacion = CURRENT_TIMESTAMP
                        WHERE usuario_id = $1
                          AND fecha_revocacion IS NULL
                        `,
                        [id]
                    );
                }

                await c.query('COMMIT');

                res.json({
                    usuario: rows[0]
                });

            } catch (err) {
                await c.query('ROLLBACK');
                throw err;

            } finally {
                c.release();
            }
        }
    );
}

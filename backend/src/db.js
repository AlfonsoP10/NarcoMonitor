import pg from 'pg';
import { readFileSync } from 'node:fs';
const mode = process.env.NARCO_DB_TLS || 'local';
if (!['local', 'verify', 'private'].includes(mode)) throw new Error('NARCO_DB_TLS invalido');
if (mode === 'private' && !process.env.PGHOST?.endsWith('.railway.internal')) throw new Error('Modo private requiere DNS privado Railway');
const ssl = mode === 'local' ? { ca: readFileSync('/tls/ca.crt', 'utf8'), rejectUnauthorized: true, servername: 'db' }
  : mode === 'verify' ? { rejectUnauthorized: true, ...(process.env.PG_CA_CERT ? { ca: process.env.PG_CA_CERT } : {}) } : false;
export const pool = new pg.Pool({
  max: 5,
  connectionTimeoutMillis: 3000,
  statement_timeout: 3000,
  ssl
});
pool.on('error', err => console.error('Error de conexión PostgreSQL:', err.code || 'DB_ERROR'));

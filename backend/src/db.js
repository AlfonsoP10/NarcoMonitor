import pg from 'pg';
import { readFileSync } from 'node:fs';
export const pool = new pg.Pool({
  max: 5,
  connectionTimeoutMillis: 3000,
  statement_timeout: 3000,
  ssl: { ca: readFileSync('/tls/ca.crt', 'utf8'), rejectUnauthorized: true, servername: 'db' }
});
pool.on('error', err => console.error('Error de conexión PostgreSQL:', err.code || 'DB_ERROR'));

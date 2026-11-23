import pg from 'pg';
export const pool = new pg.Pool({ max: 5, connectionTimeoutMillis: 3000, statement_timeout: 3000 });
pool.on('error', err => console.error('Error de conexión PostgreSQL:', err.code || 'DB_ERROR'));

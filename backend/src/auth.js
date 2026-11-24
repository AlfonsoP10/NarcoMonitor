import bcrypt from 'bcryptjs';
import jwt from 'jsonwebtoken';
import { rateLimit } from 'express-rate-limit';
import { pool } from './db.js';
const secret = process.env.JWT_SECRET;
if (!secret || secret.length < 64) throw new Error('JWT_SECRET debe tener al menos 64 caracteres');
const base = `SELECT u.id,u.nombre,u.correo,u.activo,r.nombre AS rol FROM usuarios u JOIN roles r ON r.id=u.rol_id`;
const dummy = await bcrypt.hash('dummy-password-not-an-account',12);
const limit = rateLimit({windowMs: 15*60*1000, limit: 20, standardHeaders: true, legacyHeaders: false, message:{error:'DEMASIADOS_INTENTOS'}});
const email = x => typeof x === 'string' && x.length <= 254 && /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(x);
const pass = x => typeof x === 'string' && x.length >= 12 && Buffer.byteLength(x,'utf8') <= 72;
const uuid = x => /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i.test(x);
export async function auth(req,res,next) {
 let claims;
 try { const m = /^Bearer ([^ ]+)$/.exec(req.get('authorization') || ''); if(!m) throw Error(); claims=jwt.verify(m[1],secret,{algorithms:['HS256'],issuer:'narcomonitor',audience:'narcomonitor-client'}); if(typeof claims.sub !== 'string' || !uuid(claims.sub)) throw Error(); }
 catch { return res.status(401).json({error:'TOKEN_INVALIDO'}); }
 const {rows}=await pool.query(base+' WHERE u.id=$1 AND u.activo=true',[claims.sub]);
 if(!rows.length) return res.status(401).json({error:'CUENTA_NO_DISPONIBLE'});
 req.usuario=rows[0]; next();
}
function admin(req,res,next){if(req.usuario.rol!=='ADMIN') return res.status(403).json({error:'ACCESO_DENEGADO'});next();}
export function installAuth(app){
 app.post('/api/auth/register',limit,async(req,res)=>{
  const {nombre,correo,password}=req.body||{};
  if(typeof nombre!=='string'||!nombre.trim()||nombre.trim().length>120||!email(correo)||!pass(password)) return res.status(400).json({error:'DATOS_INVALIDOS'});
  const hash=await bcrypt.hash(password,12);
  try {const {rows}=await pool.query(`INSERT INTO usuarios (rol_id,nombre,correo,password_hash) VALUES ((SELECT id FROM roles WHERE nombre='USUARIO'),$1,$2,$3) RETURNING id,nombre,correo,activo`,[nombre.trim(),correo.toLowerCase(),hash]);res.status(201).json({usuario:{...rows[0],rol:'USUARIO'}});}
  catch(e){if(e.code==='23505') return res.status(409).json({error:'CORREO_REGISTRADO'});throw e;}
 });
 app.post('/api/auth/login',limit,async(req,res)=>{
  const {correo,password}=req.body||{};
  if(!email(correo)||!pass(password)) return res.status(400).json({error:'DATOS_INVALIDOS'});
  const {rows}=await pool.query(base.replace('u.activo,','u.activo,u.password_hash,')+' WHERE lower(u.correo)=$1',[correo.toLowerCase()]);
  const u=rows[0]; const valid=await bcrypt.compare(password,u?.password_hash||dummy);
  if(!u||!u.activo||!valid) return res.status(401).json({error:'CREDENCIALES_INVALIDAS'});
  const {password_hash,...usuario}=u;
  const token=jwt.sign({rol:u.rol},secret,{algorithm:'HS256',subject:u.id,issuer:'narcomonitor',audience:'narcomonitor-client',expiresIn:'1h'});
  res.json({token,usuario});
 });
 app.get('/api/auth/me',auth,(req,res)=>res.json({usuario:req.usuario}));
 app.get('/api/admin/usuarios',auth,admin,async(req,res)=>{const {rows}=await pool.query(base+' ORDER BY u.fecha_creacion DESC LIMIT 100');res.json({usuarios:rows});});
 app.patch('/api/admin/usuarios/:id/estado',auth,admin,async(req,res)=>{
  const {id}=req.params; const {activo}=req.body||{};
  if(!uuid(id)||typeof activo!=='boolean') return res.status(400).json({error:'DATOS_INVALIDOS'});
  const {rows}=await pool.query(`UPDATE usuarios SET activo=$1 WHERE id=$2 AND rol_id=(SELECT id FROM roles WHERE nombre='USUARIO') RETURNING id,activo`,[activo,id]);
  if(!rows.length) return res.status(404).json({error:'USUARIO_NO_ENCONTRADO'}); res.json({usuario:rows[0]});
 });
}

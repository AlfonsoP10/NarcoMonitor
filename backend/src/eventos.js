import { auth } from './auth.js';
import { pool } from './db.js';
const uuid = x => typeof x === 'string' && /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i.test(x);
const estados = ['EN_CURSO','FINALIZADO','INTERRUMPIDO'];
const campos = ['fecha_inicio','fecha_fin','duracion_ms','ear_minimo','umbral_ear','alarma_activada','estado','motivo_finalizacion'];
const fecha = x => typeof x === 'string' && /^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(\.\d{1,3})?(Z|[+-]\d{2}:\d{2})$/.test(x) && Number.isFinite(Date.parse(x));
const real = x => typeof x === 'number' && Number.isFinite(Math.fround(x));
const invalido = res => res.status(400).json({error:'DATOS_INVALIDOS'});
const ausente = res => res.status(404).json({error:'EVENTO_NO_ENCONTRADO'});
function valido(e){
 return fecha(e.fecha_inicio) && (e.fecha_fin===null || (fecha(e.fecha_fin)&&Date.parse(e.fecha_fin)>=Date.parse(e.fecha_inicio))) && Number.isSafeInteger(e.duracion_ms)&&e.duracion_ms>=0 && real(e.ear_minimo)&&e.ear_minimo>=0 && real(e.umbral_ear)&&Math.fround(e.umbral_ear)>0 && typeof e.alarma_activada==='boolean' && estados.includes(e.estado) && (e.motivo_finalizacion===null || (typeof e.motivo_finalizacion==='string'&&e.motivo_finalizacion.length<=200)) && (e.estado==='EN_CURSO'?e.fecha_fin===null:e.fecha_fin!==null);
}
const objeto = b => b && typeof b==='object' && !Array.isArray(b);
const normalizar = e => ({...e,duracion_ms:Number(e.duracion_ms)});
export function installEventos(app){
 app.post('/api/eventos',auth,async(req,res)=>{
  const b=req.body;
  if(!objeto(b)||!uuid(b.id)||Object.keys(b).some(k=>k!=='id'&&!campos.includes(k))) return invalido(res);
  const e={...b,fecha_fin:b.fecha_fin??null,motivo_finalizacion:b.motivo_finalizacion??null};
  if(!valido(e)) return invalido(res);
  const {rows}=await pool.query(`INSERT INTO public.eventos (id,usuario_id,${campos.join(',')}) VALUES ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10) ON CONFLICT (id) DO NOTHING RETURNING *`,[e.id,req.usuario.id,...campos.map(k=>e[k])]);
  if(rows.length) return res.status(201).json({evento:normalizar(rows[0])});
  const existente=await pool.query('SELECT * FROM public.eventos WHERE id=$1 AND usuario_id=$2',[e.id,req.usuario.id]);
  if(!existente.rows.length) return res.status(409).json({error:'EVENTO_CONFLICTO'});
  const r=existente.rows[0];
  const igual=campos.every(k=>['fecha_inicio','fecha_fin'].includes(k)?(r[k]===null&&e[k]===null)||(r[k]!==null&&e[k]!==null&&new Date(r[k]).getTime()===Date.parse(e[k])):k==='duracion_ms'?Number(r[k])===e[k]:['ear_minimo','umbral_ear'].includes(k)?Math.fround(r[k])===Math.fround(e[k]):r[k]===e[k]);
  if(!igual) return res.status(409).json({error:'EVENTO_CONFLICTO'});
  res.json({evento:normalizar(r),duplicado:true});
 });
 app.get('/api/eventos',auth,async(req,res)=>{
  const {desde,hasta,estado,limite='50',offset='0'}=req.query;
  if(Object.keys(req.query).some(k=>!['desde','hasta','estado','limite','offset'].includes(k)) || (desde!==undefined&&!fecha(desde))||(hasta!==undefined&&!fecha(hasta))||(desde&&hasta&&Date.parse(desde)>=Date.parse(hasta))||(estado!==undefined&&!estados.includes(estado))||typeof limite!=='string'||typeof offset!=='string'||!/^\d+$/.test(limite)||!/^\d+$/.test(offset)||Number(limite)<1||Number(limite)>100||Number(offset)>1000000) return invalido(res);
  const p=[req.usuario.id], w=['usuario_id=$1'];
  if(desde){p.push(desde);w.push(`fecha_inicio >= $${p.length}`);}
  if(hasta){p.push(hasta);w.push(`fecha_inicio < $${p.length}`);}
  if(estado){p.push(estado);w.push(`estado = $${p.length}`);}
  const where=w.join(' AND ');
  const total=await pool.query(`SELECT count(*)::int AS total FROM public.eventos WHERE ${where}`,p);
  p.push(Number(limite),Number(offset));
  const {rows}=await pool.query(`SELECT * FROM public.eventos WHERE ${where} ORDER BY fecha_inicio DESC,id DESC LIMIT $${p.length-1} OFFSET $${p.length}`,p);
  res.json({eventos:rows.map(normalizar),total:total.rows[0].total,limite:Number(limite),offset:Number(offset)});
 });
 app.get('/api/eventos/:id',auth,async(req,res)=>{
  if(!uuid(req.params.id)) return invalido(res);
  const {rows}=await pool.query('SELECT * FROM public.eventos WHERE id=$1 AND usuario_id=$2',[req.params.id,req.usuario.id]);
  if(!rows.length) return ausente(res);res.json({evento:normalizar(rows[0])});
 });
 app.patch('/api/eventos/:id',auth,async(req,res)=>{
  const b=req.body, modificables=campos.filter(k=>!['fecha_inicio','umbral_ear'].includes(k));
  if(!uuid(req.params.id)||!objeto(b)||!Object.keys(b).length||Object.keys(b).some(k=>!modificables.includes(k))) return invalido(res);
  const c=await pool.connect();
  try{
   await c.query('BEGIN');
   const {rows}=await c.query('SELECT * FROM public.eventos WHERE id=$1 AND usuario_id=$2 FOR UPDATE',[req.params.id,req.usuario.id]);
   if(!rows.length){await c.query('ROLLBACK');return ausente(res);}
   const r=normalizar(rows[0]);
   const e={...r,fecha_inicio:r.fecha_inicio.toISOString(),fecha_fin:r.fecha_fin?.toISOString()??null,...b};
   if(!valido(e)){await c.query('ROLLBACK');return invalido(res);}
   if(r.estado!=='EN_CURSO'||e.duracion_ms<r.duracion_ms||Math.fround(e.ear_minimo)>Math.fround(r.ear_minimo)||(r.alarma_activada&&!e.alarma_activada)){await c.query('ROLLBACK');return res.status(409).json({error:'TRANSICION_INVALIDA'});}
   const p=[req.params.id,req.usuario.id,...modificables.map(k=>e[k])];
   const result=await c.query(`UPDATE public.eventos SET ${modificables.map((k,i)=>`${k}=$${i+3}`).join(',')} WHERE id=$1 AND usuario_id=$2 RETURNING *`,p);
   await c.query('COMMIT');res.json({evento:normalizar(result.rows[0])});
  }catch(err){await c.query('ROLLBACK');throw err;}finally{c.release();}
 });
}

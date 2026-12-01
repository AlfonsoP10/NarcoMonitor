import { auth } from './auth.js';
import { pool } from './db.js';
const live = new Map();
const ttl = 2000;
const prune = () => { for (const [k,v] of live) if(Date.now()-v.at>=ttl) live.delete(k); };
setInterval(prune,1000).unref();
const num=(v,min,max)=>typeof v==='number'&&Number.isFinite(v)&&v>=min&&v<=max;
const count=v=>Number.isSafeInteger(v)&&num(v,0,4294967295);
const keys=['dispositivo_id','roll','pitch','abajo','arriba','izq','der','errores','hz','bpm','spo2','cardio_edad_ms'];
const eventValid=e=>e&&typeof e==='object'&&Object.keys(e).length===7&&['ABAJO','ARRIBA','IZQUIERDA','DERECHA'].includes(e.direccion)&&count(e.inicio_ms)&&count(e.duracion_ms)&&num(e.pico,0,180)&&num(e.velocidad,0,2000)&&typeof e.estado==='string'&&e.estado.length<=32&&(e.clase===null||['BREVE','PROLONGADO','SOSTENIDO'].includes(e.clase));
export function installTelemetria(app){
 app.post('/api/iot/vivo',auth,async(req,res)=>{
  const b=req.body;
  if(!b||(Object.keys(b).length!==keys.length+(Object.hasOwn(b,'eventos')?1:0)+(['alerta_nivel','alerta_duracion_ms','mpu_valido'].filter(k=>Object.hasOwn(b,k)).length))||!keys.every(k=>Object.hasOwn(b,k))||typeof b.dispositivo_id!=='string'||! /^[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}$/i.test(b.dispositivo_id)||!(b.mpu_valido===false ? ['roll','pitch','abajo','arriba','izq','der','errores','hz'].every(k=>b[k]===null) : num(b.roll,-180,180)&&num(b.pitch,-180,180)&&['abajo','arriba','izq','der','errores'].every(k=>count(b[k])))||!(b.hz===null||num(b.hz,0,200))||!(b.bpm===null&&b.spo2===null&&b.cardio_edad_ms===null||num(b.bpm,30,220)&&num(b.spo2,0,100)&&count(b.cardio_edad_ms)&&b.cardio_edad_ms<=360000))return res.status(400).json({error:'DATOS_INVALIDOS'});
  if(Object.hasOwn(b,'eventos')&&(!Array.isArray(b.eventos)||b.eventos.length>20||!b.eventos.every(eventValid)))return res.status(400).json({error:'EVENTOS_INVALIDOS'});
  if(['alerta_nivel','alerta_duracion_ms','mpu_valido'].some(k=>Object.hasOwn(b,k))&&(![0,1,2].includes(b.alerta_nivel)||!count(b.alerta_duracion_ms)||typeof b.mpu_valido!=='boolean'||(!b.mpu_valido&&(b.alerta_nivel!==0||b.alerta_duracion_ms!==0))))return res.status(400).json({error:'ALERTA_INVALIDA'});
  const d=await pool.query('SELECT id FROM public.dispositivos_iot WHERE id=$1 AND usuario_id=$2 AND fecha_desvinculacion IS NULL',[b.dispositivo_id,req.usuario.id]);
  if(!d.rowCount)return res.sendStatus(404);
  prune(); if(!live.has(req.sesionId)&&live.size>=1000)return res.sendStatus(503);
  live.set(req.sesionId,{at:Date.now(),user:req.usuario.id,body:b});res.json({ok:true});
 });
 app.get('/api/iot/vivo',auth,async(req,res)=>{
  prune();const candidates=[...live].filter(([,v])=>v.user===req.usuario.id);
  if(!candidates.length)return res.json({estado:'NO_VERIFICADO'});
  const {rows}=await pool.query('SELECT s.id FROM public.sesiones s WHERE s.usuario_id=$1 AND s.id=ANY($2::uuid[]) AND s.fecha_revocacion IS NULL AND s.fecha_expiracion>CURRENT_TIMESTAMP',[req.usuario.id,candidates.map(([k])=>k)]);
  const allowed=new Set(rows.map(r=>r.id));const valid=candidates.filter(([k,v])=>allowed.has(k)&&live.get(k)===v&&Date.now()-v.at<ttl);
  if(valid.length!==1)return res.json({estado:valid.length?'MULTIPLES_CAPTURAS':'NO_VERIFICADO'});
  const [k,v]=valid[0];const d=await pool.query('SELECT id FROM public.dispositivos_iot WHERE id=$1 AND usuario_id=$2 AND fecha_desvinculacion IS NULL',[v.body.dispositivo_id,req.usuario.id]);
  if(!d.rowCount||live.get(k)!==v||Date.now()-v.at>=ttl)return res.json({estado:'NO_VERIFICADO'});
  res.json({estado:'ACTIVO',...v.body,edad_ms:Date.now()-v.at});
 });
}

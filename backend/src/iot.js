import { auth } from './auth.js';
import { pool } from './db.js';
const uuid = x => typeof x === 'string' && /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i.test(x);
const texto = (x,n) => typeof x === 'string' && x.trim().length > 0 && x.length <= n && !/[\x00-\x1f\x7f]/.test(x);
const campos = (b,ks) => b && typeof b === 'object' && !Array.isArray(b) && Object.keys(b).length === ks.length && ks.every(k=>Object.hasOwn(b,k));
const fecha = x => typeof x === 'string' && /^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(\.\d{1,3})?Z$/.test(x) && Number.isFinite(Date.parse(x)) && Date.parse(x)<=Date.now()+60000;
const bad = res => res.status(400).json({error:'DATOS_INVALIDOS'});
const missing = res => res.status(404).json({error:'RECURSO_NO_ENCONTRADO'});
const page = q => Object.keys(q).every(k=>['limite','offset'].includes(k)) && [q.limite??'50',q.offset??'0'].every(x=>typeof x==='string'&&/^\d+$/.test(x)) && Number(q.limite??50)>=1 && Number(q.limite??50)<=100 && Number(q.offset??0)<=1000000 ? [Number(q.limite??50),Number(q.offset??0)] : null;
// Volatile, bounded telemetry. Never persist biometric samples.
const live = new Map();
const ttl = 5000;
const prune = () => { const now=Date.now(); for(const [k,v] of live) if(now-v.at>=ttl) live.delete(k); };
setInterval(prune,1000).unref();
const number = (v,max) => typeof v==='number' && Number.isFinite(v) && v>=0 && v<=max;
const nullable = (v,max) => v===null || number(v,max);
export function installIoT(app) {
 app.post('/api/monitoreo/vivo',auth,async(req,res)=>{
  const b=req.body;
  if(!campos(b,['activo','captura','ear','umbral','segundos','cierre_ms','contador','alarma','cerrados']) ||
   !['activo','captura','alarma','cerrados'].every(k=>typeof b[k]==='boolean') ||
   !nullable(b.ear,10)||!nullable(b.umbral,10)||!nullable(b.cierre_ms,86400000)||
   !Number.isSafeInteger(b.segundos)||!number(b.segundos,31536000)||!Number.isSafeInteger(b.contador)||!number(b.contador,2147483647)||
   (!b.captura&&(b.ear!==null||b.cierre_ms!==null||b.cerrados))||(!b.activo&&(b.captura||b.alarma)))return bad(res);
  prune(); const key=req.sesionId;
  if(!b.activo){live.delete(key);return res.json({ok:true});}
  if(!live.has(key)&&live.size>=1000)return res.status(503).json({error:'CAPACIDAD_TEMPORAL'});
  const now=Date.now(); const prev=live.get(key);
  const serie=(prev&&prev.usuario===req.usuario.id&&b.segundos>=prev.body.segundos?prev.serie:[]).filter(x=>now-x.t<=12000);
  serie.push({t:now,ear:b.ear});
  live.set(key,{usuario:req.usuario.id,at:now,body:b,serie:serie.slice(-24)});
  res.json({ok:true});
 });
 app.get('/api/monitoreo/vivo',auth,async(req,res)=>{
  prune();
  const candidates=[...live.entries()].filter(([,v])=>v.usuario===req.usuario.id);
  if(!candidates.length)return res.json({estado:'NO_VERIFICADO'});
  const {rows}=await pool.query('SELECT id FROM public.sesiones WHERE usuario_id=$1 AND id=ANY($2::uuid[]) AND fecha_revocacion IS NULL AND fecha_expiracion>CURRENT_TIMESTAMP',[req.usuario.id,candidates.map(([k])=>k)]);
  const allowed=new Set(rows.map(r=>r.id));
  const valid=candidates.filter(([k,v])=>allowed.has(k)&&live.get(k)===v&&Date.now()-v.at<ttl).sort((a,b)=>b[1].at-a[1].at);
  if(!valid.length)return res.json({estado:'NO_VERIFICADO'});
  if(valid.length>1)return res.json({estado:'MULTIPLES_CAPTURAS'});
  const [key,v]=valid[0];
  res.json({estado:'ACTIVO',...v.body,serie:v.serie,edad_ms:Date.now()-v.at});
 });
 app.get('/api/dispositivos',auth,async(req,res)=>{
  const p=page(req.query); if(!p)return bad(res);
  const {rows}=await pool.query('SELECT * FROM public.dispositivos_iot WHERE usuario_id=$1 ORDER BY fecha_creacion DESC,id LIMIT $2 OFFSET $3',[req.usuario.id,...p]);res.json({dispositivos:rows});
 });
 app.post('/api/dispositivos/vincular',auth,async(req,res)=>{
  const b=req.body;if(!campos(b,['nombre','tipo'])||!texto(b.nombre,80)||!texto(b.tipo,40))return bad(res);
  const {rows}=await pool.query('INSERT INTO public.dispositivos_iot(usuario_id,nombre,tipo) VALUES($1,$2,$3) RETURNING *',[req.usuario.id,b.nombre.trim(),b.tipo.trim()]);res.status(201).json({dispositivo:rows[0]});
 });
 app.get('/api/dispositivos/:id',auth,async(req,res)=>{
  if(!uuid(req.params.id))return bad(res);const {rows}=await pool.query('SELECT * FROM public.dispositivos_iot WHERE usuario_id=$1 AND id=$2',[req.usuario.id,req.params.id]);if(!rows.length)return missing(res);res.json({dispositivo:rows[0]});
 });
 app.post('/api/dispositivos/:id/desvincular',auth,async(req,res)=>{
  if(!uuid(req.params.id))return bad(res);const {rows}=await pool.query('UPDATE public.dispositivos_iot SET fecha_desvinculacion=COALESCE(fecha_desvinculacion,GREATEST(clock_timestamp(),fecha_creacion)) WHERE usuario_id=$1 AND id=$2 RETURNING *',[req.usuario.id,req.params.id]);if(!rows.length)return missing(res);res.json({dispositivo:rows[0]});
 });
 app.post('/api/lecturas/lote',auth,async(req,res)=>{
  const b=req.body;if(!campos(b,['dispositivo_id','lecturas'])||!uuid(b.dispositivo_id)||!Array.isArray(b.lecturas)||b.lecturas.length<1||b.lecturas.length>50||!b.lecturas.every(l=>campos(l,['id','magnitud','unidad','valor','fecha_medicion'])&&uuid(l.id)&&texto(l.magnitud,40)&&texto(l.unidad,20)&&typeof l.valor==='number'&&Number.isFinite(l.valor)&&fecha(l.fecha_medicion))||new Set(b.lecturas.map(l=>l.id.toLowerCase())).size!==b.lecturas.length)return bad(res);
  const c=await pool.connect();try{
   await c.query('BEGIN');const d=await c.query('SELECT id FROM public.dispositivos_iot WHERE usuario_id=$1 AND id=$2 AND fecha_desvinculacion IS NULL FOR SHARE',[req.usuario.id,b.dispositivo_id]);if(!d.rowCount){await c.query('ROLLBACK');return missing(res);}
   let insertadas=0;for(const l of [...b.lecturas].sort((a,b)=>a.id.toLowerCase().localeCompare(b.id.toLowerCase()))){const p=[l.id,req.usuario.id,b.dispositivo_id,l.magnitud,l.unidad,l.valor,l.fecha_medicion];const r=await c.query('INSERT INTO public.lecturas_sensor(id,usuario_id,dispositivo_id,magnitud,unidad,valor,fecha_medicion) VALUES($1,$2,$3,$4,$5,$6,$7) ON CONFLICT(id) DO NOTHING',p);if(r.rowCount){insertadas++;continue;}const e=await c.query('SELECT id FROM public.lecturas_sensor WHERE id=$1 AND usuario_id=$2 AND dispositivo_id=$3 AND magnitud=$4 AND unidad=$5 AND valor=$6 AND fecha_medicion=$7',p);if(!e.rowCount){await c.query('ROLLBACK');return res.status(409).json({error:'LECTURA_CONFLICTO'});}}
   await c.query('COMMIT');res.status(insertadas?201:200).json({insertadas,duplicadas:b.lecturas.length-insertadas});
  }catch(e){await c.query('ROLLBACK');throw e;}finally{c.release();}
 });
 app.get('/api/dispositivos/:id/lecturas',auth,async(req,res)=>{
  const p=page(req.query);if(!p||!uuid(req.params.id))return bad(res);const d=await pool.query('SELECT id FROM public.dispositivos_iot WHERE usuario_id=$1 AND id=$2',[req.usuario.id,req.params.id]);if(!d.rowCount)return missing(res);const {rows}=await pool.query('SELECT * FROM public.lecturas_sensor WHERE usuario_id=$1 AND dispositivo_id=$2 ORDER BY fecha_medicion DESC,id LIMIT $3 OFFSET $4',[req.usuario.id,req.params.id,...p]);res.json({lecturas:rows});
 });
 for(const [tabla,col] of [['alertas','fecha'],['episodios','fecha_inicio']]) app.get('/api/'+tabla,auth,async(req,res)=>{const p=page(req.query);if(!p)return bad(res);const {rows}=await pool.query(`SELECT * FROM public.${tabla} WHERE usuario_id=$1 ORDER BY ${col} DESC,id LIMIT $2 OFFSET $3`,[req.usuario.id,...p]);res.json({[tabla]:rows});});
 app.post('/api/alertas/:id/reconocer',auth,async(req,res)=>{if(!uuid(req.params.id))return bad(res);const {rows}=await pool.query('UPDATE public.alertas SET fecha_reconocimiento=COALESCE(fecha_reconocimiento,GREATEST(clock_timestamp(),fecha)) WHERE usuario_id=$1 AND id=$2 RETURNING *',[req.usuario.id,req.params.id]);if(!rows.length)return missing(res);res.json({alerta:rows[0]});});
 app.get('/api/preferencias',auth,async(req,res)=>{const {rows}=await pool.query('SELECT tema,actualizado_en FROM public.preferencias_usuario WHERE usuario_id=$1',[req.usuario.id]);res.json({preferencias:rows[0]??{tema:'CLARO',actualizado_en:null}});});
 app.patch('/api/preferencias',auth,async(req,res)=>{if(!campos(req.body,['tema'])||!['CLARO','OSCURO'].includes(req.body.tema))return bad(res);const {rows}=await pool.query('INSERT INTO public.preferencias_usuario(usuario_id,tema) VALUES($1,$2) ON CONFLICT(usuario_id) DO UPDATE SET tema=EXCLUDED.tema,actualizado_en=clock_timestamp() RETURNING tema,actualizado_en',[req.usuario.id,req.body.tema]);res.json({preferencias:rows[0]});});
 // Explicit reports from authenticated clients, never inferred clinical diagnoses.
 for (const [tabla, columnas] of [['alertas',['tipo','fecha']],['episodios',['tipo','fecha_inicio','fecha_fin']]]) {
  app.post('/api/'+tabla,auth,async(req,res)=>{
   const b=req.body;
   if(!campos(b,['id',...columnas])||!uuid(b.id)||!texto(b.tipo,40)||!columnas.filter(k=>k!=='tipo').every(k=>fecha(b[k]))||(tabla==='episodios'&&Date.parse(b.fecha_fin)<Date.parse(b.fecha_inicio)))return bad(res);
   const p=[b.id,req.usuario.id,...columnas.map(k=>b[k])];
   const names=['id','usuario_id',...columnas];
   const r=await pool.query(`INSERT INTO public.${tabla}(${names.join(',')}) VALUES(${names.map((_,i)=>'$'+(i+1)).join(',')}) ON CONFLICT(id) DO NOTHING RETURNING *`,p);
   const key=tabla==='alertas'?'alerta':'episodio';
   if(r.rowCount)return res.status(201).json({[key]:r.rows[0]});
   const e=await pool.query(`SELECT * FROM public.${tabla} WHERE ${names.map((k,i)=>k+'=$'+(i+1)).join(' AND ')}`,p);
   if(!e.rowCount)return res.status(409).json({error:'REGISTRO_CONFLICTO'});
   res.json({[key]:e.rows[0],duplicado:true});
  });
 }
 app.get('/api/monitoreo/resumen',auth,async(req,res)=>{const {rows}=await pool.query(`SELECT (SELECT count(*)::int FROM public.dispositivos_iot WHERE usuario_id=$1 AND fecha_desvinculacion IS NULL) AS dispositivos_registrados,(SELECT max(fecha_recepcion) FROM public.lecturas_sensor WHERE usuario_id=$1) AS ultima_recepcion`,[req.usuario.id]);res.json({...rows[0],estado_remoto:'NO_VERIFICADO'});});
}

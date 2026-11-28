import 'dart:convert';
import 'package:flutter/material.dart';
import 'package:http/http.dart' as http;
import '../services/auth_service.dart';
import '../core/theme/theme_preferences.dart';

class IotPanel extends StatefulWidget {
 const IotPanel({super.key, required this.kind, required this.token, required this.onUnauthorized});
 final String kind, token;
 final VoidCallback onUnauthorized;
 @override State<IotPanel> createState()=>_IotPanelState();
}
class _IotPanelState extends State<IotPanel> {
 final name=TextEditingController(), type=TextEditingController();
 final client=http.Client();
 bool busy=false;
 String status='Sin consulta';
 String? selected, remoteTheme;
 int offset=0;
 List<dynamic> rows=[], readings=[];
 @override void initState(){super.initState(); run();}
 @override void dispose(){client.close();name.dispose();type.dispose();super.dispose();}
 Future<Map<String,dynamic>> request(String path,{String method='GET',Map<String,dynamic>? body}) async {
  final req=http.Request(method,Uri.parse('${AuthService.base}/api/$path'));
  req.followRedirects=false;
  req.headers.addAll({'Authorization':'Bearer ${widget.token}','Content-Type':'application/json'});
  if(body!=null) req.body=jsonEncode(body);
  final r=await client.send(req).then(http.Response.fromStream).timeout(const Duration(seconds:15));
  if(r.statusCode==401){if(mounted) widget.onUnauthorized();throw Exception('Sesión no válida');}
  if(r.statusCode<200||r.statusCode>=300) throw Exception('Solicitud rechazada');
  return jsonDecode(r.body) as Map<String,dynamic>;
 }
 Future<void> run([String action='',String id='',int? page]) async {
  if(busy||!mounted)return;
  final target=page??offset;
  setState((){busy=true;status='Consultando…';});
  try {
   final kind=widget.kind;
   if(action=='register') await request('dispositivos/vincular',method:'POST',body:{'nombre':name.text.trim(),'tipo':type.text.trim()});
   if(action=='unlink') await request('dispositivos/$id/desvincular',method:'POST',body:{});
   if(action=='ack') await request('alertas/$id/reconocer',method:'POST',body:{});
   if(action=='save') await request('preferencias',method:'PATCH',body:{'tema':themePreference.value==ThemeMode.dark?'OSCURO':'CLARO'});
   final data=await request(kind=='preferencias'?kind:'$kind?limite=20&offset=$target');
   final detail=action=='read'?await request('dispositivos/$id/lecturas?limite=20'):null;
   if(!mounted)return;
   setState((){
    if(kind=='preferencias') {remoteTheme=data['preferencias']['tema'] as String; if(action=='apply'&&['CLARO','OSCURO'].contains(remoteTheme))setThemePreference(remoteTheme=='OSCURO');}
    else {rows=data[kind] as List;offset=target;}
    selected=detail==null?null:id; readings=detail==null?[]:detail['lecturas'] as List;
    if(action=='register'){name.clear();type.clear();}
    status='Consulta completada';
   });
  }catch(_){if(mounted)setState((){rows=[];readings=[];selected=null;remoteTheme=null;status='No se pudo confirmar la operación. Actualiza antes de reintentar.';});}
  finally{if(mounted)setState(()=>busy=false);}
 }
 @override Widget build(BuildContext context){
  final kind=widget.kind;
  return Column(crossAxisAlignment:CrossAxisAlignment.start,children:[
   Text(status), if(busy) const LinearProgressIndicator(),
   OutlinedButton(onPressed:busy?null:()=>run(),child:const Text('Actualizar')),
   if(kind=='preferencias') ...[
    Text('Tema de la cuenta: ${remoteTheme??"No verificado"}'),
    Wrap(spacing:8,children:[OutlinedButton(onPressed:busy?null:()=>run('apply'),child:const Text('Aplicar tema de la cuenta')),FilledButton(onPressed:busy?null:()=>run('save'),child:const Text('Guardar tema local en cuenta'))]),
   ] else ...[
    if(kind=='dispositivos') ...[
     const Text('Registro lógico; conexión física no verificada.'),
     TextField(controller:name,maxLength:80,decoration:const InputDecoration(labelText:'Nombre')),
     TextField(controller:type,maxLength:40,decoration:const InputDecoration(labelText:'Tipo')),
     FilledButton(onPressed:busy?null:(){if(name.text.trim().isNotEmpty&&type.text.trim().isNotEmpty)run('register','',0);},child:const Text('Registrar dispositivo')),
    ],
    if(rows.isEmpty&&status=='Consulta completada')const Text('Sin registros en esta página'),
    for(final r in rows) Card(child:Padding(padding:const EdgeInsets.all(12),child:Column(crossAxisAlignment:CrossAxisAlignment.start,children:[
     Text('${r[kind=="dispositivos"?"nombre":"tipo"]}',style:Theme.of(context).textTheme.titleMedium),
     if(kind=='dispositivos') ...[
      Text('Tipo: ${r["tipo"]}'),Text(r['fecha_desvinculacion']==null?'Registrado · conexión no verificada':'Desvinculado'),
      Wrap(spacing:8,children:[OutlinedButton(onPressed:busy?null:()=>run('read',r['id'] as String),child:const Text('Consultar lecturas')),if(r['fecha_desvinculacion']==null)OutlinedButton(onPressed:busy?null:()=>run('unlink',r['id'] as String),child:const Text('Desvincular registro'))]),
      if(selected==r['id']) ...[const Text('Últimas 20 lecturas almacenadas (no en vivo)'),if(readings.isEmpty)const Text('Sin lecturas'),for(final l in readings)Text('${l["magnitud"]}: ${l["valor"]} ${l["unidad"]} · ${l["fecha_medicion"]}')],
     ] else if(kind=='alertas') ...[
      Text('${r["fecha"]}'),Text(r['fecha_reconocimiento']==null?'Sin reconocer':'Reconocida'),if(r['fecha_reconocimiento']==null)OutlinedButton(onPressed:busy?null:()=>run('ack',r['id'] as String),child:const Text('Reconocer registro')),
     ] else Text('${r["fecha_inicio"]} — ${r["fecha_fin"]}'),
    ]))),
    Wrap(spacing:8,children:[OutlinedButton(onPressed:busy||offset==0?null:()=>run('','',offset-20),child:const Text('Anterior')),OutlinedButton(onPressed:busy||rows.length!=20||offset>=1000000?null:()=>run('','',offset+20),child:const Text('Siguiente'))]),
   ],
  ]);
 }
}

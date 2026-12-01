import 'dart:async';
import 'dart:convert';
import 'dart:math' as math;
import 'package:flutter/material.dart';
import 'package:web/web.dart' as audio;
import 'dart:js_interop';
import 'package:fl_chart/fl_chart.dart';
import 'package:http/http.dart' as http;
import '../services/auth_service.dart';

class PhysicalIotPanel extends StatefulWidget {
  const PhysicalIotPanel({super.key, required this.token, required this.onUnauthorized});
  final String token;
  final VoidCallback onUnauthorized;
  @override State<PhysicalIotPanel> createState() => _PhysicalIotPanelState();
}
class _PhysicalIotPanelState extends State<PhysicalIotPanel> {
  final client = http.Client();
  Timer? timer, expiry;
  bool busy = false;
  audio.AudioContext? audioContext;
  int lastLevel = 0;
  bool soundEnabled = false;
  Timer? alarmTimer;
  audio.GainNode? activeGain;
  void stopAlarm() {
    alarmTimer?.cancel(); alarmTimer = null;
    activeGain?.gain.value = 0;
    activeGain = null;
  }
  void tone(int level) {
    final ac = audioContext;
    if (!soundEnabled || ac == null) return;
    try {
      activeGain?.gain.value = 0;
      final gain = ac.createGain();
      activeGain = gain;
      gain.gain.value = 0.12;
      gain.connect(ac.destination);
      final start = ac.currentTime;
      for (var i = 0; i < (level == 2 ? 3 : 2); i++) {
        final osc = ac.createOscillator();
        osc.frequency.value = level == 2 ? (i.isEven ? 880 : 1100) : 440;
        osc.connect(gain);
        final at = start + i * (level == 2 ? 0.38 : 0.4);
        osc.start(at);
        osc.stop(at + (level == 2 ? 0.30 : 0.25));
      }
    } catch (_) { /* visual alert remains available */ }
  }
  void syncAlarm(int level) {
    if (level == lastLevel) return;
    stopAlarm();
    lastLevel = level;
    if (!soundEnabled || level == 0) return;
    tone(level);
    if (level == 2) {
      alarmTimer = Timer.periodic(const Duration(milliseconds: 1300), (_) {
        if (mounted && soundEnabled && lastLevel == 2) tone(2);
        else stopAlarm();
      });
    }
  }
  Future<void> enableSound() async {
    try {
      final ac = audioContext ??= audio.AudioContext();
      await ac.resume().toDart;
      if (!mounted) return;
      setState(() => soundEnabled = true);
      final level = lastLevel;
      lastLevel = 0;
      syncAlarm(level);
    } catch (_) { if (mounted) setState(() => soundEnabled = false); }
  }
  void testSound() {
    if (!soundEnabled || lastLevel != 0) return;
    stopAlarm();
    tone(2);
  }
  Map<String,dynamic>? data;
  String status = 'Esperando telemetría';
  final clock = Stopwatch()..start();
  final samples = <(double,double,double)>[];
  final events = <String>[];
  @override void initState() { super.initState(); refresh(); timer = Timer.periodic(const Duration(milliseconds: 500), (_) => refresh()); }
  @override void dispose() { timer?.cancel(); expiry?.cancel(); stopAlarm(); client.close(); audioContext?.close(); super.dispose(); }
  void clear(String message) { stopAlarm(); setState(() { lastLevel = 0; data = null; status = message; samples.clear(); events.clear(); }); }
  Future<void> refresh() async {
    if (busy || !mounted) return;
    busy = true;
    final started = clock.elapsedMilliseconds;
    try {
      final r = await client.get(Uri.parse('${AuthService.base}/api/iot/vivo'), headers: {'Authorization':'Bearer ${widget.token}'}).timeout(const Duration(seconds: 4));
      if (!mounted) return;
      if (r.statusCode == 401) { clear('Sesión no autorizada'); widget.onUnauthorized(); return; }
      if (r.statusCode != 200) throw Exception('HTTP');
      final v = jsonDecode(r.body) as Map<String,dynamic>;
      final remaining = 2000 - ((v['edad_ms'] as num?)?.toInt() ?? 2000) - (clock.elapsedMilliseconds-started);
      expiry?.cancel();
      if (v['estado'] != 'ACTIVO' || remaining <= 0) { clear(v['estado']=='MULTIPLES_CAPTURAS'?'Múltiples capturas':'Sin conexión verificada'); return; }
      setState(() {
        final now = clock.elapsedMilliseconds / 1000;
        if (data?['dispositivo_id'] != v['dispositivo_id']) { samples.clear(); events.clear(); }
        for (final item in [('abajo','Abajo'),('arriba','Arriba'),('izq','Izquierda'),('der','Derecha')]) {
          final old = data?[item.$1]; final next = v[item.$1];
          if (old is num && next is num && next > old) events.insert(0,'${TimeOfDay.now().format(context)} · ${item.$2} +${next-old}');
        }
        if (events.length > 20) events.removeRange(20,events.length);
        if (v['mpu_valido'] != true) samples.clear();
        if (v['mpu_valido'] == true && v['roll'] is num && v['pitch'] is num) samples.add((now,(v['roll'] as num).toDouble(),(v['pitch'] as num).toDouble()));
        samples.removeWhere((p)=>now-p.$1>60);
        data = v; status = v['mpu_valido'] == true ? 'Telemetría recibida' : 'ESP32 conectado · MPU6050 no disponible';
      });
      final level = v['mpu_valido'] == true ? (v['alerta_nivel'] as int? ?? 0) : 0;
      syncAlarm(level);
      expiry = Timer(Duration(milliseconds:remaining), () { if(mounted) clear('Sin conexión verificada'); });
    } catch (_) { if (mounted) clear('Comunicación no confirmada'); } finally { busy=false; }
  }
  String metric(String key, String unit, [int decimals=0]) { final v=data?[key]; return v is num?'${v.toStringAsFixed(decimals)} $unit':'—'; }
  double cardWidth = 180;
  Widget tile(String name,String value,IconData icon) => SizedBox(width:cardWidth,child:Card(child:Padding(padding:const EdgeInsets.all(16),child:Column(crossAxisAlignment:CrossAxisAlignment.start,children:[Icon(icon,color:Theme.of(context).colorScheme.primary),const SizedBox(height:8),Text(name),Text(value,style:Theme.of(context).textTheme.headlineSmall)]))));
  Widget angle(String name,String key,String description) => SizedBox(width:cardWidth,child:Card(child:Padding(padding:const EdgeInsets.all(16),child:Column(children:[Text(name),SizedBox(height:110,width:180,child:CustomPaint(painter:_AnglePainter((data?[key] as num?)?.toDouble(),Theme.of(context).colorScheme.primary,Theme.of(context).colorScheme.outline))),Text(metric(key,'°',1),style:Theme.of(context).textTheme.headlineSmall),Text(description,textAlign:TextAlign.center)]))));
  @override Widget build(BuildContext context) {
    final t=Theme.of(context); final now=clock.elapsedMilliseconds/1000;
    final age=data?['cardio_edad_ms']; final recent=age is num && age+(data?['edad_ms'] as num? ?? 0)<120000;
    final rollColor=t.colorScheme.primary; final pitchColor=Colors.blue.shade600;
    final limit=samples.fold<double>(60,(m,p)=>math.max(m,math.max(p.$2.abs(),p.$3.abs())));
    final range=(limit/15).ceil()*15.0;
    final level = data?['mpu_valido'] == true ? (data?['alerta_nivel'] as int? ?? 0) : 0;
    final verified = data?['mpu_valido'] == true;
    final history=(data?['eventos'] as List?) ?? const [];
    return LayoutBuilder(builder:(context,constraints){
    cardWidth=constraints.maxWidth.isFinite?math.max(140,(constraints.maxWidth-36)/(constraints.maxWidth>=850?4:constraints.maxWidth>=340?2:1)):180;
    return Column(crossAxisAlignment:CrossAxisAlignment.start,children:[
      Wrap(spacing:10,runSpacing:8,crossAxisAlignment:WrapCrossAlignment.center,children:[
        Text('Sensores IoT · NARCOALERT',style:t.textTheme.headlineMedium),const IotBetaLabel(),
      ]),const SizedBox(height:8),Row(children:[Icon(data != null ? Icons.sensors : Icons.cloud_off_outlined,size:18,color:t.colorScheme.primary),const SizedBox(width:8),Expanded(child:Text(status,style:t.textTheme.titleMedium))]),const SizedBox(height:20),
      Card(child:Padding(padding:const EdgeInsets.all(16),child:Column(crossAxisAlignment:CrossAxisAlignment.start,children:[
        Wrap(spacing:12,runSpacing:8,crossAxisAlignment:WrapCrossAlignment.center,children:[
          Text('Sistema de alertas',style:t.textTheme.titleLarge),
          FilterChip(avatar:Icon(soundEnabled ? Icons.volume_up : Icons.volume_off),label:Text(soundEnabled ? 'Sonido activo' : 'Sonido desactivado'),selected:soundEnabled,onSelected:(on){if(on){enableSound();}else{stopAlarm();setState(()=>soundEnabled=false);}}),
          OutlinedButton.icon(onPressed:soundEnabled && level==0 && verified ? testSound : null,icon:const Icon(Icons.play_arrow),label:const Text('Probar sonido')),
        ]),const SizedBox(height:12),
        Container(width:double.infinity,padding:const EdgeInsets.all(20),decoration:BoxDecoration(color:!verified?t.colorScheme.surfaceContainerHighest:level==2?Colors.red.shade900:level==1?Colors.amber.shade900:const Color(0xFF164B50),borderRadius:BorderRadius.circular(16)),child:DefaultTextStyle.merge(style:TextStyle(color:verified?Colors.white:t.colorScheme.onSurface),child:Column(crossAxisAlignment:CrossAxisAlignment.start,children:[
          Row(children:[Icon(!verified?Icons.cloud_off_outlined:level==2?Icons.notification_important:level==1?Icons.warning_amber_rounded:Icons.shield_outlined,size:36,color:verified?Colors.white:t.colorScheme.onSurface),const SizedBox(width:12),Expanded(child:Column(crossAxisAlignment:CrossAxisAlignment.start,children:[
            Text(!verified?'ESTADO NO VERIFICADO':'NIVEL $level · ${['MONITOREO','PRECAUCIÓN','ALERTA'][level.clamp(0,2).toInt()]}',style:const TextStyle(fontSize:12,fontWeight:FontWeight.w700,letterSpacing:1)),
            Text(!verified?'Esperando datos válidos':level==2?'Inclinación sostenida':level==1?'Advertencia de inclinación':'Sin alerta de inclinación',style:TextStyle(fontSize:22,fontWeight:FontWeight.w700,color:verified?Colors.white:t.colorScheme.onSurface)),
          ]))]),const SizedBox(height:16),
          Wrap(spacing:32,runSpacing:12,children:[Column(crossAxisAlignment:CrossAxisAlignment.start,children:[const Text('Duración'),Text(verified?'${((data?['alerta_duracion_ms'] as num? ?? 0)/1000).toStringAsFixed(2)} s':'—',style:const TextStyle(fontSize:26,fontWeight:FontWeight.bold))]),Column(crossAxisAlignment:CrossAxisAlignment.start,children:[const Text('Pitch'),Text(verified?metric('pitch','°',1):'—',style:const TextStyle(fontSize:26,fontWeight:FontWeight.bold))])]),
          const SizedBox(height:8),Text(!verified?'No se puede confirmar el estado del MPU6050.':level>0?'Recupera la posición neutra de la cabeza.':'Monitoreo de movimiento activo.'),
        ]))),const SizedBox(height:12),
        Row(children:[for(var i=0;i<3;i++) Expanded(child:Padding(padding:const EdgeInsets.symmetric(horizontal:3),child:Column(children:[Container(height:5,decoration:BoxDecoration(color:verified&&level==i?[const Color(0xFF0D9488),Colors.amber,Colors.red][i]:t.colorScheme.outlineVariant,borderRadius:BorderRadius.circular(4))),const SizedBox(height:5),Text(['Normal','Advertencia','Alerta'][i],textAlign:TextAlign.center,style:t.textTheme.labelSmall)])))]),
        const SizedBox(height:8),Text('Umbrales experimentales: 1 s / 3 s. El sonido se detiene al recuperar la posición, silenciar o perder datos válidos.',style:t.textTheme.bodySmall),
      ]))),const SizedBox(height:20),
      Text('Reloj LH719(G)',style:t.textTheme.titleLarge),
      Text(age is num ? (recent ? 'Medición disponible' : 'Medición antigua · conexión BLE no confirmada') : 'Sin medición disponible'),
      Wrap(spacing:12,runSpacing:12,children:[tile('Frecuencia cardíaca',metric('bpm','BPM'),Icons.favorite_border),tile('Saturación de oxígeno',metric('spo2','%'),Icons.water_drop_outlined)]),
      Text(age is num?'Última medición: ${age~/1000} s antes del envío${recent?'':' · lectura antigua'}':'Sin medición reciente del reloj'),
      const SizedBox(height:20),Text('Movimiento de cabeza · MPU6050',style:t.textTheme.titleLarge),
      Wrap(spacing:12,runSpacing:12,children:[angle('Roll','roll','− derecha / + izquierda'),angle('Pitch','pitch','− abajo / + arriba'),tile('Muestreo interno',metric('hz','Hz',1),Icons.speed),tile('Errores MPU',metric('errores',''),Icons.info_outline)]),
      const SizedBox(height:20),Text('Movimiento angular · últimos 60 segundos',style:t.textTheme.titleLarge),
      Text('Roll (${rollColor==pitchColor?'línea 1':'línea continua'}) · Pitch (línea discontinua). Umbrales experimentales: Pitch ±15°, Roll ±25°. Muestras web, no los 50 Hz internos.'),
      Card(child:Padding(padding:const EdgeInsets.all(16),child:SizedBox(height:300,child:samples.length<2?const Center(child:Text('Esperando muestras reales')):LineChart(LineChartData(minX:now-60,maxX:now,minY:-range,maxY:range,titlesData:const FlTitlesData(topTitles:AxisTitles(sideTitles:SideTitles(showTitles:false)),rightTitles:AxisTitles(sideTitles:SideTitles(showTitles:false)),bottomTitles:AxisTitles(sideTitles:SideTitles(showTitles:false))),extraLinesData:ExtraLinesData(horizontalLines:[for(final y in [-25.0,-15.0,15.0,25.0]) HorizontalLine(y:y,color:Colors.orange.withValues(alpha:0.65),strokeWidth:1,dashArray:[5,5])]),lineBarsData:[LineChartBarData(spots:[for(final p in samples) FlSpot(p.$1,p.$2)],color:rollColor,dotData:const FlDotData(show:false)),LineChartBarData(spots:[for(final p in samples) FlSpot(p.$1,p.$3)],color:pitchColor,dashArray:[5,4],dotData:const FlDotData(show:false))]))))),
      const SizedBox(height:20),Text('Contadores del firmware',style:t.textTheme.titleLarge),Wrap(spacing:12,runSpacing:12,children:[tile('Abajo',metric('abajo',''),Icons.arrow_downward),tile('Arriba',metric('arriba',''),Icons.arrow_upward),tile('Izquierda',metric('izq',''),Icons.arrow_back),tile('Derecha',metric('der',''),Icons.arrow_forward)]),
      const SizedBox(height:20),Text('Eventos del firmware · últimos 20',style:t.textTheme.titleLarge),if(history.isEmpty)const Text('Sin eventos detallados recibidos.'),for(final e in history.reversed) Card(child:ListTile(title:Text('${e['direccion']} · ${((e['duracion_ms'] as num)/1000).toStringAsFixed(2)} s'),subtitle:Text('Pico ${e['pico']}° · Velocidad ${e['velocidad']} °/s · ${e['estado']}'),trailing:Text('${e['clase'] ?? '—'}'))),
      const SizedBox(height:20),const Text('Prototipo experimental. No constituye diagnóstico ni confirma somnolencia. Los datos no se almacenan en esta pantalla.')]);
    });
  }
}
class _AnglePainter extends CustomPainter {
  _AnglePainter(this.angle,this.color,this.track);
  final double? angle; final Color color,track;
  @override void paint(Canvas canvas,Size size) {
    final center=Offset(size.width/2,size.height*.85); final r=math.min(size.width*.43,size.height*.72);
    canvas.drawArc(Rect.fromCircle(center:center,radius:r),math.pi,math.pi,false,Paint()..color=track..style=PaintingStyle.stroke..strokeWidth=6..strokeCap=StrokeCap.round);
    if(angle!=null){final a=angle!.clamp(-90,90)*math.pi/180;canvas.drawLine(center,center+Offset(math.sin(a)*r,-math.cos(a)*r),Paint()..color=color..strokeWidth=4..strokeCap=StrokeCap.round);canvas.drawCircle(center,5,Paint()..color=color);}
  }
  @override bool shouldRepaint(covariant _AnglePainter oldDelegate)=>angle!=oldDelegate.angle||color!=oldDelegate.color||track!=oldDelegate.track;
}


class IotBetaLabel extends StatelessWidget {
  const IotBetaLabel({super.key});
  @override Widget build(BuildContext context) => Container(
    padding: const EdgeInsets.symmetric(horizontal:6,vertical:3),
    decoration: BoxDecoration(color:const Color(0xFFFFE4A3),borderRadius:BorderRadius.circular(5)),
    child: const Text('BETA',style:TextStyle(color:Color(0xFF704500),fontSize:10,fontWeight:FontWeight.w800,letterSpacing:0.5)),
  );
}

import 'dart:async';
import 'dart:convert';
import 'package:http/http.dart' as http;
import '../../services/auth_service.dart';
import 'package:flutter/material.dart';
import '../../widgets/iot_panel.dart';
import '../../widgets/physical_iot_panel.dart';
import '../home/home_screen.dart';
import '../sensors/sensors_screen.dart';
import '../alerts/alerts_screen.dart';
import '../settings/settings_screen.dart';
import '../admin/users_screen.dart';
import '../history/history_screen.dart';
import '../statistics/statistics_screen.dart';

class DashboardScreen extends StatefulWidget {
  const DashboardScreen({
    super.key,
    required this.user,
    required this.token,
    required this.onLogout,
    required this.onRefresh,
    required this.busy,
  });
  final Map<String, dynamic> user;
  final String token;
  final VoidCallback onLogout;
  final Future<void> Function() onRefresh;
  final bool busy;
  @override
  State<DashboardScreen> createState() => _DashboardScreenState();
}

class _DashboardScreenState extends State<DashboardScreen> {
  String page = 'Inicio';
  final liveClient=http.Client();
  Timer? poll, expiry;
  bool polling=false;
  Map<String,dynamic>? live;
  String liveStatus='Estado no verificado';
  @override void initState(){super.initState();fetchLive();poll=Timer.periodic(const Duration(seconds:1),(_)=>fetchLive());}
  @override void dispose(){poll?.cancel();expiry?.cancel();liveClient.close();super.dispose();}
  @override void didUpdateWidget(covariant DashboardScreen oldWidget){super.didUpdateWidget(oldWidget);if(oldWidget.token!=widget.token){live=null;expiry?.cancel();liveStatus='Estado no verificado';}}
  Future<void> fetchLive() async {
    if(polling||!mounted)return;
    polling=true; final token=widget.token; final watch=Stopwatch()..start();
    try {
      final req=http.Request('GET',Uri.parse('${AuthService.base}/api/monitoreo/vivo'))..followRedirects=false;
      req.headers['Authorization']='Bearer $token';
      final response=await liveClient.send(req).then(http.Response.fromStream).timeout(const Duration(seconds:3));
      if(!mounted||token!=widget.token)return;
      if(response.statusCode==401){expiry?.cancel();poll?.cancel();setState((){live=null;liveStatus='Sesion no autorizada';});widget.onLogout();return;}
      if(response.statusCode!=200)throw Exception('Consulta fallida');
      final value=jsonDecode(response.body) as Map<String,dynamic>;
      expiry?.cancel();
      final remaining=5000-((value['edad_ms'] as num?)?.toInt()??5000)-watch.elapsedMilliseconds;
      setState((){live=value['estado']=='ACTIVO'&&remaining>0?value:null;liveStatus=value['estado']=='MULTIPLES_CAPTURAS'?'Varias capturas activas':'Estado no verificado';});
      if(live!=null)expiry=Timer(Duration(milliseconds:remaining),(){if(mounted)setState((){live=null;liveStatus='Estado no verificado';});});
    }catch(_){if(mounted&&token==widget.token){expiry?.cancel();setState((){live=null;liveStatus='Comunicación no confirmada';});}}
    finally{polling=false;}
  }

  @override
  Widget build(BuildContext context) {
    final admin = widget.user['rol'] == 'ADMIN';
    final pages = [
      'Inicio',
      'Historial de eventos',
      'Sensores',
      'Alertas',
      'Configuración',
      'Sensores IoT',
    ];
    final selected = pages.contains(page) || page == 'Estadísticas' || page == 'Episodios' || (admin && page == 'Gestión de usuarios') ? page : 'Inicio';
    final navIndex = (selected == 'Estadísticas' || selected == 'Episodios') ? 1 : selected == 'Gestión de usuarios' ? 4 : pages.indexOf(selected);
    IconData iconFor(String item) => switch (item) {
      'Inicio' => Icons.home_outlined,
      'Sensores IoT' => Icons.sensors,
      'Sensores' => Icons.visibility_outlined,
      'Alertas' => Icons.notifications_outlined,
      'Configuración' => Icons.person_outline,
      'Gestión de usuarios' => Icons.manage_accounts_outlined,
      'Estadísticas' => Icons.bar_chart,
      _ => Icons.bar_chart_outlined,
    };
    Widget content;
    if (selected == 'Gestión de usuarios' && admin) {
      content = UsersScreen(
        token: widget.token,
        onUnauthorized: widget.onLogout,
      );
    } else if (selected == 'Historial de eventos') {
      content = HistoryScreen(
        token: widget.token,
        onUnauthorized: widget.onLogout,
      );
    } else if (selected == 'Episodios') {
      content = ListView(padding: const EdgeInsets.all(16), children: [Text('Episodios registrados', style: Theme.of(context).textTheme.headlineMedium), const SizedBox(height: 8), const Text('Consulta de episodios almacenados en el servidor. Los eventos oculares no equivalen a episodios clínicos.'), const SizedBox(height: 20), IotPanel(key:ValueKey(widget.token),kind:'episodios',token:widget.token,onUnauthorized:widget.onLogout)]);
    } else if (selected == 'Estadísticas') {
      content = StatisticsScreen(
        key: ValueKey(widget.token),
        token: widget.token,
        onUnauthorized: widget.onLogout,
      );
    } else if (selected == 'Inicio') {
      content = HomeScreen(key: ValueKey(widget.token), user: widget.user, token: widget.token, onUnauthorized: widget.onLogout, live: live, liveStatus: liveStatus, onNavigate: (i) => setState(() => page = i == 1 ? 'Estadísticas' : pages[i]));
    } else if (selected == 'Sensores IoT') {
      content = ListView(padding: const EdgeInsets.all(20), children: [PhysicalIotPanel(key: ValueKey(widget.token), token: widget.token, onUnauthorized: widget.onLogout)]);
    } else if (selected == 'Sensores') {
      content = SensorsScreen(key:ValueKey(widget.token),live:live,liveStatus:liveStatus,token:widget.token,onUnauthorized:widget.onLogout);
    } else if (selected == 'Alertas') {
      content = AlertsScreen(key:ValueKey(widget.token),live:live,liveStatus:liveStatus,token:widget.token,onUnauthorized:widget.onLogout);
    } else {
      content = SettingsScreen(token:widget.token,user: widget.user, busy: widget.busy, onRefresh: widget.onRefresh, onLogout: widget.onLogout, onAdmin: () { if (admin) setState(() => page = 'Gestión de usuarios'); });
    }
    return LayoutBuilder(builder: (context, constraints) {
      final wide = constraints.maxWidth >= 600;
      final extended = constraints.maxWidth >= 1024;
      final labels = ['Inicio', 'Actividad', 'Monitoreo', 'Alertas', 'Perfil', 'Sensores IoT'];
      void navigate(int i) => setState(() => page = i == 1 ? 'Estadísticas' : pages[i]);
      final header = AppBar(
          toolbarHeight: 76,
          title: Row(mainAxisSize:MainAxisSize.min,children:[Flexible(child:Text(wide ? labels[navIndex] : 'NarcoAlert',maxLines:1,overflow:TextOverflow.ellipsis)),if(labels[navIndex]=='Sensores IoT') ...[const SizedBox(width:8),const IotBetaLabel()]]),
          actions: [
            if (extended) Padding(padding: const EdgeInsets.symmetric(horizontal: 12), child: Row(children: [Icon(live?['alarma']==true?Icons.warning_amber_rounded:live?['captura']==true?Icons.visibility_outlined:Icons.cloud_off_outlined, size: 20, color: live?['alarma']==true?Theme.of(context).colorScheme.error:Theme.of(context).colorScheme.primary), const SizedBox(width: 8), Text(live==null?liveStatus:live?['alarma']==true?'Alarma local activa':live?['captura']==true?'Captura Android reportada':'Captura no confirmada')])),
            IconButton(tooltip: 'Alertas', onPressed: () => navigate(3), icon: const Icon(Icons.notifications_outlined)),
            if (extended) Padding(padding: const EdgeInsets.symmetric(horizontal: 8), child: Text('${widget.user['nombre']}', overflow: TextOverflow.ellipsis)),
            IconButton(tooltip: 'Perfil', onPressed: () => navigate(4), icon: const Icon(Icons.account_circle_outlined)),
            IconButton(tooltip: 'Cerrar sesión', onPressed: widget.onLogout, icon: const Icon(Icons.logout)),
          ],
        );
      return Scaffold(
        appBar: wide ? null : header,
        bottomNavigationBar: wide ? null : NavigationBar(
          selectedIndex: navIndex, onDestinationSelected: navigate,
          destinations: [for (var i = 0; i < pages.length; i++) NavigationDestination(icon: Icon(iconFor(pages[i])), label: labels[i] == 'Sensores IoT' ? 'IoT BETA' : labels[i])],
        ),
        body: Row(children: [
          if (wide) SizedBox(width: extended ? 276 : 88, child: Material(
            color: const Color(0xFF081C29),
            child: Stack(children: [if (extended) Positioned(left: 0, right: 0, bottom: 0, height: 180, child: IgnorePointer(child: CustomPaint(painter: _SidebarWaves()))), ListView(padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 28), children: [
              Center(child: SizedBox(width: extended ? 140 : 48, height: extended ? 140 : 48, child: CustomPaint(painter: _BrandMark()))),
              if (extended) ...[
                const SizedBox(height: 8),
                const Text.rich(TextSpan(text: 'Narco', children: [TextSpan(text: 'Alert', style: TextStyle(color: Color(0xFF5EEAD4)))]), textAlign: TextAlign.center, style: TextStyle(color: Colors.white, fontFamily: 'Montserrat', fontSize: 30, fontWeight: FontWeight.w700)),
                const Text('MONITOREO INTELIGENTE', textAlign: TextAlign.center, style: TextStyle(color: Color(0xFFB4C8D7), fontSize: 10, letterSpacing: 1)),
              ],
              const SizedBox(height: 28),
              for (var i = 0; i < pages.length; i++) Padding(
                padding: const EdgeInsets.only(bottom: 8),
                child: Semantics(label: extended ? null : labels[i], selected: navIndex == i, button: true, child: Tooltip(message: labels[i], child: Material(
                  color: navIndex == i ? const Color(0xFF164B50) : Colors.transparent,
                  borderRadius: BorderRadius.circular(14),
                  child: InkWell(hoverColor: Colors.transparent, borderRadius: BorderRadius.circular(14), onTap: () => navigate(i), child: Padding(
                    padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 19),
                    child: Row(mainAxisAlignment: extended ? MainAxisAlignment.start : MainAxisAlignment.center, children: [
                      Icon(iconFor(pages[i]), size: 26, color: navIndex == i ? const Color(0xFF5EEAD4) : Colors.white),
                      if (extended) ...[const SizedBox(width: 12), Expanded(child: Text(labels[i], style: TextStyle(color: navIndex == i ? const Color(0xFF5EEAD4) : Colors.white, fontSize: 17, fontWeight: FontWeight.w700))),if(labels[i]=='Sensores IoT') ...[const SizedBox(width:4),const IotBetaLabel()]],
                    ]),
                  )),
                ))),
              ),
            ]),]),
          )),
          Expanded(child: Column(children: [
            if (wide) SizedBox(height: 76, child: header),
            if (navIndex == 1) Padding(padding: const EdgeInsets.fromLTRB(24, 20, 24, 4), child: Card(child: Padding(padding: const EdgeInsets.all(12), child: Wrap(spacing: 12, runSpacing: 8, children: [
              for (final entry in const {'Estadísticas':'Resumen y estadísticas', 'Historial de eventos':'Historial', 'Episodios':'Episodios'}.entries)
                ChoiceChip(avatar: Icon(entry.key == 'Estadísticas' ? Icons.bar_chart : entry.key == 'Episodios' ? Icons.assignment_outlined : Icons.history), label: Text(entry.value, style: const TextStyle(fontSize: 16, fontWeight: FontWeight.w700)), padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 8), selected: selected == entry.key, onSelected: (_) => setState(() => page = entry.key)),
            ])))),
            Expanded(child: TweenAnimationBuilder<double>(
              key: ValueKey(selected),
              tween: Tween<double>(begin: 0.94, end: 1),
              duration: MediaQuery.of(context).disableAnimations || live != null || liveStatus == 'Varias capturas activas' || selected == 'Alertas' || navIndex == 2 ? Duration.zero : const Duration(milliseconds: 160),
              builder: (context, opacity, child) => Opacity(opacity: live != null || liveStatus == 'Varias capturas activas' || selected == 'Alertas' || navIndex == 2 || MediaQuery.of(context).disableAnimations ? 1 : opacity, child: child),
              child: content,
            )),
          ])),
        ]),
      );
    });
  }
}

class _BrandMark extends CustomPainter {
 @override void paint(Canvas canvas, Size size) {
  canvas.save(); canvas.scale(size.width/108, size.height/108);
  final p=Paint()..color=const Color(0xFF18E3D7)..style=PaintingStyle.stroke..strokeWidth=2.8..strokeCap=StrokeCap.round..strokeJoin=StrokeJoin.round;
  canvas.drawPath(Path()..moveTo(29,54)..quadraticBezierTo(54,27,79,54)..quadraticBezierTo(54,81,29,54)..close(),p);
  canvas.drawPath(Path()..moveTo(37,54)..lineTo(45,54)..lineTo(49,48)..lineTo(53,62)..lineTo(57,41)..lineTo(62,64)..lineTo(66,51)..lineTo(69,54)..lineTo(72,54),p);
  canvas.drawPath(Path()..moveTo(28,39)..lineTo(28,30)..lineTo(37,30)..moveTo(71,30)..lineTo(80,30)..lineTo(80,39)..moveTo(28,69)..lineTo(28,78)..lineTo(37,78)..moveTo(71,78)..lineTo(80,78)..lineTo(80,69),p);
  canvas.restore();
 }
 @override bool shouldRepaint(covariant _BrandMark oldDelegate)=>false;
}

class _SidebarWaves extends CustomPainter {
 @override void paint(Canvas canvas, Size size) {
  final w=size.width,h=size.height;
  canvas.drawPath(Path()..moveTo(0,h*.35)..cubicTo(w*.4,0,w*.65,h*.8,w,h*.25)..lineTo(w,h)..lineTo(0,h)..close(),Paint()..color=const Color(0xFF103D49));
  canvas.drawPath(Path()..moveTo(0,h*.65)..cubicTo(w*.45,h*.15,w*.7,h,w,h*.52)..lineTo(w,h)..lineTo(0,h)..close(),Paint()..color=const Color(0xFF12666A));
 }
 @override bool shouldRepaint(covariant _SidebarWaves oldDelegate)=>false;
}

import time, getpass, threading, math
from urllib.parse import urlsplit
import requests, serial

def main():
    base=input('URL web [http://localhost:8080]: ').strip().rstrip('/') or 'http://localhost:8080'
    u=urlsplit(base)
    if u.scheme!='https' and not (u.scheme=='http' and u.hostname in ('localhost','127.0.0.1')): raise SystemExit('HTTPS requerido fuera de localhost')
    if u.username or u.password or u.path or u.query or u.fragment: raise SystemExit('Introduce solo el origen web')
    port=input('Puerto [COM5]: ').strip() or 'COM5'
    correo=input('Correo: '); password=getpass.getpass('Password: ')
    s=requests.Session()
    def login():
        r=s.post(base+'/api/auth/login',json={'correo':correo,'password':password},timeout=10,allow_redirects=False);r.raise_for_status();s.headers['Authorization']='Bearer '+r.json()['token']
    login()
    r=s.get(base+'/api/dispositivos',params={'limite':100},timeout=10,allow_redirects=False);r.raise_for_status()
    devices=[d for d in r.json()['dispositivos'] if d['fecha_desvinculacion'] is None and d['tipo']=='ESP32']
    if devices:
        for i,d in enumerate(devices): print(i,d['nombre'])
        device=devices[int(input('Numero de dispositivo: '))]['id']
    else:
        r=s.post(base+'/api/dispositivos/vincular',json={'nombre':'NARCOALERT IoT','tipo':'ESP32'},timeout=10,allow_redirects=False);r.raise_for_status();device=r.json()['dispositivo']['id']
    lock=threading.Lock(); state={}; events=[]; stop=threading.Event()
    with serial.Serial(port,115200,timeout=.2) as ser:
        def reader():
            buf=b''
            while not stop.is_set():
                buf+=ser.read(ser.in_waiting or 1)
                while b'\n' in buf:
                    raw,buf=buf.split(b'\n',1); p=raw.decode('ascii','replace').strip().split(','); now=time.monotonic()
                    try:
                        with lock:
                            if p[0].startswith('NARCOALERT V'):
                                state.clear(); events.clear()
                            elif p[0]=='MPU' and len(p)==11:
                                values=list(map(float,p[2:6])); counts=list(map(int,p[6:11]));
                                if not all(map(math.isfinite,values)): continue
                                state['mpu']=(now,dict(zip(('roll','pitch','abajo','arriba','izq','der','errores'),values[:2]+counts)))
                            elif p[0]=='ALERTA' and len(p)==5:
                                level,duration,valid=map(int,p[2:5])
                                if level in (0,1,2) and 0<=duration<=4294967295 and valid in (0,1):
                                    state['alert']=(now,level,duration,valid)
                                    if not valid: state.pop('mpu',None)
                            elif p[0]=='HZ_MPU' and len(p)==2: state['hz']=(now,float(p[1]))
                            elif p[0]=='BPM' and len(p)==6: state['cardio']=(now,int(p[2]),int(p[3]))
                            elif p[0]=='EVENTO' and len(p)==7:
                                events.append(dict(direccion=p[1],inicio_ms=int(p[2]),duracion_ms=int(p[3]),pico=float(p[4]),velocidad=float(p[5]),estado=p[6],clase=None))
                                del events[:-20]
                            elif p[0]=='CLASE' and len(p)==3:
                                for event in reversed(events):
                                    if event['inicio_ms']==int(p[1]) and event['direccion']=='ABAJO':
                                        event['clase']=p[2]; break
                            elif 'SIN DATO VALIDO' in p[0]: state.pop('mpu',None)
                    except ValueError: pass
                    if p[0] not in ('MPU','HZ_MPU','ALERTA'): print('[ESP32]',raw.decode('ascii','replace').strip(),flush=True)
                if len(buf)>8192: buf=b''
        t=threading.Thread(target=reader,daemon=True);t.start()
        def commands():
            while not stop.is_set():
                try: cmd=input().strip().upper()
                except EOFError: return
                if cmd in ('C','M','A','R','B'): ser.write((cmd+'\n').encode('ascii'))
        threading.Thread(target=commands,daemon=True).start()
        print('Capturando. Escribe C/M/A/R/B y Enter. Ctrl+C para terminar.')
        try:
            while t.is_alive():
                now=time.monotonic()
                with lock: snap=state.copy(); history=[e.copy() for e in events]
                m=snap.get('mpu'); h=snap.get('hz'); c=snap.get('cardio')
                a=snap.get('alert')
                valid=bool(m and now-m[0]<1 and a and now-a[0]<1 and a[3])
                if valid or (a and now-a[0]<1):
                    fields=m[1] if valid else dict.fromkeys(('roll','pitch','abajo','arriba','izq','der','errores'))
                    b={'dispositivo_id':device,**fields,'hz':h[1] if valid and h and now-h[0]<10 else None,'bpm':None,'spo2':None,'cardio_edad_ms':None,'eventos':history}
                    b.update(alerta_nivel=a[1] if valid else 0, alerta_duracion_ms=a[2] if valid else 0, mpu_valido=valid)
                    if c and now-c[0]<360: b.update(bpm=c[1],spo2=c[2],cardio_edad_ms=int((now-c[0])*1000))
                    try:
                        r=s.post(base+'/api/iot/vivo',json=b,timeout=5,allow_redirects=False)
                        if r.status_code==401: login()
                        else: print('HTTP',r.status_code,'Roll',b['roll'],'Pitch',b['pitch'],'BPM',b['bpm'])
                    except requests.RequestException as e: print('Error de red:',type(e).__name__)
                time.sleep(.5)
        except KeyboardInterrupt: pass
        finally: stop.set();t.join(1)
    try: s.post(base+'/api/auth/logout',timeout=5,allow_redirects=False)
    except requests.RequestException: pass
if __name__=='__main__': main()


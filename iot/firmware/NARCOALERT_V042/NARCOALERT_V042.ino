#include <BLEDevice.h>
#include <BLEUtils.h>
#include <BLEScan.h>
#include <BLEClient.h>
#include <atomic>


#include <Wire.h>
#include <math.h>
static portMUX_TYPE imuMux=portMUX_INITIALIZER_UNLOCKED;
struct ImuState { float roll,pitch,gx,gy; unsigned errors; bool valid; unsigned long stamp; unsigned counts[4]; unsigned long downMs; bool downActive; };
struct Motion { unsigned long start=0; float peak=0, speed=0; bool active=false, counted=false; };
struct MotionEvent { unsigned direction; unsigned long start,duration; float peak,speed; bool interrupted; };
static QueueHandle_t motionQueue;
static std::atomic<unsigned> motionDropped(0);
static const char* directions[]={"ABAJO","ARRIBA","IZQUIERDA","DERECHA"};
static ImuState imu{};
static std::atomic<bool> recalibrate(false);
static std::atomic<unsigned> validSamples(0);
static bool imuWrite(uint8_t r,uint8_t v) {
  Wire.beginTransmission(0x68); Wire.write(r); Wire.write(v); return Wire.endTransmission()==0;
}
static bool imuRead(uint8_t r,uint8_t* b,size_t n) {
  Wire.beginTransmission(0x68); Wire.write(r);
  if(Wire.endTransmission(false)!=0) return false;
  if(Wire.requestFrom((uint8_t)0x68,n)!=n) return false;
  for(size_t i=0;i<n;i++) b[i]=Wire.read(); return true;
}
static float wrapAngle(float x) { while(x>180)x-=360; while(x< -180)x+=360; return x; }
static int16_t wordAt(uint8_t* b,int i) {return (int16_t)(((uint16_t)b[i]<<8)|b[i+1]);}
static void imuTask(void*) {
  Wire.begin(21,22,100000); Wire.setTimeOut(20);
  bool ok=false; unsigned failures=0; unsigned long retryAt=0;
  float sr=0,cr=0,sp=0,bx=0,by=0,baseR=0,baseP=0,r=0,p=0;
  unsigned long stableAt=0, lastCalReport=0; unsigned n=0,errors=0,counts[4]={}; bool wasValid=false; unsigned long last=0; Motion motions[4]; float vx=0,vy=0;
  auto finish=[&](unsigned i,unsigned long end,bool interrupted){ auto &m=motions[i]; if(m.active && m.counted){  MotionEvent e{i,m.start,end-m.start,m.peak,m.speed,interrupted}; if(xQueueSend(motionQueue,&e,0)!=pdTRUE) motionDropped++; } m=Motion{}; };
  TickType_t tick=xTaskGetTickCount();
  for(;;) {
    uint8_t b[14]; unsigned long now=millis();
    if(recalibrate.exchange(false)){for(unsigned i=0;i<4;i++)finish(i,last,true); n=0;stableAt=0;sr=cr=sp=bx=by=0;wasValid=false;}
    if(!ok && (retryAt==0 || now-retryAt>=2000)) {
  uint8_t id=0;
  ok=imuRead(0x75,&id,1)&&id==0x68;
  if(ok) {ok=imuWrite(0x6B,0x80); vTaskDelay(pdMS_TO_TICKS(200));}
  if(ok) {ok=imuWrite(0x6B,1); vTaskDelay(pdMS_TO_TICKS(100));}
  if(ok) ok=imuWrite(0x1A,3)&&imuWrite(0x19,19)&&imuWrite(0x1B,0)&&imuWrite(0x1C,0);
      retryAt=millis(); failures=0; tick=xTaskGetTickCount(); now=millis();
      Serial.println(ok?"MPU_INIT_OK":"MPU_INIT_FALLO");
    }
    bool good=ok&&imuRead(0x3B,b,14);
    if(good) {
      failures=0;
      float ax=wordAt(b,0)/16384.f,ay=wordAt(b,2)/16384.f,az=wordAt(b,4)/16384.f;
      float gx=wordAt(b,8)/131.f,gy=wordAt(b,10)/131.f;
      float ar=atan2f(ay,az)*180/PI,ap=atan2f(-ax,sqrtf(ay*ay+az*az))*180/PI;
      if(n<250) {
        float norm=sqrtf(ax*ax+ay*ay+az*az);
        if(norm<0.85f||norm>1.15f||fabsf(gx)>5||fabsf(gy)>5) {n=0;stableAt=0;sr=cr=sp=bx=by=0;}
        else {if(n==0)stableAt=now;sr+=sinf(ar*PI/180);cr+=cosf(ar*PI/180);sp+=ap;bx+=gx;by+=gy;n++;
          if(n>=100 && now-stableAt>=2000){baseR=atan2f(sr,cr)*180/PI;baseP=sp/n;bx/=n;by/=n;r=baseR;p=baseP;n=250;Serial.println("MPU_CALIBRADO");} else if(n>=249){n=0;stableAt=0;sr=cr=sp=bx=by=0;}}
      } else {
        float dt=(now-last)/1000.f;
        if(!wasValid||dt>0.1f){r=ar;p=ap;for(unsigned i=0;i<4;i++)finish(i,last,true);}
        else {r=wrapAngle(r+(gx-bx)*dt);r=wrapAngle(r+0.04f*wrapAngle(ar-r));p=0.96f*(p+(gy-by)*dt)+0.04f*ap;}
        vx=gx-bx; vy=gy-by;
        float rel=wrapAngle(r-baseR), rp=p-baseP;
        float values[]={-rp,rp,rel,-rel};
        float speeds[]={fabsf(vy),fabsf(vy),fabsf(vx),fabsf(vx)};
        for(unsigned i=0;i<4;i++){
          auto &m=motions[i]; float on=i<2?15:25, off=i<2?8:10;
          if(!m.active && values[i]>=on){m.active=true;m.start=now;m.peak=values[i];m.speed=speeds[i];}
          if(m.active){m.peak=fmaxf(m.peak,values[i]);m.speed=fmaxf(m.speed,speeds[i]);if(!m.counted && now-m.start>=300 && values[i]>off){m.counted=true;counts[i]++;} if(values[i]<=off)finish(i,now,false);}
        }
      }
    } else {errors++; if(++failures>=10){ok=false; n=0; sr=cr=sp=bx=by=0;} for(unsigned i=0;i<4;i++)finish(i,last,true);if(n<250){n=0;sr=cr=sp=bx=by=0;}}
    if(n<250 && now-lastCalReport>=1000){lastCalReport=now;Serial.printf("MPU_CALIBRANDO,%u\n",n);}
    last=now;wasValid=good&&n==250; if(wasValid) validSamples++;
    portENTER_CRITICAL(&imuMux);imu={wrapAngle(r-baseR),p-baseP,vx,vy,errors,wasValid,now,{counts[0],counts[1],counts[2],counts[3]},motions[0].active?now-motions[0].start:0,motions[0].active};portEXIT_CRITICAL(&imuMux);
    vTaskDelayUntil(&tick,pdMS_TO_TICKS(20));
  }
}
static void reportImu(){
  MotionEvent e;
  while(xQueueReceive(motionQueue,&e,0)==pdTRUE) { Serial.printf("EVENTO,%s,%lu,%lu,%.1f,%.1f,%s\n",directions[e.direction],e.start,e.duration,e.peak,e.speed,e.interrupted?"INTERRUMPIDO":"COMPLETO"); if(!e.interrupted && e.direction==0) Serial.printf("CLASE,%lu,%s\n",e.start,e.duration<1000?"BREVE":e.duration<3000?"PROLONGADO":"SOSTENIDO"); }
  static unsigned long rateAt=millis(); unsigned long elapsed=millis()-rateAt; if(elapsed>=5000){unsigned samples=validSamples.exchange(0); Serial.printf("HZ_MPU,%.2f\n",1000.0*samples/elapsed);rateAt=millis();}
  unsigned lost=motionDropped.exchange(0); if(lost)Serial.printf("EVENTOS_PERDIDOS,%u\n",lost);
  static unsigned long lastReport=0,lastInvalid=0; unsigned long delta=millis()-lastReport; if(delta<50)return; if(lastReport && delta>=100) Serial.printf("REGISTROS_OMITIDOS_EST,%lu\n",delta/50-1); lastReport=millis();
  ImuState v;portENTER_CRITICAL(&imuMux);v=imu;portEXIT_CRITICAL(&imuMux);
  bool fresh=v.valid&&millis()-v.stamp<100;
  unsigned level=!fresh?0:!v.downActive?0:v.downMs>=3000?2:v.downMs>=1000?1:0;
  Serial.printf("ALERTA,%lu,%u,%lu,%u\n",millis(),level,fresh?v.downMs:0,fresh?1:0);
  if(fresh) Serial.printf("MPU,%lu,%.2f,%.2f,%.2f,%.2f,%u,%u,%u,%u,%u\n",v.stamp,v.roll,v.pitch,v.gx,v.gy,v.counts[0],v.counts[1],v.counts[2],v.counts[3],v.errors);
  else if(millis()-lastInvalid>=1000){lastInvalid=millis();Serial.printf("MPU SIN DATO VALIDO | Err: %u\n",v.errors);}
}

static BLEUUID serviceID("6E400001-B5A3-F393-E0A9-E50E24DCCA9D");
static BLEUUID txID("6E400002-B5A3-F393-E0A9-E50E24DCCA9D");
static BLEUUID rxID("6E400003-B5A3-F393-E0A9-E50E24DCCA9D");
BLEClient* client = nullptr;
BLERemoteCharacteristic* tx = nullptr;
std::atomic<bool> waiting(false);
unsigned long sentAt = 0;

static unsigned pendingAck=0;
static bool narcoReady=false, autoMode=true;
static std::atomic<bool> bleEnabled(true), requestConnect(true), requestMeasure(false), toggleAuto(false);
static unsigned long lastStart=0, lastRetry=0;
static uint8_t history[10];
static unsigned count=0, pos=0;
static BLERemoteCharacteristic* primaryRx=nullptr;
struct Packet { unsigned channel; size_t len; uint8_t data[64]; };
static QueueHandle_t packets;
static std::atomic<unsigned> dropped(0);
void notify(BLERemoteCharacteristic* source, uint8_t* data, size_t len, bool) {
  Packet p{};
  p.len=len; p.channel=source==primaryRx?0:1;
  if(len>sizeof(p.data)) { dropped++; return; }
  memcpy(p.data,data,len);
  if(xQueueSend(packets,&p,0)!=pdTRUE) dropped++;
}
struct Assembly { uint8_t bytes[128]; size_t used=0, expected=0; unsigned long stamp=0; };
static Assembly assembly[2];

static unsigned ackLength=0;
static void frame(const uint8_t* d,size_t n){
  if(n<8 || d[0]!=0xCD || d[3]!=0x15 || d[4]!=1)return;
  if(d[5]==0x0C){ackLength=n;return;}
  if(d[5]!=0x0E || d[6]!=0 || n<12)return;
  unsigned records=d[11];
  if(!records || n!=12+8*records || d[7]!=4+8*records){Serial.println("BLE_FORMATO_DESCONOCIDO");return;}
  ackLength=n;
  for(unsigned i=0;i<records;i++){
    const uint8_t* r=d+12+8*i;
    Serial.printf("BLE_REGISTRO_CANDIDATO,%u,%u,%u,%u,%u\n",i+1,r[7],r[4],r[6],r[5]);
  }
  // Multi-record frames may be stored history; do not treat them as fresh measurements.
  if(records!=1){Serial.println("BLE_HISTORICO_NO_CONFIRMADO");return;}
  if(!waiting)return;
  unsigned bpm=d[19]; if(bpm<30||bpm>220)return;
  waiting=false;history[pos]=bpm;pos=(pos+1)%10;if(count<10)count++;
  unsigned sum=0,lo=255,hi=0;for(unsigned i=0;i<count;i++){unsigned v=history[i];sum+=v;if(v<lo)lo=v;if(v>hi)hi=v;}
  Serial.printf("BPM,%lu,%u,%u,%u,%u\n",millis(),bpm,d[16],d[18],d[17]);
  Serial.printf("Historial N:%u | Prom:%.1f | Min:%u | Max:%u | Duracion:%lu ms\n",count,(double)sum/count,lo,hi,millis()-sentAt);
}
void processPackets(){
  Packet p;
  while(xQueueReceive(packets,&p,0)==pdTRUE){
    char line[200]; size_t k=snprintf(line,sizeof(line),"RX: "); for(size_t i=0;i<p.len;i++) k+=snprintf(line+k,sizeof(line)-k,"%02X ",p.data[i]); Serial.println(line);
    Assembly &a=assembly[p.channel];
    if(a.used && millis()-a.stamp>2000){a=Assembly{};Serial.println("BLE_FRAGMENTO_VENCIDO");}
    if(p.len>=3 && p.data[0]==0xCD && p.data[1]==0){a=Assembly{};a.expected=3+p.data[2];if(a.expected<8||a.expected>sizeof(a.bytes)){a=Assembly{};continue;}}
    else if(!a.used || (p.len>=2 && p.data[0]==0xDC && p.data[1]==0))continue;
    if(a.used+p.len>a.expected){a=Assembly{};Serial.println("BLE_LONGITUD_INVALIDA");continue;}
    memcpy(a.bytes+a.used,p.data,p.len);a.used+=p.len;a.stamp=millis();
    if(a.used==a.expected){frame(a.bytes,a.used);a=Assembly{};}
  }
  unsigned n=dropped.exchange(0);if(n){assembly[0]=Assembly{};assembly[1]=Assembly{};Serial.printf("BLE_COLA_PERDIDOS,%u\n",n);}
}
void sendPacket(uint8_t* p, size_t n) {
  if(!client || !client->isConnected() || !tx) return;
  char line[200]; size_t k=snprintf(line,sizeof(line),"TX: "); for(size_t i=0;i<n && i<64;i++) k+=snprintf(line+k,sizeof(line)-k,"%02X ",p[i]); Serial.println(line);
  tx->writeValue(p,n,false);
}
void serviceAck() {
  processPackets();
  if(ackLength){uint8_t ack[]={0xDC,0,5,0x15,1,0,(uint8_t)ackLength,1};ackLength=0;sendPacket(ack,sizeof(ack));}
}
void waitAndAck(unsigned long ms) {
  unsigned long start=millis();
  while(millis()-start<ms) {serviceAck(); delay(10);}
}
void initWatch() {
  uint8_t a[]={0xCD,0,6,0x15,1,0x0D,0,1,1};
  uint8_t b[]={0xCD,0,6,0x15,1,6,0,1,1};
  sendPacket(a,sizeof(a)); waitAndAck(1500);
  sendPacket(b,sizeof(b)); waitAndAck(1500);
  sendPacket(a,sizeof(a)); waitAndAck(1500);
  narcoReady=client && client->isConnected();
  lastStart=millis()-60000UL;
  Serial.println("Inicializacion enviada. A: automatico ON/OFF, M: medir, C: reconectar.");
}

BLEAdvertisedDevice* found = nullptr;
class ScanCallbacks : public BLEAdvertisedDeviceCallbacks {
  void onResult(BLEAdvertisedDevice device) override {
    if(device.haveName() && device.getName() == "LH719") {
      if(!found) found = new BLEAdvertisedDevice(device);
      BLEDevice::getScan()->stop();
    }
  }
};
ScanCallbacks callbacks;

bool connectWatch() {
  tx = nullptr;
  pendingAck=0; ackLength=0; assembly[0]=Assembly{};assembly[1]=Assembly{}; narcoReady=false; waiting=false;
  if(client && client->isConnected()) client->disconnect();
  xQueueReset(packets);
  delete found; found = nullptr;
  BLEScan* scan = BLEDevice::getScan();
  scan->setActiveScan(true);
  scan->setAdvertisedDeviceCallbacks(&callbacks);
  Serial.println("Buscando LH719 (8 segundos)...");
  scan->start(8, false);
  scan->clearResults();
  if(!found) { Serial.println("LH719 no encontrado. Reintento automatico."); return false; }
  if(!client) client = BLEDevice::createClient();
  if(!client->connect(found)) { Serial.println("Fallo de conexion. Reintento automatico."); return false; }
  auto* svc = client->getService(serviceID);
  if(!svc) { Serial.println("Servicio no encontrado"); client->disconnect(); return false; }
  tx = svc->getCharacteristic(txID);
  auto* rx = svc->getCharacteristic(rxID);
  if(!tx || !rx || !rx->canNotify() || !tx->canWriteNoResponse()) {
    Serial.println("Caracteristicas incompatibles"); tx=nullptr; client->disconnect(); return false;
  }
  primaryRx=rx; rx->registerForNotify(notify);
  auto* svc2=client->getService(BLEUUID("6E40FF01-B5A3-F393-E0A9-E50E24DCCA9E"));
  if(svc2) {
    auto* rx2=svc2->getCharacteristic(BLEUUID("6E40FF03-B5A3-F393-E0A9-E50E24DCCA9E"));
    if(rx2 && rx2->canNotify()) rx2->registerForNotify(notify);
  }
  Serial.println("LH719 conectado.");
  initWatch();
  return narcoReady;
}
static void measure() {
  if(waiting || !narcoReady || !client || !client->isConnected()) return;
  uint8_t cmd[]={0xCD,0,6,0x12,1,0x18,0,1,1};
  sentAt=lastStart=millis(); waiting=true;
  Serial.println("Iniciando medicion"); sendPacket(cmd,sizeof(cmd));
}
static void bleTask(void*) {
  bool initialized=false;
  for(;;){
    if(!bleEnabled){
      if(initialized && client && client->isConnected()) client->disconnect();
      narcoReady=false; waiting=false; autoMode=false;
      requestMeasure=false; toggleAuto=false;
      vTaskDelay(pdMS_TO_TICKS(50)); continue;
    }
    if(!initialized){BLEDevice::init("NARCOALERT_TEST");initialized=true;}
    if(requestConnect.exchange(false) || ((!client || !client->isConnected()) && millis()-lastRetry>=15000UL)){bool connected=connectWatch();lastRetry=millis();if(connected){autoMode=true;measure();}}
    serviceAck();
    if(!client || !client->isConnected()){narcoReady=false;waiting=false;}
    if(toggleAuto.exchange(false)){autoMode=!autoMode;Serial.println(autoMode?"Automatico ON (1 min)":"Automatico OFF");}
    if(requestMeasure.exchange(false)){if(narcoReady&&!waiting)measure();else Serial.println("Medicion no disponible");}
    if(waiting && millis()-sentAt>=90000UL){waiting=false;lastStart=millis();Serial.println("Sin resultado");}
    if(narcoReady && autoMode && !waiting && millis()-lastStart>=60000UL)measure();
    vTaskDelay(pdMS_TO_TICKS(10));
  }
}
void setup(){
  Serial.begin(115200);delay(1000);
  Serial.println("NARCOALERT V0.4.2 | BLE AUTO | C conectar, B apagar BLE, M medir, A automatico, R recalibrar");
  motionQueue=xQueueCreate(32,sizeof(MotionEvent));packets=xQueueCreate(24,sizeof(Packet));
  if(!motionQueue||!packets){Serial.println("Error creando colas");return;}
  if(xTaskCreatePinnedToCore(imuTask,"narcoIMU",4096,nullptr,2,nullptr,1)!=pdPASS)Serial.println("Error tarea MPU");
  if(xTaskCreatePinnedToCore(bleTask,"narcoBLE",8192,nullptr,1,nullptr,0)!=pdPASS)Serial.println("Error tarea BLE");
}
void loop(){
  if(!motionQueue||!packets){delay(1000);return;}
  reportImu();
  while(Serial.available()){
    char c=Serial.read();
    if(c=='R'||c=='r'){recalibrate=true;Serial.println("RECALIBRACION: cabeza neutra e inmovil");}
    if(c=='C'||c=='c'){bleEnabled=true;requestConnect=true;}
    if(c=='B'||c=='b'){bleEnabled=false;requestConnect=false;Serial.println("BLE: desconexion solicitada");}
    if(c=='M'||c=='m'){if(bleEnabled)requestMeasure=true;else Serial.println("Primero C");}
    if(c=='A'||c=='a'){if(bleEnabled)toggleAuto=true;else Serial.println("Primero C");}
  }
  delay(5);
}

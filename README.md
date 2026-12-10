# NarcoMonitor / NarcoAlert IoT

### Sistema inteligente de monitoreo y alerta para personas con narcolepsia

![Kotlin](https://img.shields.io/badge/Kotlin-Android-7F52FF?logo=kotlin&logoColor=white)
![Python](https://img.shields.io/badge/Python-Integration-3776AB?logo=python&logoColor=white)
![Node.js](https://img.shields.io/badge/Node.js-Backend-339933?logo=nodedotjs&logoColor=white)
![Flutter](https://img.shields.io/badge/Flutter-Web-02569B?logo=flutter&logoColor=white)
![ESP32](https://img.shields.io/badge/ESP32-IoT-E7352C?logo=espressif&logoColor=white)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-Database-4169E1?logo=postgresql&logoColor=white)
![Docker](https://img.shields.io/badge/Docker-Containers-2496ED?logo=docker&logoColor=white)
![MediaPipe](https://img.shields.io/badge/MediaPipe-Computer%20Vision-0097A7)
![Status](https://img.shields.io/badge/Estado-Prototipo-orange)

## Descripción

**NarcoMonitor / NarcoAlert IoT** es un proyecto universitario multidisciplinario que integra desarrollo Full Stack, aplicaciones móviles, visión por computadora, sistemas embebidos e Internet de las Cosas (IoT).

Su objetivo es identificar señales asociadas con la somnolencia mediante el análisis de la apertura ocular, los movimientos de la cabeza y variables fisiológicas complementarias. El ecosistema contempla alertas, almacenamiento de eventos y visualización de registros históricos mediante una plataforma web.

> **Aviso:** prototipo académico de apoyo al monitoreo. No es un dispositivo médico validado, no diagnostica narcolepsia ni garantiza la prevención de episodios de sueño o accidentes.

## Contenido

- [Objetivos](#objetivos)
- [Características](#características)
- [Arquitectura](#arquitectura)
- [Módulos del sistema](#módulos-del-sistema)
- [Stack tecnológico](#stack-tecnológico)
- [Instalación y configuración](#instalación-y-configuración)
- [Privacidad y seguridad](#privacidad-y-seguridad)
- [Estado y futuras mejoras](#estado-y-futuras-mejoras)
- [Autoría y licencia](#autoría-y-licencia)

## Objetivos

- Monitorear indicadores oculares y movimientos de la cabeza.
- Generar alertas ante patrones experimentales asociados con la somnolencia.
- Integrar dispositivos electrónicos con aplicaciones y servicios web.
- Centralizar registros de monitoreo para su consulta y análisis.
- Explorar soluciones tecnológicas de apoyo a personas con narcolepsia.

## Características

- Monitoreo ocular en tiempo real mediante la cámara de un dispositivo Android.
- Calibración personalizada del algoritmo Eye Aspect Ratio (EAR).
- Alertas visuales, sonoras y por vibración.
- Procesamiento ocular local sin conexión a Internet.
- Gorra instrumentada con ESP32 y sensor inercial MPU6050.
- Integración de variables fisiológicas mediante smartwatch y BLE.
- Comunicación serial y transferencia de datos mediante Python.
- API REST, persistencia local y centralizada, y dashboard web.

## Arquitectura

Diagrama conceptual del ecosistema, no de su topología de despliegue exacta:

```mermaid
flowchart TD
    U[Usuario] --> A[Aplicación Android]
    U --> I[Gorra IoT: ESP32 + MPU6050]
    U --> W[Smartwatch BLE]
    A --> V[CameraX + MediaPipe + EAR]
    V --> L[Alertas locales]
    A <--> R[(Room / SQLite)]
    I --> P[Python Bridge]
    W -. Integración BLE .-> I
    P -->|HTTPS / JSON| B[API REST: Node.js + Express]
    A <-->|HTTPS / JSON| B
    B <--> D[(PostgreSQL)]
    F[Dashboard: Flutter Web] <--> B
```

La conexión BLE se representa conceptualmente; debe contrastarse con la implementación real.

## Módulos del sistema

### 1. Aplicación móvil Android

Aplicación nativa basada en Kotlin, Jetpack Compose y MVVM. CameraX proporciona imágenes de la cámara y MediaPipe Face Landmarker identifica puntos faciales. El algoritmo EAR analiza la apertura ocular y permite generar alertas ante cierres prolongados según una calibración individual.

El módulo contempla ViewModel, Room/SQLite, SQLCipher, Retrofit, OkHttp y WorkManager para gestión de estado, persistencia, cifrado local y sincronización.

### 2. Visión por computadora e inteligencia artificial

Se utiliza un modelo preentrenado de MediaPipe para obtener puntos de referencia faciales. El algoritmo EAR calcula la relación entre distancias verticales y horizontales del ojo:

$$EAR = \frac{\lVert p_2-p_6\rVert+\lVert p_3-p_5\rVert}{2\lVert p_1-p_4\rVert}$$

Un valor inferior al umbral calibrado durante un intervalo determinado puede activar una alerta. La integración utiliza inferencia de un modelo preentrenado y reglas geométricas; no implica el entrenamiento de un modelo propio ni una clasificación clínica validada.

### 3. Hardware y firmware IoT

| Componente | Función |
|---|---|
| ESP32 | Adquisición y procesamiento de datos |
| MPU6050 | Acelerómetro y giroscopio |
| Smartwatch LH719(G) | Frecuencia cardiaca y SpO₂ estimada |
| Gorra instrumentada | Soporte del sistema de monitoreo de cabeza |

El firmware en C++ contempla calibración de posición neutra, filtrado de señales y cálculo de inclinación.

| Parámetro experimental | Valor documentado |
|---|---|
| Muestreo | ~50 Hz |
| Pitch | ±15° |
| Roll | ±25° |
| Alerta preventiva | 1 s |
| Alerta crítica | 3 s |

Estos valores son experimentales y no constituyen umbrales médicos.

### 4. Python Bridge

Puente de integración entre hardware y backend. Recibe datos mediante comunicación serial USB y los transmite mediante solicitudes HTTPS utilizando PySerial, Requests y JSON.

### 5. Backend y API REST

Servicio basado en Node.js y Express.js que contempla gestión de dispositivos, recepción de lecturas, registro de eventos y alertas, preferencias y consultas de historial y resúmenes de monitoreo.

### 6. Bases de datos

- **PostgreSQL:** almacenamiento centralizado de dispositivos, lecturas, eventos, alertas y preferencias.
- **Room / SQLite:** persistencia local en Android.
- **SQLCipher:** tecnología contemplada para cifrado de almacenamiento local.

### 7. Plataforma web

Dashboard desarrollado con Flutter Web y Dart para consultar información mediante la API REST: lecturas de sensores, frecuencia cardiaca, SpO₂ estimada, eventos, alertas y registros históricos.

### 8. Infraestructura

El proyecto contempla Railway para despliegue, Docker para contenedorización, Nginx como servidor web y Git/GitHub para control de versiones. La comunicación entre servicios utiliza HTTPS según la configuración documentada.

## Stack tecnológico

| Área | Tecnologías |
|---|---|
| Lenguajes | Kotlin, JavaScript, Python, C++, Dart, SQL |
| Android | Jetpack Compose, CameraX, ViewModel, MVVM, WorkManager |
| Visión artificial | MediaPipe Face Landmarker, EAR |
| Frontend | Flutter Web, Dart |
| Backend | Node.js, Express.js, REST, JSON |
| Persistencia | PostgreSQL, SQLite, Room, SQLCipher |
| IoT | ESP32, MPU6050, Arduino, I2C, BLE |
| Integración | PySerial, Requests, Retrofit, OkHttp, HTTPS |
| Cloud y DevOps | Railway, Docker, Nginx |
| Versionamiento | Git, GitHub |

## Instalación y configuración

### Requisitos generales

- Git y Android Studio con el SDK requerido por el proyecto.
- Node.js, npm y PostgreSQL.
- Python y las dependencias del puente serial.
- Flutter SDK.
- Arduino IDE o entorno compatible con ESP32.
- Hardware ESP32, MPU6050 y cable USB de datos.
- Docker, si se utiliza el despliegue mediante contenedores.

### Preparación de los módulos

<!-- TODO: Añadir URL real del repositorio, estructura de carpetas, versiones, comandos verificados, migraciones y variables de entorno. -->

1. Clonar el repositorio desde su URL de GitHub.
2. Configurar PostgreSQL y preparar el esquema de datos según los archivos reales del backend.
3. Instalar las dependencias del backend y configurar sus credenciales y URL de conexión.
4. Abrir el módulo Android en Android Studio, sincronizar Gradle y configurar la URL de la API.
5. Compilar y cargar el firmware en el ESP32 según el cableado y configuración del proyecto.
6. Preparar el entorno Python, configurar el puerto serial y la URL de la API.
7. Configurar el módulo Flutter Web para consumir el backend.
8. Verificar la comunicación entre módulos y realizar pruebas controladas.

Los comandos específicos, rutas y versiones de dependencias se incorporarán cuando se verifiquen los archivos del repositorio. Esta guía describe el orden general de configuración, no una instalación reproducible ya comprobada.

## Privacidad y seguridad

El sistema trabaja con imágenes faciales y datos fisiológicos potencialmente sensibles. Se recomienda obtener consentimiento informado, minimizar la recopilación, limitar accesos y evitar publicar registros personales, imágenes identificables, credenciales, tokens o archivos `.env` en GitHub.

HTTPS y SQLCipher son tecnologías descritas en el proyecto; su uso no implica por sí solo una auditoría de seguridad ni cumplimiento normativo certificado.

## Estado y futuras mejoras

**Estado:** prototipo académico. La documentación de referencia menciona firmware IoT V0.4.2, API REST 0.6.3.1 y rama `feature/iot-railway`; su vigencia debe confirmarse en el repositorio.

Propuestas de trabajo futuro:

- Evaluar precisión, latencia y falsas alarmas en condiciones controladas.
- Mejorar la calibración y robustez ante cambios de iluminación y movimiento.
- Evaluar autonomía y estabilidad de la comunicación IoT.
- Incorporar pruebas automatizadas y documentación reproducible de la API.
- Revisar privacidad, seguridad y usabilidad.
- Explorar validación con especialistas antes de cualquier aplicación clínica.

## Autoría y licencia

<!-- TODO: Añadir nombres, perfiles de GitHub, institución, colaboradores y contribuciones individuales. -->

Proyecto universitario de ingeniería y desarrollo tecnológico.

**Licencia:** pendiente de definición por los titulares del proyecto. No se concede una licencia de código abierto mediante este README.

---

**NarcoMonitor / NarcoAlert IoT** · Desarrollo de software, visión por computadora e Internet de las Cosas.

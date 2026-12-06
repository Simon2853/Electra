# Electra — Registro de pruebas eléctricas en terreno

Aplicación Android para **Induztek Ingeniería SpA** (caso CITT Plaza Norte, DSY1105 Desarrollo de
Aplicaciones Móviles). Permite que el ingeniero o técnico registre en el mismo momento cada prueba
eléctrica que hace en terreno (transformadores, relés, celdas, cables), con evidencia de foto y GPS,
consulte el historial comparable de cada equipo y formalice los protocolos. Además, puede entregar
de inmediato un respaldo al cliente sin volver a un computador.

Los datos viven en un **backend de microservicios** (Spring Boot + MySQL) al que la app se conecta
con **Retrofit** a través de un **API Gateway**:
👉 [Electra-Backend](https://github.com/Simon2853/Electra-Backend) (repositorio aparte, con su propia guía para levantarlo).

> Todos los datos son ficticios. No se usan protocolos reales de clientes.

### Contenido de este README (según la pauta de entrega)

| Punto de la pauta | Dónde está |
|---|---|
| Nombre de la app | **Electra** (título) |
| Integrantes | [Integrantes](#integrantes) |
| Funcionalidades | [Funcionalidades implementadas](#funcionalidades-implementadas) |
| Endpoints usados (propios y externos) | [Endpoints utilizados](#endpoints-utilizados) |
| Instrucciones para ejecutar | [Cómo ejecutar](#cómo-ejecutar) |
| APK firmado y ubicación del .jks | [APK firmado](#apk-firmado) |
| Código fuente de microservicios y app | [Código fuente](#código-fuente) |
| Evidencia de trabajo (commits por persona) | [Commits por persona](#commits-por-persona) y [Planificación (Trello)](#planificación-trello) |

## Código fuente

| Parte | Repositorio | Contenido |
|---|---|---|
| **App móvil** (Kotlin) | Este repositorio: [Simon2853/Electra](https://github.com/Simon2853/Electra) | `app/src/main` código de la app (Compose + MVVM), `app/src/test` pruebas unitarias, `apk/` APK firmado, `docs/capturas` evidencias |
| **Microservicios** (Java, Spring Boot) | [Simon2853/Electra-Backend](https://github.com/Simon2853/Electra-Backend) | `usuarios-service`, `pruebas-service`, `protocolos-service`, `archivos-service`, `api-gateway`, `eureka-server`, `scripts/` (SQL de creación y datos demo) e `iniciar-todo.cmd` |

## Integrantes

| Nombre | Rol en el proyecto |
|---|---|
| **Simón Muñoz** | Proyecto individual: diseño, desarrollo de la app Android y de los microservicios, pruebas y documentación. |

### Commits por persona

| Repositorio | Autor (GitHub) | Commits |
|---|---|---:|
| [Electra](https://github.com/Simon2853/Electra/commits/main) (app Android) | Simón Muñoz (`Simon2853`) | 40 |
| [Electra-Backend](https://github.com/Simon2853/Electra-Backend/commits/main) (microservicios) | Simón Muñoz (`Simon2853`) | 22 |

Al ser un proyecto individual, todos los commits son del mismo autor. Se puede comprobar en cada repositorio con
`git shortlog -sn`.

## Planificación (Trello)

Tablero público: 👉 [trello.com/b/aMKRXJcc/electra](https://trello.com/b/aMKRXJcc/electra)

La planificación se organizó en **5 semanas** (23 oct – 22 nov). Cada semana tiene una tarjeta de título y
sus actividades, con etiqueta (_App Android_, _Backend_, _Pruebas_, _Entrega_, _Documentación_), fechas,
checklist y responsable. Como es un proyecto individual, todas las tarjetas están asignadas a Simón Muñoz.

| Semana | Fechas | Objetivo |
|---|---|---|
| 1 | 23–29 oct | App base: estructura, navegación, registrar prueba con cámara y GPS |
| 2 | 3–9 nov | Cuentas de usuario: recuperar contraseña, editar perfil y cambiar contraseña |
| 3 | 10–14 nov | Roles, foto de perfil, pruebas asociadas a su usuario y tema claro/oscuro |
| 4 | 15–19 nov | Preparación para el backend: Retrofit, Coil, pruebas de ViewModels y diseño de los microservicios |
| 5 | 20–22 nov | Microservicios, integración con la app, Open-Meteo, Splash, pruebas con cobertura y entrega |

> El tablero se armó al final del proyecto para registrar la planificación semanal. El avance real de cada
> tarea se puede verificar en el historial de commits de [Electra](https://github.com/Simon2853/Electra/commits/main)
> y [Electra-Backend](https://github.com/Simon2853/Electra-Backend/commits/main); la implementación de los
> microservicios se concentró en la semana 5.

### Capturas del tablero

La lista _Hecho_ completa, de la semana 1 a la 5:

![Trello: semana 1 y 2](docs/capturas/trello-1.png)
![Trello: semana 2 y 3](docs/capturas/trello-2.png)
![Trello: semana 4 y 5](docs/capturas/trello-3.png)
![Trello: semana 5, microservicios e integración](docs/capturas/trello-4.png)
![Trello: semana 5, pruebas y entrega](docs/capturas/trello-5.png)

### Mejoras de diciembre

Después de la semana 5 se agregaron 3 tareas de mejora, que pasaron por _Lista de tareas → En proceso → Hecho_:
pasar los microservicios a Java Spring Boot, quitar la selección de rol del registro (solo el administrador
asigna roles) y mejorar la recuperación de contraseña (pregunta de seguridad y bloqueo por intentos).

1. Las 3 tareas en _Lista de tareas_:

![Trello: 3 mejoras en la lista de tareas](docs/capturas/trello-6.png)

2. _Pasar microservicios a Java Spring Boot_ en proceso:

![Trello: migración a Java en proceso](docs/capturas/trello-7.png)

3. Migración terminada; _Mejorar en registro la selección de rol_ en proceso:

![Trello: selección de rol en proceso](docs/capturas/trello-8.png)

4. Selección de rol terminada; _Mejora de recuperación de contraseña_ en proceso:

![Trello: recuperación de contraseña en proceso](docs/capturas/trello-9.png)

5. Las 3 mejoras terminadas (26 tarjetas en _Hecho_):

![Trello: todas las mejoras terminadas](docs/capturas/trello-10.png)

## Problema que resuelve

Hoy el cliente no recibe ningún respaldo en el momento de la prueba: el técnico anota en papel y
transcribe días después. Electra:

- **Registra la prueba en terreno** con formulario validado, foto del equipo, ubicación GPS y el clima
  del lugar, y la deja en estado _registrada en terreno_.
- **Entrega un respaldo inmediato** al cliente (botón _Compartir respaldo_: correo, WhatsApp, etc.).
- **Guarda un historial trazable por equipo** en el servidor y compara cada medición con la anterior del mismo tipo.
- **Formaliza protocolos** (_Registrado en terreno → Formalizado_) desde el teléfono; solo el supervisor
  o el administrador pueden hacerlo y, una vez formalizado, ya no se modifica.
- **Comparte los datos entre usuarios y dispositivos**: lo que registra el técnico lo revisa el supervisor desde su propio teléfono.

## Funcionalidades implementadas

| Requisito de la evaluación | Implementación |
|---|---|
| Consumo de microservicios con Retrofit | `data/remote/`: una interfaz Retrofit por microservicio (`Apis.kt`), DTOs (`Dtos.kt`) y repositorios `Remoto*` que reemplazan a los locales sin cambiar ViewModels ni pantallas. Todas las llamadas van al **API Gateway** (puerto 8080); la URL se configura en un solo lugar (`ConfiguracionApi.BASE_URL`). |
| CRUD completo desde la app | **Crear:** registrar pruebas y protocolos, registrarse, subir fotos (POST). **Leer:** Home, historial por equipo, detalle, protocolos y usuarios (GET). **Actualizar:** observaciones, formalizar, perfil, contraseña, pregunta de seguridad y rol (PUT). **Eliminar:** pruebas, protocolos y foto de perfil, con confirmación y control por rol (DELETE). Todo se guarda en MySQL a través de los microservicios. |
| Manejo de errores y excepciones | `Conexion.llamar` tiene un `catch` por cada excepción esperable: `UnknownHostException` (servidor no encontrado o túnel apagado), `SocketTimeoutException` (tiempo agotado), `MalformedJsonException` / `JsonParseException` (respuesta inválida) y el resto de `IOException` (sin red); también los 502/503/504 del Gateway. Cada caso es un `FallaConexion` con su mensaje, que aparece en la franja roja superior; la app no se cae, reintenta cada 10 s y al volver el servidor la pantalla recarga sus datos sola. Los errores de programación no se capturan, para no ocultarlos. En los recursos del teléfono: `ActivityNotFoundException` (sin app de cámara o de mapas), `SecurityException` (permiso revocado) e `IOException` (imagen ilegible), cada uno con su aviso, y `SQLiteException` al guardar en Room. Probado en `ExcepcionesTest.kt`. |
| Fotos en el servidor | La foto de evidencia y la de perfil se suben a `archivos-service` (multipart) y se muestran con **Coil** usando el mismo cliente HTTP que Retrofit. |
| API externa | **Open-Meteo** (`data/remote/OpenMeteo.kt`, sin clave): al capturar el GPS en _Registrar prueba_ se muestran temperatura, humedad y estado del tiempo; con humedad ≥ 80 % o lluvia se advierte que el ambiente puede alterar la medición, y el técnico puede agregarlo a las observaciones. Va directo a Internet, no pasa por el Gateway. |
| Splash Screen | `core-splashscreen` con el logo de Electra (`Theme.Electra.Splash`), en modo claro y oscuro. |
| Persistencia local (Room) | Si se registra una prueba **sin conexión**, no se pierde: queda en la base SQLite del teléfono (`data/local/`: entidad `PruebaPendienteEntity`, DAO `PruebaPendienteDao`, base `ElectraDatabase`). Se envía sola al volver la conexión, o con **Enviar ahora** en la pantalla _Pendientes de envío_ (acceso naranja en el Home); también se puede descartar. **Local vs. externo:** en el teléfono queda solo lo que aún no llega al servidor (Room) y la sesión y el tema (SharedPreferences); los datos de la empresa viven en MySQL de los microservicios. |
| Pruebas unitarias | **191 pruebas** JUnit en 8 archivos de `app/src/test` (por funcionalidad), con servidor falso; **94,0 % de cobertura** de líneas del código lógico medida con JaCoCo (mínimo exigido 80 %). |
| Interfaz organizada y navegación clara | Material 3 con paleta corporativa centralizada (`ui/theme`), barra superior común, Home con resumen real, 18 pantallas conectadas en un `NavHost`, tema claro / oscuro / del sistema. |
| Formularios validados con íconos y mensajes | Login, Registro, Recuperar contraseña, Editar perfil, Cambiar contraseña, Registrar prueba, Crear protocolo y Editar observación. Cada campo muestra ícono de error rojo + mensaje animado o check verde si es válido. Las reglas se validan en la app (`validation/Validaciones.kt`) **y de nuevo en el servidor**. |
| Roles y permisos | **4 roles**: Técnico, Supervisor, Auditor / Cliente y Administrador (`model/Rol.kt`). El servidor aplica la misma regla: el técnico solo ve lo suyo, el supervisor ve todo y formaliza, el auditor ve todo pero es de solo lectura (no crea, formaliza, edita ni elimina) y el administrador además gestiona usuarios. **El rol no se elige al registrarse:** toda cuenta nueva parte como técnico y solo un administrador lo cambia (_Perfil → Usuarios_); el servidor lo comprueba (403 si quien pide el cambio no es administrador, 409 si es su propia cuenta). El primer administrador lo crea `usuarios-service` al arrancar: `admin@demo.cl` / `Admin#2026`. |
| Gestión de cuentas (administrador) | En _Perfil → Usuarios_, el lápiz de cada cuenta abre **Editar cuenta**: el administrador cambia el **usuario con que se inicia sesión**, el **nombre** y, si quiere, la **contraseña** (formulario validado con las mismas reglas del registro). Después esa persona entra con los datos nuevos. Sus pruebas, protocolos y fotos pasan al usuario nuevo (el backend los actualiza en los 4 microservicios y, si uno no responde, deshace todo). Si el administrador cambia su propio usuario o contraseña, se cierra la sesión para que entre de nuevo. |
| Programación orientada a objetos | **Clases e interfaces:** cada fuente de datos es una interfaz (`PruebasRepository`, `ProtocolosRepository`, `UsuariosRepository`, `PendientesRepository`, `ClimaRepository`, `SesionRepository`, `AjustesRepository`) con varias implementaciones: remota (Retrofit), Room, `SharedPreferences` o en memoria (pruebas). Los ViewModels reciben la interfaz, no la clase concreta. **Herencia:** los ViewModels heredan de `ViewModel`, `ElectraDatabase` de `RoomDatabase` y, en el backend, las excepciones de negocio (`Prohibido`, `Conflicto`, `NoEncontrado`…) de `ErrorNegocio`. **Polimorfismo:** en las clases selladas `ResultadoEliminacion`, `FallaConexion` y `ResultadoRecuperacion` cada caso sobrescribe `mensaje`, y la pantalla lo muestra sin preguntar con `if` cuál es; `ResultadoUbicacion` y `FotoPreparada` modelan cada resultado posible como un tipo distinto; `ProveedorUbicacion` tiene la implementación real de Android y una falsa en las pruebas, y el ViewModel usa cualquiera de las dos; `Rol` (enum) concentra los permisos de los 4 roles. |
| Animaciones | Transiciones entre pantallas, sacudida del formulario al fallar, mensajes de error que se despliegan, botón con progreso, barra de fortaleza de contraseña, contadores del Home, franja de conexión que aparece y desaparece. |
| Recuperación de contraseña segura | Dos pasos con transición animada: (1) usuario + **pregunta de seguridad** elegida al registrarse, (2) contraseña nueva, solo si la respuesta fue correcta. Tras **5 respuestas incorrectas** el servidor bloquea la recuperación **15 minutos** (cuenta regresiva en pantalla). Un usuario inexistente recibe una pregunta señuelo y los mismos mensajes, así no se revela qué cuentas existen. La nueva contraseña debe ser distinta de la actual. Las cuentas antiguas configuran su pregunta en _Perfil → Pregunta de seguridad_. El resultado se modela con la clase sellada ResultadoRecuperacion (polimorfismo). |
| Recursos nativos (≥ 2) | **Cámara** (`TakePicture` + `FileProvider`), **GPS** (`LocationManager`, con tiempo máximo y respaldo con la última ubicación), **vibración** y **hoja de compartir** del sistema. |

## Endpoints utilizados

### Microservicios propios (a través del API Gateway)

Todas las rutas se llaman sobre `BASE_URL` (hoy `https://zn6r5l5v-8080.brs.devtunnels.ms/`, el Gateway
expuesto con el reenvío de puertos de VS Code). El Gateway las reenvía al microservicio según el prefijo.
Están declaradas en `app/src/main/java/com/example/electra/data/remote/Apis.kt`; la documentación
Swagger de cada servicio está en `http://localhost:808X/swagger-ui.html`.

| Método | Ruta | Microservicio | Uso en la app |
|---|---|---|---|
| POST | `/api/auth/registro` | usuarios-service | Registro de cuenta (201 creada · 409 usuario repetido) |
| POST | `/api/auth/login` | usuarios-service | Iniciar sesión (200 · 401 contraseña incorrecta) |
| POST | `/api/auth/recuperacion/pregunta` | usuarios-service | Recuperar contraseña, paso 1: pregunta de seguridad (200; señuelo si el usuario no existe) |
| POST | `/api/auth/recuperacion/verificar` | usuarios-service | Recuperar contraseña, paso 1: verificar la respuesta (204 · 401 con `X-Intentos-Restantes` · 429 con `Retry-After`) |
| POST | `/api/auth/restablecer` | usuarios-service | Recuperar contraseña, paso 2: respuesta + contraseña nueva (204 · 401 · 409 igual a la actual · 429) |
| GET | `/api/usuarios` | usuarios-service | Gestión de usuarios (solo administrador) |
| GET | `/api/usuarios/{usuario}` | usuarios-service | Nombre, rol y avatar en Home y Perfil |
| PUT | `/api/usuarios/{usuario}/nombre` | usuarios-service | Editar perfil |
| PUT | `/api/usuarios/{usuario}/contrasena` | usuarios-service | Cambiar contraseña (204 · 401 clave actual incorrecta) |
| PUT | `/api/usuarios/{usuario}/pregunta` | usuarios-service | Definir o cambiar la pregunta de seguridad (204 · 401 contraseña incorrecta) |
| PUT | `/api/usuarios/{usuario}/avatar` | usuarios-service | Foto o color del avatar |
| PUT | `/api/usuarios/{usuario}/rol` | usuarios-service | Cambiar el rol de otro usuario (administrador) |
| PUT | `/api/usuarios/{usuario}/cuenta` | usuarios-service | _Usuarios → lápiz → Editar cuenta_: el administrador cambia el usuario, el nombre y la contraseña de una cuenta (403 · 409 si el usuario está ocupado · 503) |
| POST | `/api/pruebas` | pruebas-service | Registrar prueba eléctrica |
| GET | `/api/pruebas?usuario=…&equipo=…` | pruebas-service | Home, historial del equipo, detalle de protocolo (filtra según el rol) |
| GET | `/api/pruebas/equipos?usuario=…` | pruebas-service | Selector de equipos con registros |
| GET | `/api/pruebas/{id}?usuario=…` | pruebas-service | Detalle y confirmación de la prueba |
| DELETE | `/api/pruebas/{id}?usuario=…` | pruebas-service | Botón **Eliminar prueba** en el detalle (204 · 403 si no es quien la registró ni administrador · 404); después borra su foto en archivos-service |
| POST | `/api/protocolos` | protocolos-service | Crear protocolo (el servidor asigna el número) |
| GET | `/api/protocolos?usuario=…` | protocolos-service | Lista de protocolos y resumen del Home |
| GET | `/api/protocolos/siguiente-numero` | protocolos-service | Número referencial al crear; también se usa para el reintento de conexión |
| GET | `/api/protocolos/{numero}?usuario=…` | protocolos-service | Detalle del protocolo |
| PUT | `/api/protocolos/{numero}/estado` | protocolos-service | Formalizar (supervisor o admin · 409 si ya está formalizado) |
| PUT | `/api/protocolos/{numero}/observaciones` | protocolos-service | Editar observaciones (409 si está formalizado) |
| DELETE | `/api/protocolos/{numero}?usuario=…` | protocolos-service | Botón **Eliminar protocolo** en el detalle (204 · 403 · 409 si ya está formalizado) |
| POST | `/api/archivos?categoria=…&subidoPor=…` | archivos-service | Subir foto de evidencia o de perfil (multipart, campo `archivo`) |
| GET | `/api/archivos/{id}` | archivos-service | Mostrar la foto con Coil |
| DELETE | `/api/archivos/{id}?usuario=…` | archivos-service | Borrar la foto de perfil anterior |

Ejemplo de respuesta (`POST /api/auth/login`):

```json
{ "id": 7, "usuario": "tec@demo.cl", "nombre": "Tecnico Demo", "rol": "tecnico",
  "veRegistrosDeTodos": false, "avatar": { "color": null, "fondo": null, "foto": null }, "creadaEn": 1795278160925 }
```

### API externa: Open-Meteo

Gratuita y sin clave. Se llama directo a Internet con su propio Retrofit (`data/remote/OpenMeteo.kt`),
sin pasar por el Gateway, cuando el técnico captura el GPS en _Registrar prueba_.

| Método | URL | Uso en la app |
|---|---|---|
| GET | `https://api.open-meteo.com/v1/forecast?latitude={lat}&longitude={lon}&current=temperature_2m,relative_humidity_2m,weather_code` | Clima actual en el lugar de la prueba |

Ejemplo de respuesta (solo la parte que usa la app):

```json
{ "current": { "temperature_2m": 18.4, "relative_humidity_2m": 62, "weather_code": 2 } }
```

La app lo muestra como _"18,4 °C · 62 % humedad · Parcialmente nublado"_ y advierte si la humedad es
≥ 80 % o hay precipitación (`model/Clima.kt`).

## Arquitectura

```mermaid
flowchart LR
    subgraph App Android
        UI[Pantallas Compose] --> VM[ViewModels]
        VM --> R[Repositorios<br/>interfaces]
        R --> RR[Remoto* + Retrofit]
        R --> OM[RemotoClimaRepository]
        R --> SP[(SharedPreferences<br/>sesión y tema)]
        R --> DB[(Room · electra.db<br/>pruebas sin enviar)]
    end
    RR -- "HTTP / JSON" --> GW[API Gateway :8080]
    GW --> MS[usuarios · pruebas · protocolos · archivos<br/>microservicios + MySQL]
    OM -- "HTTPS" --> EXT[Open-Meteo<br/>API externa]
```

```
com.example.electra
├── data/          Interfaces de repositorio, AppContainer, sesión/tema y repositorios en memoria (pruebas)
│   ├── local/     Room: entidad, DAO y base de datos de las pruebas sin enviar
│   └── remote/    Retrofit: configuración, APIs, DTOs, Conexion, repositorios remotos y Open-Meteo
├── device/        Recursos nativos: cámara (archivos), GPS, vibración, compartir
├── model/         Prueba, Protocolo, Rol, Clima, catálogo de equipos y textos de respaldo
├── navigation/    Rutas y NavHost con transiciones
├── validation/    Reglas de validación puras (sin Android)
└── ui/
    ├── components/  Campo validado, selector, botón con carga, barra superior, aviso sin conexión
    ├── screen/      Pantallas Compose
    ├── theme/       Paleta y tema Material 3
    └── viewmodel/   ViewModels con StateFlow para cada pantalla con estado o datos
```

Más detalle en [ARCHITECTURE.md](ARCHITECTURE.md) y [PROCESO.md](PROCESO.md).

## Requisitos

- Android Studio en una versión compatible con AGP 9.4 (usa su JDK incluido).
- Android SDK 37; dispositivo o emulador con Android 7.0 (API 24) o superior.
- El **backend levantado** (ver el README de [Electra-Backend](https://github.com/Simon2853/Electra-Backend):
  `iniciar-todo.cmd` o paso a paso) y MySQL encendido en Laragon.
- Para probar la cámara y el GPS en el emulador: _Extended controls → Camera / Location_.
- Para el clima: el emulador o teléfono necesita acceso a Internet.

## Cómo ejecutar

1. Con MySQL encendido, cargar las bases y los datos demo (opcional, pero deja una cuenta por rol, pruebas y
   protocolos para probar): desde la raíz de Electra-Backend, en la Terminal de Laragon o CMD,
   `mysql -uroot --default-character-set=utf8mb4 < scripts\electra_bd_y_datos_demo.sql`.
   Luego levantar el backend (`iniciar-todo.cmd`) y comprobar que en http://localhost:8761 aparezcan los 5 servicios en estado UP.
2. Ajustar `BASE_URL` en `app/src/main/java/com/example/electra/data/remote/ConfiguracionApi.kt`.
   Hoy apunta a la URL pública del túnel de VS Code (`https://zn6r5l5v-8080.brs.devtunnels.ms/`), que solo
   responde mientras ese túnel y el backend del autor estén encendidos. Para probarlo en otro computador hay que cambiarla:
   - **Emulador** (backend en el mismo computador): `http://10.0.2.2:8080/`.
   - **Teléfono físico**: la URL pública del reenvío del puerto 8080 en VS Code (pestaña _Puertos_,
     visibilidad _Public_), por ejemplo `https://abc123-8080.brs.devtunnels.ms/`. Debe terminar en `/`
     y cambia cada vez que se crea el túnel.
3. Abrir el proyecto en Android Studio, esperar la sincronización de Gradle, elegir el dispositivo y presionar **Run ▶**.
4. En Android 17 la app pide el permiso de **dispositivos cercanos / red local**: hay que aceptarlo
   para llegar a `10.0.2.2` (con la URL pública no se pide).
5. En la app: **Regístrate**, crea tu cuenta, inicia sesión y usa **Registrar nueva prueba**.

La sesión queda guardada en el teléfono: al volver a abrir la app se entra directo al Home hasta que se
use **Perfil → Cerrar sesión**.

Desde la terminal:

```powershell
.\gradlew assembleDebug          # genera app/build/outputs/apk/debug/app-debug.apk
.\gradlew installDebug           # instala en el dispositivo conectado
```

### Cuentas de prueba (una por rol)

Para entrar con otro rol, se inicia sesión con una cuenta que ya tenga ese rol. La app detecta el rol solo
al iniciar sesión; en el login no se elige nada.

| Rol | Usuario | Contraseña | Qué puede hacer |
|---|---|---|---|
| **Técnico** | `tec@demo.cl` | `123456` | Registrar pruebas y crear protocolos. Solo ve lo suyo |
| **Supervisor** | `sup@demo.cl` | `123456` | Ver todo y formalizar protocolos. No registra pruebas |
| **Administrador** | `admin@demo.cl` | `Admin#2026` | Todo lo anterior y además gestionar usuarios y roles |
| **Auditor / Cliente** | `aud@demo.cl` | `Auditor#2026` | Ver las pruebas y protocolos de todos, sin crear, formalizar, editar ni eliminar nada (solo lectura) |

Para cambiar de rol: **Perfil → Cerrar sesión** y entrar con otra cuenta. Una cuenta nueva siempre se crea
como técnico; para darle otro rol, el administrador lo asigna en **Perfil → Usuarios**. El administrador lo
crea `usuarios-service` la primera vez que arranca, si todavía no existe ninguno.

## Pruebas y cobertura

Las pruebas evaluadas son **unitarias** (JVM, sin emulador) y están en `app/src/test/java/com/example/electra/`:

| Archivo | Pruebas | Qué cubre |
|---|---:|---|
| `AutenticacionTest.kt` | 36 | Login, registro con pregunta de seguridad, recuperar contraseña en dos pasos (pregunta señuelo, intentos restantes, bloqueo y cuenta regresiva, contraseña repetida), reglas de validación, errores del servidor y sin conexión |
| `PerfilTest.kt` | 31 | Perfil, editar nombre, usuario (solo el administrador, con formato de correo y confirmación) y foto de perfil (subida al servidor), cambiar contraseña, configurar la pregunta de seguridad, roles (solo el administrador los cambia; los 4 roles y el auditor de solo lectura), gestión de usuarios y tema |
| `PruebasElectricasTest.kt` | 22 | Registrar prueba (validaciones, foto, GPS, clima de Open-Meteo), historial, detalle y Home |
| `PendientesTest.kt` | 21 | Persistencia local con Room: guardar sin conexión, envío automático y manual, descartar, contador del Home, repositorio de Room con DAO falso |
| `EliminarTest.kt` | 23 | Eliminar pruebas y protocolos: quién puede (creador o administrador), protocolo formalizado, foto en archivos-service, mensajes de error |
| `ProtocolosTest.kt` | 23 | Crear, listar, formalizar y editar protocolos, permisos por rol (el auditor ve pero no modifica), número del servidor, reconexión automática |
| `ExcepcionesTest.kt` | 13 | Manejo de excepciones: cada error de red o de formato (servidor no encontrado, tiempo agotado, JSON inválido, servicio caído) se captura con su propio `catch` y muestra su mensaje; la app no se cae y los errores de programación no se ocultan |
| `EditarCuentaTest.kt` | 22 | Editar cuenta (correo válido, minúsculas, aviso sin cambios y confirmación antes de cambiar el acceso): el admin cambia usuario y contraseña y se entra con los datos nuevos, contraseña opcional, errores por campo, usuario ocupado, sin permiso, cambio de la propia cuenta (cierra la sesión) y respuestas del servidor |
| `Apoyo.kt` | — | Datos de ejemplo y **APIs falsas** que responden como los microservicios (códigos 200, 201, 204, 401, 403, 404, 409, 429, 503, cabeceras `Retry-After` / `X-Intentos-Restantes` o falta de red) |

```powershell
.\gradlew testDebugUnitTest              # ejecuta las 191 pruebas
.\gradlew coberturaPruebas               # + informe JaCoCo en app/build/reports/cobertura/html/index.html
.\gradlew verificarCoberturaPruebas      # falla si la cobertura baja del 80 %
```

La cobertura (94,0 % de líneas) se mide sobre el código lógico: `model`, `validation`, `ui/viewmodel` y
`data` (incluidos los repositorios remotos). Se excluye lo que necesita Android en ejecución: pantallas,
navegación, tema, recursos del dispositivo, `AppContainer`, `SharedPreferences` y la base Room
(`ElectraDatabase` y el código que Room genera); el repositorio de Room sí se prueba, con un DAO falso.

> Como pide la pauta, no hay pruebas de interfaz ni instrumentadas (`androidTest`): todas son unitarias.

## APK firmado

| | Ubicación |
|---|---|
| **APK firmado** (listo para instalar) | [`apk/electra-release.apk`](apk/electra-release.apk), en este repositorio |
| **Llave `.jks`** | `C:\Users\simon\keystores\electra.jks` en el computador del autor (alias `electra`); fuera del repositorio a propósito |

El APK de entrega se firma con ese keystore propio desde Android Studio:

1. **Build → Generate Signed App Bundle or APK… → APK → Next**.
2. **Key store path → Choose existing…** → `C:\Users\simon\keystores\electra.jks`, con su contraseña,
   alias `electra` y la contraseña de la clave. (La primera vez se creó con **Create new…**, completando al
   menos el nombre en _Certificate_.)
3. **Next → variante `release` → Create**.
4. Android Studio deja el APK en `app/release/app-release.apk`; se copia a `apk/electra-release.apk` para entregarlo.

**Configuración técnica en `app/build.gradle.kts`:** el bloque `signingConfigs { release }` firma la
variante release con los datos de `keystore.properties` (ruta del `.jks`, alias y contraseñas). Para usarlo:

1. Copiar [`keystore.properties.example`](keystore.properties.example) como `keystore.properties` y completar las contraseñas.
2. Ejecutar `.\gradlew assembleRelease` → `app/build/outputs/apk/release/app-release.apk` firmado.

Si `keystore.properties` no existe, el proyecto compila igual y se firma con la ventana de Android Studio.

> El `.jks` y sus contraseñas **no se suben a GitHub** (`.gitignore` excluye `*.jks`, `*.keystore` y
> `keystore.properties`). Si se pierden, no se puede publicar una actualización firmada con la misma clave.

El APK usa la `BASE_URL` que tenga el código al compilarlo (hoy el Gateway público), así que funciona en
cualquier teléfono con Internet mientras el backend y el túnel de VS Code estén encendidos.

### Capturas

**APK Firmado** (verificación de la firma con `apksigner`):

![Generación del APK firmado](docs/capturas/apk-firmado.png)

**Llave generada** (keystore `electra.jks` con el alias `electra`):

![APK firmado y archivo .jks](docs/capturas/jks.png)

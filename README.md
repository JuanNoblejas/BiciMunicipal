# Préstamo de bicicletas eléctricas — TySWeb 2026/27

Sistema de préstamo de bicicletas eléctricas para ayuntamientos (enunciado v2.2).
Sigue la arquitectura y las técnicas del libro de la asignatura (Macario Polo):
controlador → servicio → DAO/entidad en Spring Boot, frontends en Angular,
pagos con Stripe, correo con Brevo y mapa con WebSocket.

## Componentes (RT-ARQ-01, RT-ARQ-02)

| Componente | Tecnología | Puerto | Base de datos | Papel |
|---|---|---|---|---|
| `beusu` | Spring Boot | 8080 | `tysweb2627usuarios` | Cuentas, login, tokens de sesión, correos y pagos (Stripe) |
| `bealquileres` | Spring Boot | 8081 | `tysweb2627alquileres` | Municipios, estaciones, bicicletas, compras, alquileres y devoluciones; WebSocket del mapa |
| `simulador` | Spring Boot | 8082 | `tysweb2627alquileres` (lectura) | Mueve las bicicletas por rutas de CartoCiudad y avisa de su llegada |
| `feayto` | Angular 18 | 4200 | — | Frontend del empleado de ayuntamiento |
| `feus` (feusu) | Angular 18 | 4300 | — | Frontend del ciudadano |

Servicios externos: idee.es (municipios y puntos de interés), CartoCiudad (rutas),
OpenStreetMap (mapas), Stripe (pagos) y Brevo/Sendinblue (correo).

## Puesta en marcha

1. Bases de datos: ver [database/mysql/README.md](database/mysql/README.md)
   (`schema-usuarios.sql` y `schema.sql`, más las migraciones si ya existían).
2. Variables de entorno de cada backend (credenciales de MySQL y, en beusu, las
   claves de Brevo y de Stripe). **Las claves no están en el código**: se leen de
   variables de entorno (`SENDINBLUE_API_KEY`, `STRIPE_SECRET_KEY`, ...).
3. Arrancar, cada uno en su terminal: `beusu`, `bealquileres` y `simulador` con
   `.\mvnw.cmd spring-boot:run`; `feayto` y `feus` con `ng serve -o`
   (la primera vez, `npm install`).

`bealquileres`, `beusu` y `simulador` comparten una clave para las llamadas entre
backends (`CLAVE_BACKENDS`); el valor por defecto sirve para desarrollo, pero en
un despliegue real debe ser la misma clave secreta en los tres.

## Casos de uso

| Actor | Caso de uso | Frontend | Backend (endpoint principal) |
|---|---|---|---|
| Empleado / ciudadano | Registro | feayto `/registro`, feusu `/registro` | `PUT /users/registerMunicipio`, `PUT /users/registerCiudadano` |
| | Confirmar cuenta | enlace del correo | `GET /users/confirm/{token}` → redirige a feayto o feusu |
| | Login / logout | `/login` | `POST /users/login`, `POST /users/logout` |
| | Solicitar nueva contraseña | `/recuperar-contrasena` | `POST /users/request-password-reset` |
| | Crear nueva contraseña | `/crear-nueva-contrasena` | `GET /users/reset-password/{token}`, `POST /users/reset-password` |
| Ciudadano | Pago del alta (100 €) | feusu, menú | `GET /payments/prepay`, `GET /payments/confirm` |
| Empleado | Especificar municipio | feayto, menú | `POST /api/municipios/load` |
| | Ubicar estación | feayto | `GET /api/estaciones/buscarPuntos`, `POST /api/estaciones/crear` |
| | Comprar bicicletas | feayto | `POST /api/vehiculos/asignarVehiculos`, `GET /payments/prepayCompra`, `GET /payments/confirmCompra` |
| | Ubicar bicicletas | feayto | `POST /api/vehiculos/ubicarVehiculos` |
| | Gestionar bicicleta | feayto | `PUT /api/vehiculos/gestionarVehiculo/{id}` |
| | Consultar mapa | feayto | WebSocket `ws://.../wsMapa?sessionToken=...` |
| Ciudadano | Alquilar | feusu, menú | `GET /api/alquileres/estacionCercana`, `POST /api/alquileres/alquilar` |
| Simulador | Dejar | — (automático) | `POST /api/alquileres/dejar/{id}` (lo llama el simulador) |

## Decisiones de diseño

### DA-HTTP-01 — Códigos de estado HTTP

Mismo criterio en beusu y bealquileres:

| Código | Cuándo | Ejemplos |
|---|---|---|
| 400 Bad Request | Datos de la petición incompletos o no válidos | contraseña débil, coordenadas fuera de rango, destino igual al origen |
| 401 Unauthorized | Sin sesión, sesión no válida o credenciales incorrectas | login fallido, token caducado |
| 402 Payment Required | Falta un pago | alquilar sin haber pagado el alta (RN-ALQ-02); confirmar un pago que Stripe no ha cobrado |
| 403 Forbidden | Identidad conocida, pero sin permiso para esa operación | cuenta no confirmada, ciudadano en una operación de empleado (o al revés), estación de otro municipio, llamada entre backends sin la clave |
| 404 Not Found | El recurso no existe | municipio inexistente en idee.es, bicicleta o estación inexistente, "no estás en ninguna estación" |
| 409 Conflict | La operación choca con el estado actual | cuenta ya activa, municipio ya cargado, estación llena (RN-EST-03), bicicletas insuficientes, alquiler sin devolver (RN-ALQ-02), bicicleta que otro acaba de alquilar (RC-CON-01) |
| 410 Gone | El enlace de confirmación de cuenta ha caducado (RN-CUE-03) | — |
| 502 Bad Gateway | Ha fallado un servicio externo | idee.es, Stripe, Brevo, CartoCiudad, simulador o beusu no responden |

Excepción deliberada: el enlace de recuperación de contraseña responde igual
(404 / redirección con `?error=token`) tanto si no existe como si ha caducado, y
la solicitud responde siempre 204, para no revelar qué correos existen (RC-SEC-03).

### DA-ERR-01 — Formato de error uniforme

Los errores se lanzan como `ResponseStatusException` y Spring los devuelve en
formato *Problem Details* (`spring.mvc.problemdetails.enabled=true`):
`{ "status": 409, "title": "Conflict", "detail": "La estación de destino está llena; elige otra" }`.
Los frontends muestran siempre `error.detail`. Nunca se devuelven trazas
(`server.error.include-stacktrace=never`, RC-REL-02).

### DA-EXT-01 — Fallos y tiempos de espera con servicios externos

- Todas las llamadas salientes tienen tiempos máximos de espera configurables en
  `application.properties` (RC-PER-02): idee.es, beusu↔bealquileres, simulador,
  Stripe, Brevo y CartoCiudad.
- Un fallo externo se convierte en un 502 con mensaje claro y **la transacción
  se deshace** (RC-REL-01). Ejemplos: si el simulador no puede iniciar la ruta,
  el alquiler no se guarda y la bicicleta sigue en su estación; si idee.es falla
  a mitad de la carga, no queda el municipio a medias.
- Los correos se envían después del *commit* y en segundo plano: si Brevo falla,
  la cuenta ya está guardada y el usuario puede volver a registrarse (RN-CUE-05).
- Consultar mapa sigue funcionando sin simulador (sin bicicletas en circulación
  y con un aviso), sin cerrar el WebSocket (RC-DISP-01).
- Dejar: si bealquileres no responde cuando una bicicleta llega, el simulador
  reintenta el aviso (la operación es idempotente). Si el simulador se reinicia y
  pierde las bicicletas que movía, bealquileres le reenvía cada minuto los
  alquileres en curso. Ninguno de los dos casos requiere intervención manual
  (RC-DISP-02).

### DA-CON-01 — Concurrencia

Las operaciones que compiten por el mismo recurso se atienden de una en una con
métodos `synchronized` en el controlador (libro, capítulo 22). Cada método llama
a un servicio `@Transactional` que termina (*commit*) antes de liberar el bloqueo,
así que la siguiente petición ya ve los cambios:

- `asignarVehiculos` (Comprar): una bicicleta no se prerreserva dos veces (RC-CON-03).
- `ubicarVehiculos`: no se supera la capacidad de una estación (RC-CON-02).
- `alquilar`: dos ciudadanos no alquilan la misma bicicleta (RC-CON-01).

Además, las restricciones únicas de la base de datos (email, punto de interés de
la estación, nombre del municipio) se traducen a 409. Es suficiente porque hay
una sola instancia de bealquileres; con varias habría que bloquear en la base de
datos.

### DA-PAG-01 — Pagos

Modelo del libro (capítulo 25) con Stripe:
1. `prepay`: beusu crea un *PaymentIntent* con el importe que calcula el servidor
   (100 € el alta, 1200 € × bicicletas en las compras) y guarda su id.
2. El navegador envía la tarjeta **directamente a Stripe** (Stripe.js, `confirmCardPayment`).
3. `confirm`: beusu **no se fía del frontend**: consulta a Stripe que ese pago está
   `succeeded` antes de marcar el alta como pagada o de pedir a bealquileres
   que asigne las bicicletas (`confirmarCompra`, protegida con la clave entre
   backends). Así se evita el fraude descrito en el anexo 11.3.

Las compras siguen los estados del enunciado: prerreserva de 30 min (RN-COM-02),
asignación definitiva al confirmarse el pago (RN-COM-03).

## Trazabilidad de requisitos

| Requisito | Cómo se cumple | Prueba |
|---|---|---|
| RN-CUE-01 | Login 403 si la cuenta no está confirmada | `TestAccounts` |
| RN-CUE-02 | El municipio se valida contra idee.es al registrar | `TestAccounts` |
| RN-CUE-03, RT-CONF-01 | `token.cuenta.caducidad.minutos` (1440); caducado → 410 | `TestAccounts` |
| RN-CUE-04, RT-CONF-02 | `token.recuperacion.caducidad.minutos` (30), independiente | `TestAccounts` |
| RN-CUE-05 | Un registro sobre una cuenta no activa la sustituye entera | `TestAccounts` |
| RN-CIU-01 | El ciudadano no tiene municipio; Alquilar busca en todos los municipios | `TestAccounts`, `TestAlquilar` |
| RN-CIU-02 | Pago del alta de 100 € en feusu | `TestAccounts` + prueba con Stripe |
| RN-MUN-01 | Sin puntos de interés cargados → 409 en estaciones, bicicletas y mapa | prueba real |
| RN-EST-01/02/03 | Punto del municipio del empleado; capacidad; no superarla (contando las que vienen de camino) | `TestAlquilar` + prueba real |
| RN-BIC-01 | Autonomía = batería × 50 km, mostrada al alquilar | `TestAlquilar` |
| RN-BIC-02 | El simulador descuenta la batería según la distancia | prueba real (1,219 km → 97,56 %) |
| RN-BIC-03 | +25 %/hora en la estación (`Vehiculo.getBateriaActual`) | `TestAlquilar` |
| RN-BIC-04 | Solo se ofrecen y alquilan bicicletas activas | `TestAlquilar` |
| RN-COM-01..04 | Prerreserva de bicicletas libres, 30 min, definitiva al pagar, 1200 € | `TestCompras` |
| RN-ALQ-01/02 | En estación y activa; alta pagada (402) y sin alquiler pendiente (409) | `TestAlquilar` |
| RN-ALQ-03 | La devolución solo la registra el simulador (`/dejar` con clave) | `TestAlquilar` + prueba real |
| RC-SEC-01 | Contraseñas con BCrypt; nunca en el registro | `TestAccounts` |
| RC-SEC-02, RT-AUT-02 | bealquileres valida el token con `GET /users/validateSession` en cada operación y en el WebSocket | `TestAlquilar`, `TestWSMapa` |
| RC-SEC-03 | Respuesta idéntica exista o no el correo | `TestAccounts` |
| RC-SEC-04 | Tokens con caducidad; se borran o anulan al usarse | `TestAccounts` |
| RC-SEC-05, RC-AUD-01/02, RT-LOG-01 | `RequestLogFilter` (filtro propio, libro cap. 26) en beusu y bealquileres: hora, método, recurso, código y duración; tokens enmascarados; también en `logs/*.log` | `TestAccounts` (OutputCapture) |
| RC-PER-01 | 20 peticiones simultáneas: máx. 0,6 s en frío y 0,03 s después | medido |
| RC-PER-02 | Tiempos de espera configurables en todas las llamadas externas | — |
| RC-CON-01/02/03 | Ver DA-CON-01 | RC-CON-01: `TestAlquilar` (2 hilos) y prueba real; RC-CON-02/03: mismo mecanismo |
| RC-REL-01/03 | Transacciones; un fallo externo deshace la operación | `TestAlquilar` (simulador caído) |
| RC-REL-02 | Problem Details, sin trazas | — |
| RC-DISP-01/02 | Ver DA-EXT-01 | pruebas reales con servicios parados |
| RT-ARQ-01..03 | 2 frontends, 2 backends + simulador, 2 BD, HTTP + WebSocket | — |
| RT-AUT-01 | Login en beusu, que devuelve el token de sesión | `TestAccounts` |
| RT-LOC-01/02 | Consultar mapa: Leaflet + OpenStreetMap, actualizado por WebSocket | `TestWSMapa` |
| RT-LOC-03/04 | Alquilar: `navigator.geolocation.getCurrentPosition`; coordenadas editables | prueba en navegador |

## Pruebas

- `beusu`: 58 tests (`mvnw test`, H2 en memoria).
- `bealquileres`: 41 tests (H2 en memoria; beusu y el simulador se sustituyen por
  dobles de Mockito donde hace falta).
- `simulador`: arranque del contexto (necesita la BD de alquileres).
- Además, cada caso de uso se ha probado de punta a punta con MySQL, Stripe en
  modo test, idee.es, CartoCiudad y un navegador real.

# Base de datos MySQL

## Crear la base de datos

Con MySQL 8.0 o superior, ejecutar:

```bash
mysql -u root -p < database/mysql/schema.sql
```

El script crea `tysweb2627alquileres` con las tablas de `bealquileres` y del
simulador, sin datos de ejemplo. Los municipios y sus puntos de interés se
cargan desde idee.es con el caso de uso Especificar municipio.

## Base de datos de usuarios (RT-ARQ-02)

`beusu` tiene su propia base de datos, `tysweb2627usuarios`. Se crea
ejecutando una vez, como root, `schema-usuarios.sql` (también copia los
usuarios que hubiera en la base de datos antigua). `beusu` lee su URL de la
variable `BEUSU_DB_URL`; si no existe, usa `tysweb2627usuarios` en localhost.

## Configuración de los backends

`bealquileres` y `simulador` comparten la base de datos de alquileres. Se recomienda proporcionar las credenciales mediante variables de
entorno:

```text
DB_URL=jdbc:mysql://localhost:3306/tysweb2627alquileres?serverTimezone=Europe/Madrid&useSSL=false&allowPublicKeyRetrieval=true
DB_USERNAME=tysweb
DB_PASSWORD=<contraseña>
```

En PowerShell, antes de arrancar los backends:

```powershell
$env:DB_URL = "jdbc:mysql://localhost:3306/tysweb2627alquileres?serverTimezone=Europe/Madrid&useSSL=false&allowPublicKeyRetrieval=true"
$env:DB_USERNAME = "tysweb"
$env:DB_PASSWORD = "tu_contraseña"
```

Después ejecuta `schema.sql` una vez y arranca los tres servicios. `beusu`
usa `DDL_AUTO=validate` por defecto para detectar cambios de esquema sin
modificar automáticamente la base de datos. Sus tests usan H2 en memoria.

Migraciones de la base de datos de usuarios:
- `migration-20261020-account-flow.sql`: histórica (de cuando los usuarios
  estaban en la base de datos de alquileres); ya incluida en `schema-usuarios.sql`.
- `migration-20261117-ciudadano.sql`: ciudadano y pago del alta. Ejecútala si
  creaste `tysweb2627usuarios` antes de ese cambio.
- `migration-20261118-pagos.sql`: tabla `pago` (pagos de compras de bicicletas).
- `migration-20261130-firma.sql`: columna `users.firma` (firma del ciudadano). Necesaria
  antes de arrancar beusu, que valida el esquema (`ddl-auto=validate`).

Migraciones de la base de datos de alquileres (si se creó antes de cada cambio;
`bealquileres` arranca con `ddl-auto=update`, así que también las aplicaría solo):
- `migration-20261119-alquileres.sql`: tabla `alquiler` (caso de uso Alquilar).
- `migration-20261119-dejar.sql`: columna `vehiculo.hora_llegada` (caso de uso Dejar).

Para enviar los enlaces de confirmación y el correo informativo mediante
Brevo/Sendinblue, configura la API HTTP antes de arrancar `beusu`:

```powershell
$env:MAIL_ENABLED = "true"
$env:SENDINBLUE_API_KEY = "tu_clave_api_de_brevo"
$env:SENDINBLUE_SENDER_EMAIL = "tu-remitente-verificado@dominio.com"
$env:BACKEND_URL = "http://localhost:8080"
$env:FRONTEND_URL = "http://localhost:4200"
$env:FRONTEND_LOGIN_URL = "http://localhost:4200/login"
$env:FRONTEND_CIUDADANO_URL = "http://localhost:4300"
```

(`FRONTEND_CIUDADANO_URL` es feusu: los enlaces de los correos de los ciudadanos
llevan allí; los de los empleados, a feayto.)

Los tres correos (confirmación de cuenta, cuenta confirmada y recuperación de
contraseña) se envían con esa misma API de Brevo/Sendinblue.
Sin correo, `MAIL_ENABLED=false` mantiene el entorno de desarrollo operativo
sin enviar mensajes; para producción debe activarse el correo.

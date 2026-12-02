# TeqRuta Backend

API monolítica para respaldar los viajes registrados en Android y sus fotografías de boletas. Usa Java 25, Spring Boot 4.0.10 y Maven Wrapper 3.3.4 con Maven 3.9.14. El servidor HTTP usa el puerto 8181 de forma predeterminada. La configuración original documenta MySQL 8.4 y el flujo de viajes ya se verificó con MariaDB de XAMPP.

## Estructura

| Ruta | Contenido |
| --- | --- |
| `pom.xml`, `mvnw`, `mvnw.cmd`, `.mvn/wrapper/` | Compilación y empaquetado |
| `src/main/java/cl/teqruta/backend/TeqRutaApplication.java` | Entrada del servidor y del perfil de aprovisionamiento |
| `controller/`, `dto/`, `exception/` | Endpoints, DTO y respuestas de error |
| `service/` | Autenticación, cálculo y sincronización |
| `entity/`, `repository/` | Entidades y acceso a MySQL |
| `security/`, `config/` | JWT, BCrypt, permisos y alta de usuarios por consola |
| `src/main/resources/` | Configuración y migraciones Flyway |
| `src/test/java/cl/teqruta/backend/` | Pruebas unitarias y de integración |

Los starters administrados por Spring Boot incluyen Web MVC, Data JPA, Bean Validation, Security, OAuth2 Resource Server, Flyway, Actuator y Test. Se agregan MySQL Connector/J y `flyway-mysql` en tiempo de ejecución.

La migración [V1__usuarios_y_viajes.sql](src/main/resources/db/migration/V1__usuarios_y_viajes.sql) crea `usuarios` y `viajes`. Los usuarios tienen un nombre único y un hash BCrypt. Los viajes tienen UUID como clave primaria global, propietario mediante clave foránea e índice por usuario y fecha. Hibernate valida el esquema con `ddl-auto=validate`.

La migración [V2__boletas.sql](src/main/resources/db/migration/V2__boletas.sql) agrega `boletas` para MariaDB 10.4 y MySQL. `viaje_id` es clave primaria y foránea. La tabla guarda la imagen en un `MEDIUMBLOB`, su tipo MIME, tamaño en bytes, revisión local y fecha de modificación asignada por el servidor en milisegundos UTC. Las fotos se incluyen en los respaldos de la base de datos.

### Inventario de archivos Java

- Raíz del paquete: `TeqRutaApplication.java`.
- `controller`: `AuthController.java`, `ViajeController.java`.
- `service`: `AuthService.java`, `ReglasViaje.java`, `ViajeService.java`, `BoletaService.java`, `ImagenBoleta.java`.
- `repository`: `UsuarioRepository.java`, `ViajeRepository.java`, `BoletaRepository.java`.
- `entity`: `Usuario.java`, `Viaje.java`, `Boleta.java`, `Rol.java`, `EstadoViaje.java`, `Vehiculo.java`.
- `dto`: `LoginSolicitud.java`, `LoginRespuesta.java`, `ViajeSolicitud.java`, `ViajeRespuesta.java`.
- `security`: `Credenciales.java`, `TokensJwt.java`.
- `config`: `CrearUsuario.java`, `JwtConfig.java`, `PasswordsConfig.java`, `SecurityConfig.java`.
- `exception`: `ApiException.java`, `ApiExceptionHandler.java`.
- Pruebas: `config/JwtTest.java`, `service/ReglasViajeTest.java`, `integration/ViajesMySqlIT.java`.

Los demás archivos son `.gitignore`, `README.md`, `pom.xml`, `mvnw`, `mvnw.cmd`, `.mvn/wrapper/maven-wrapper.properties`, `application.yml`, `application-crear-usuario.yml` y las migraciones V1 y V2.

## MySQL y configuración

El siguiente SQL de aprovisionamiento corresponde a MySQL 8.4. Para MariaDB de XAMPP usa el esquema y las cuentas ya configurados. Flyway aplica V2 al esquema existente. En una instancia nueva de MySQL 8.4, el servidor genera y muestra las contraseñas de ambas cuentas.

```sql
CREATE DATABASE teqruta_db CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE USER 'teqruta_app'@'127.0.0.1' IDENTIFIED BY RANDOM PASSWORD;
CREATE USER 'teqruta_flyway'@'127.0.0.1' IDENTIFIED BY RANDOM PASSWORD;
GRANT SELECT ON teqruta_db.* TO 'teqruta_app'@'127.0.0.1';
GRANT INSERT, UPDATE ON teqruta_db.* TO 'teqruta_app'@'127.0.0.1';
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, REFERENCES
    ON teqruta_db.* TO 'teqruta_flyway'@'127.0.0.1';
```

La cuenta de aplicación necesita INSERT para aprovisionar usuarios y crear viajes. UPDATE permite modificar viajes y tomar el bloqueo SELECT FOR UPDATE de la cuenta propietaria. Ante un esquema existente, comprueba primero su origen y migraciones. Flyway usa su propio usuario si se configura. Al arrancar el JAR, ejecuta las migraciones pendientes antes de validar el esquema.

| Variable | Valor |
| --- | --- |
| `TEQRUTA_DB_URL` | JDBC a `teqruta_db`. El ejemplo local presupone TLS habilitado en MySQL |
| `TEQRUTA_DB_USERNAME`, `TEQRUTA_DB_PASSWORD` | Cuenta y contraseña de aplicación |
| `TEQRUTA_FLYWAY_USERNAME`, `TEQRUTA_FLYWAY_PASSWORD` | Cuenta y contraseña de migración. Por defecto se usan las credenciales de aplicación |
| `TEQRUTA_JWT_SECRET_BASE64` | Clave aleatoria de al menos 32 bytes codificada en Base64 estándar. El perfil de alta por consola prescinde de esta variable |

Desde PowerShell en la raíz del backend, con el JDK 25 en `JAVA_HOME` y en `PATH`:

```powershell
function Read-TeqRutaSecret([string]$Prompt) {
    $secure = Read-Host $Prompt -AsSecureString
    [System.Net.NetworkCredential]::new('', $secure).Password
}

$env:TEQRUTA_DB_URL = 'jdbc:mysql://127.0.0.1:3306/teqruta_db?sslMode=REQUIRED'
$env:TEQRUTA_DB_USERNAME = 'teqruta_app'
$env:TEQRUTA_DB_PASSWORD = Read-TeqRutaSecret 'Contraseña MySQL de aplicación'
$env:TEQRUTA_FLYWAY_USERNAME = 'teqruta_flyway'
$env:TEQRUTA_FLYWAY_PASSWORD = Read-TeqRutaSecret 'Contraseña MySQL de Flyway'

$jwtKeyBytes = [byte[]]::new(32)
$random = [System.Security.Cryptography.RandomNumberGenerator]::Create()
try {
    $random.GetBytes($jwtKeyBytes)
    $env:TEQRUTA_JWT_SECRET_BASE64 = [Convert]::ToBase64String($jwtKeyBytes)
} finally {
    [Array]::Clear($jwtKeyBytes, 0, $jwtKeyBytes.Length)
    $random.Dispose()
}

.\mvnw.cmd clean package
```

Para conservar sesiones entre reinicios, recupera la misma clave de tu gestor de secretos. Las variables de esta sesión se heredan en los procesos hijos. En un despliegue usa HTTPS entre Android y la API, y valida la identidad del servidor MySQL mediante `sslMode=VERIFY_IDENTITY` y los certificados correspondientes.

## Primer administrador y técnico de pruebas

Desde una consola interactiva, ejecuta dos veces el comando de alta. En la primera ejecución, ingresa un nombre como `admin-inicial` y el rol `ADMIN`. En la segunda, usa `tecnico-prueba` y el rol `TECNICO`. Usa contraseñas distintas, de al menos 14 caracteres y hasta 72 bytes UTF-8. El comando solicita la contraseña y su confirmación sin mostrarlas, guarda solo el hash, rechaza nombres duplicados y cierra el proceso. El perfil inicia sin servidor HTTP.

```powershell
java -jar .\target\teqruta-backend-0.1.0-SNAPSHOT.jar --spring.profiles.active=crear-usuario
java -jar .\target\teqruta-backend-0.1.0-SNAPSHOT.jar --spring.profiles.active=crear-usuario
java -jar .\target\teqruta-backend-0.1.0-SNAPSHOT.jar
```

Puedes cambiar el puerto HTTP con la variable de entorno `SERVER_PORT` (por ejemplo, `$env:SERVER_PORT = '8182'` en PowerShell) o con el argumento `--server.port=8182` después del nombre del JAR. Si defines ambos, prevalece el argumento.

`ADMIN`, `SUPERVISOR` y `FINANZAS` pueden autenticarse. Los endpoints actuales de viajes se reservan a `TECNICO`, siempre para sus propios viajes. El alta administrativa se realiza exclusivamente por consola.

## Contrato HTTP

Login y sincronización de viajes usan `Content-Type: application/json`. La carga de boletas usa `multipart/form-data`. Para viajes y boletas envía `Authorization: Bearer <accessToken>`.

| Método y ruta | Respuesta |
| --- | --- |
| `POST /api/auth/login` | 200 con el JWT y el rol |
| `GET /api/viajes` | 200 con un arreglo de viajes propios, ordenado por `inicioUtc` descendente e `id` ascendente |
| `GET /api/viajes/{id}` | 200 con un viaje propio, 404 si no existe o pertenece a otra cuenta |
| `PUT /api/viajes/{id}` | 200 con el viaje aceptado y su revisión, incluso en la creación o el reenvío idéntico |
| `PUT /api/viajes/{viajeId}/boleta` | 204 con la revisión aceptada en `X-Revision-Local` |
| `GET /api/viajes/{viajeId}/boleta` | 200 con la imagen y su revisión en `X-Revision-Local` |
| `GET /actuator/health` | Público. Devuelve solo el estado general, por ejemplo `{"status":"UP"}` con 200 o `{"status":"DOWN"}` con 503 |

### Login

Solicitud:

```json
{"username":"tecnico-prueba","password":"<contraseña>"}
```

Respuesta:

```json
{"accessToken":"<JWT>","tokenType":"Bearer","expiresIn":900,"rol":"TECNICO"}
```

Spring Security emite y valida JWT con HS256, emisor `teqruta-backend` y expiración de 15 minutos. El sujeto es el ID de la cuenta. Para cada operación sobre viajes se verifica en MySQL que la cuenta siga habilitada y tenga rol `TECNICO`. Las contraseñas usan BCrypt con costo 12.

### Límite de intentos de login

`POST /api/auth/login` aplica dos cupos sobre la misma ventana deslizante, uno por nombre de usuario y otro global por proceso. Todos los intentos admitidos cuentan, con resultado exitoso o fallido y para nombres existentes o desconocidos. El cupo se reserva antes de acceder a la base de datos o ejecutar BCrypt. Las solicitudes que fallan la validación inicial del JSON o de sus campos mantienen su respuesta de validación.

| Variable de entorno | Predeterminado | Significado |
| --- | --- | --- |
| `TEQRUTA_LOGIN_POR_CUENTA` | 5 | Intentos admitidos por nombre de usuario dentro de la ventana |
| `TEQRUTA_LOGIN_GLOBAL` | 30 | Intentos admitidos en todo el proceso dentro de la ventana |
| `TEQRUTA_LOGIN_VENTANA_SEGUNDOS` | 60 | Duración de la ventana deslizante |

Los valores son enteros y deben cumplir `1 <= por cuenta <= global <= 10000` y `1 <= ventana <= 3600`. Si alguno de los cupos está lleno, la API devuelve `429 Too Many Requests`, un cuerpo `application/problem+json`, `Cache-Control: no-store` y `Retry-After` con los segundos hasta que ambos cupos puedan volver a admitir la solicitud, redondeados hacia arriba. El intervalo se calcula con los intentos ya admitidos y otras solicitudes pueden ocupar el cupo mientras se espera. Los rechazos por límite no consumen cupo ni prolongan la espera.

El estado reside en memoria y se reinicia al reiniciar el backend. Se guardan como máximo tantos intentos y nombres de usuario como indique el cupo global. Las entradas vencidas se retiran al llegar una nueva solicitud válida. Las instancias no comparten cupos. El límite controla admisiones por ventana y permite ráfagas hasta agotar el cupo. Un tercero puede agotar temporalmente el cupo de un nombre conocido o el global.

Para el túnel HTTPS temporal con ngrok, el backend aplica los mismos cupos a todas las solicitudes. Spring Boot ignora cabeceras de reenvío mediante `server.forward-headers-strategy: none`. El límite usa el nombre de usuario y el cupo global, sin usar IP ni `X-Forwarded-For`. Este control cubre la autenticación y no limita la recepción o el análisis de solicitudes HTTP.

Las rutas de viajes y boletas requieren JWT de técnico y verificación de propietario. El login y `GET /actuator/health` son las rutas públicas declaradas. Actuator solo expone el estado general de salud, sin componentes ni detalles. La creación de usuarios sigue disponible por consola y el resto de rutas queda denegado.

### PUT y respuesta de viajes

El UUID permanente existente en Room se envía en la ruta, en formato canónico en minúsculas. Ejemplo de un viaje finalizado offline:

```json
{
  "tecnico": "Ana",
  "matricula": "ABCD12",
  "vehiculo": "Empresa",
  "origen": "Santiago",
  "destino": "Providencia",
  "odometroInicio": 100,
  "inicioUtc": 1780000000000,
  "modificadoUtc": 1780003600000,
  "odometroFin": 110,
  "peajes": 50,
  "finUtc": 1780003600000,
  "estado": "FINALIZADO",
  "revisionLocal": 2
}
```

Los campos de texto son obligatorios y admiten hasta 255 caracteres. `vehiculo` admite `Empresa` y `Particular`. Los odómetros y peajes son enteros no negativos de 32 bits. Las fechas y `revisionLocal` son enteros de 64 bits. Las fechas representan milisegundos UTC desde Unix epoch. Se exige `inicioUtc <= modificadoUtc`, y en estado `FINALIZADO` se exige `inicioUtc <= finUtc <= modificadoUtc` y `odometroFin >= odometroInicio`. Los peajes pueden omitirse o enviarse como `null`. Para `EN_CURSO`, envía `odometroFin`, `finUtc` y `peajes` como `null` u omítelos. La revisión local empieza en 1 y puede avanzar con saltos.

El objeto devuelto por PUT y GET tiene exactamente estos campos. GET de la colección devuelve un arreglo de estos objetos o `[]`.

```json
{
  "id": "7eedc77e-5d10-4bbd-8bd4-fdbd66cd8260",
  "tecnico": "Ana",
  "matricula": "ABCD12",
  "vehiculo": "Empresa",
  "origen": "Santiago",
  "destino": "Providencia",
  "odometroInicio": 100,
  "inicioUtc": 1780000000000,
  "modificadoUtc": 1780003600000,
  "odometroFin": 110,
  "distancia": 10,
  "peajes": 50,
  "costoProvisional": 1550,
  "finUtc": 1780003600000,
  "estado": "FINALIZADO",
  "revisionLocal": 2,
  "versionServidor": 0
}
```

La distancia es la diferencia de odómetros. El costo provisional suma peajes a 150 CLP/km para `Empresa` o 300 CLP/km para `Particular`. Los dos campos son enteros de 32 bits y son nulos mientras el viaje está en curso. `versionServidor` es un entero de 64 bits gestionado por JPA. Empieza en cero y aumenta en cada modificación persistida. El propietario se obtiene del JWT. `tecnico` conserva el texto histórico de Android y carece de efecto sobre los permisos.

Una misma revisión y contenido devuelve el objeto ya guardado. Una revisión menor o con contenido distinto devuelve 409. El backend admite un solo viaje en curso por técnico. El técnico, la matrícula, el vehículo, la fecha de inicio y el odómetro inicial quedan fijos tras la primera sincronización. La fecha y el odómetro de cierre quedan fijos una vez finalizado el viaje. Un viaje finalizado puede actualizar origen, destino y peajes, con una fecha de modificación igual o superior. Si la primera revisión recibida ya está finalizada, se guarda directamente. Una transacción con bloqueo por usuario serializa sus escrituras. La clave primaria impide duplicar UUID incluso entre usuarios y JPA protege las actualizaciones con `@Version`.

| Estado | Motivo |
| --- | --- |
| 400 | Cuerpo, UUID, campos de cierre, fechas u operación aritmética inválidos |
| 401 | Credenciales incorrectas o token ausente, inválido o vencido |
| 403 | Rol sin permiso, cuenta inhabilitada o intento de actualizar un viaje ajeno |
| 404 | Viaje inexistente o ajeno al consultarlo |
| 409 | Revisión obsoleta o incompatible, transición inválida, otro viaje en curso o conflicto concurrente |

Los errores de negocio, validación, login y JSON devuelven `application/problem+json`. Ejemplo de un conflicto:

```json
{"type":"about:blank","title":"Conflict","status":409,"detail":"Revisión obsoleta","instance":"/api/viajes/7eedc77e-5d10-4bbd-8bd4-fdbd66cd8260"}
```

Los errores de campos agregan `"campos":["odometroInicio"]` con los nombres inválidos. Para rechazos del filtro de seguridad, usa el código HTTP y, si está presente, el encabezado `WWW-Authenticate`. El filtro no garantiza un cuerpo JSON.

### Carga y descarga de boletas

Usa el UUID canónico en minúsculas de un viaje ya sincronizado. Solo puede acceder el técnico propietario con una cuenta habilitada.

El PUT recibe estas partes en `multipart/form-data`.

| Parte | Valor |
| --- | --- |
| `foto` | Archivo binario JPEG o PNG. El servidor detecta y decodifica el formato a partir de los bytes. El tamaño máximo es 2 MiB (2.097.152 bytes), con un máximo de 4.096 píxeles por lado y 8.000.000 píxeles en total |
| `revisionLocal` | Parte de texto con un entero positivo de 64 bits, en decimal, con 1 a 19 dígitos y sin signo ni espacios |

La solicitud multipart completa admite hasta 2.113.536 bytes. El PUT devuelve `204 No Content` y `X-Revision-Local` con la revisión persistida. La primera carga crea la boleta. Repetir la revisión con los mismos bytes devuelve 204 y conserva la fecha almacenada. Una revisión superior reemplaza la imagen y actualiza la fecha. Una revisión inferior o la misma revisión con otra imagen válida devuelve 409. La revisión de la boleta es independiente de la del viaje.

El GET devuelve `200 OK` con los bytes originales, `Content-Type: image/jpeg` o `image/png`, `Content-Length` en bytes, `X-Revision-Local` y `Cache-Control: no-store`.

| Estado | Motivo |
| --- | --- |
| 400 | UUID no canónico, parte ausente, multipart malformado, revisión inválida o imagen inválida, vacía, no admitida o de dimensiones excesivas |
| 401 | Token ausente, inválido o vencido |
| 403 | Rol sin permiso o cuenta inhabilitada |
| 404 | Viaje inexistente o ajeno en ambos métodos, o boleta todavía ausente al hacer GET |
| 409 | Conflicto de revisión o de persistencia |
| 413 | Se excedió el límite del archivo o de la solicitud multipart |
| 415 | Tipo de contenido de la solicitud incompatible con el PUT |

## Prueba manual de endpoints

Con el servidor iniciado, ejecuta en PowerShell:

```powershell
$base = 'http://localhost:8181'
Invoke-RestMethod "$base/actuator/health"
$cred = Get-Credential -UserName 'tecnico-prueba' -Message 'Credenciales TeqRuta'
$login = @{ username = $cred.UserName; password = $cred.GetNetworkCredential().Password }
$sesion = Invoke-RestMethod "$base/api/auth/login" -Method Post -ContentType 'application/json' -Body ($login | ConvertTo-Json)
Remove-Variable login, cred
$headers = @{ Authorization = "Bearer $($sesion.accessToken)" }

$id = [guid]::NewGuid().ToString()
$ahora = [DateTimeOffset]::UtcNow.ToUnixTimeMilliseconds()
$viaje = @{
    tecnico = 'Ana'; matricula = 'ABCD12'; vehiculo = 'Empresa';
    origen = 'Santiago'; destino = 'Providencia'; odometroInicio = 100;
    inicioUtc = ($ahora - 3600000); modificadoUtc = $ahora;
    odometroFin = 110; peajes = 50; finUtc = $ahora;
    estado = 'FINALIZADO'; revisionLocal = 2
}
$body = $viaje | ConvertTo-Json
Invoke-RestMethod "$base/api/viajes/$id" -Method Put -Headers $headers -ContentType 'application/json' -Body $body
Invoke-RestMethod "$base/api/viajes/$id" -Method Put -Headers $headers -ContentType 'application/json' -Body $body
Invoke-RestMethod "$base/api/viajes/$id" -Headers $headers
Invoke-RestMethod "$base/api/viajes" -Headers $headers
try {
    Invoke-RestMethod "$base/api/viajes"
} catch {
    [int]$_.Exception.Response.StatusCode   # 401
}
```

## Pruebas automatizadas

```powershell
.\mvnw.cmd test
```

Las pruebas unitarias cubren los campos obligatorios y negativos, el cálculo de ambas tarifas, campos nulos, fechas, desbordamiento y validación de firma, emisor y expiración JWT.

`LimiteLoginTest` cubre los cupos por cuenta y global, el vencimiento y redondeo de la espera, la rotación de cuentas, la concurrencia y la validación de la configuración.

Para integración prepara un MySQL local con un esquema desechable llamado `teqruta_test` y una cuenta de pruebas con permisos de migración y CRUD sobre ese esquema. La suite arranca en un puerto aleatorio, ejecuta Flyway y crea usuarios y viajes ficticios. Usa un esquema descartable porque conserva los registros de prueba. Los reportes están en `target/failsafe-reports`.

```powershell
$env:TEQRUTA_TEST_DB_URL = 'jdbc:mysql://127.0.0.1:3306/teqruta_test'
$env:TEQRUTA_TEST_DB_USERNAME = 'teqruta_it'
$env:TEQRUTA_TEST_DB_PASSWORD = Read-TeqRutaSecret 'Contraseña MySQL de integración'
.\mvnw.cmd -Pmysql-it verify
```

La integración verifica salud, login correcto e incorrecto, acceso sin token y con token inválido, permisos por rol, viajes ajenos, UUID inválido, creación finalizada offline, creación y cierre en línea, edición posterior, reenvíos concurrentes sin duplicados, un solo viaje activo y rechazo de revisiones obsoletas o conflictivas.

### Estado de la verificación

- **Confirmado por el usuario antes de la fase 3.3.1:** autenticación JWT, persistencia de viajes en MariaDB y sincronización de viajes con Android.
- **Pendiente de ejecución local:** migración V2 en MariaDB 10.4 de XAMPP y pruebas automatizadas de boletas añadidas a `ViajesMySqlIT`. Cubren carga inicial y reenvío concurrente, reemplazo, revisiones obsoletas y conflictivas, imágenes inválidas y límites, acceso de propietario y descarga con encabezados y bytes exactos. El perfil existente `mysql-it` ejecuta estas pruebas sobre el esquema desechable.

## Integración futura con Retrofit

- Modela solicitud y respuesta por separado. En Kotlin usa `String` para el UUID, `Long` para las fechas y versiones, `Int` para odómetros, distancia, peajes y costo, y tipos anulables para el cierre.
- Declara `@PUT("api/viajes/{id}")` con `@Path("id")` y `@Body`. Conserva el UUID y la revisión de Room al reintentar. Mapea exclusivamente los campos del DTO. Room gestiona localmente `indicadorActivo` y `sincronizacion`.
- Al recibir 200, confirma el UUID y la revisión devueltos. Marca el registro como sincronizado en una operación de Room condicionada a que la revisión actual siga siendo la enviada. Si hubo una edición durante la solicitud, conserva la nueva revisión pendiente.
- Envía el token con un interceptor. Ante 401 renueva la sesión mediante login y conserva los pendientes. Ante 409 compara el viaje oficial con el local. Evita incrementar automáticamente la revisión para sobrescribir un conflicto.
- Trabaja con una cola por cuenta autenticada. Si se cierra un viaje y se abre otro sin conexión, sincroniza primero el cierre para liberar el viaje activo del servidor.

## Límites de esta entrega

Tarifas provisionales, listado sin paginación, JWT de corta duración con reautenticación y sin refresh token, y sin permisos de supervisión, finanzas o administración de viajes.


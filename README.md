# TeqRuta Backend

API monolítica para respaldar los viajes registrados en Android. Usa Java 25, Spring Boot 4.0.10, Maven Wrapper 3.3.4 con Maven 3.9.14 y MySQL 8.4. El JAR sirve en el puerto 8080.

## Estructura

| Ruta | Contenido |
| --- | --- |
| `pom.xml`, `mvnw`, `mvnw.cmd`, `.mvn/wrapper/` | Compilación y empaquetado |
| `src/main/java/cl/teqruta/backend/TeqRutaApplication.java` | Entrada del servidor y del perfil de aprovisionamiento |
| `controller/`, `dto/`, `exception/` | Endpoints, DTO y respuestas de error |
| `service/` | Autenticación, cálculo y sincronización |
| `entity/`, `repository/` | Entidades y acceso a MySQL |
| `security/`, `config/` | JWT, BCrypt, permisos y alta de usuarios por consola |
| `src/main/resources/` | Configuración y migración inicial |
| `src/test/java/cl/teqruta/backend/` | Pruebas unitarias y de integración |

Los starters administrados por Spring Boot incluyen Web MVC, Data JPA, Bean Validation, Security, OAuth2 Resource Server, Flyway, Actuator y Test. Se agregan MySQL Connector/J y `flyway-mysql` en tiempo de ejecución.

La migración [V1__usuarios_y_viajes.sql](src/main/resources/db/migration/V1__usuarios_y_viajes.sql) crea `usuarios` y `viajes`. Los usuarios tienen un nombre único y un hash BCrypt. Los viajes tienen UUID como clave primaria global, propietario mediante clave foránea e índice por usuario y fecha. Hibernate valida el esquema con `ddl-auto=validate`.

### Inventario de archivos Java

- Raíz del paquete: `TeqRutaApplication.java`.
- `controller`: `AuthController.java`, `ViajeController.java`.
- `service`: `AuthService.java`, `ReglasViaje.java`, `ViajeService.java`.
- `repository`: `UsuarioRepository.java`, `ViajeRepository.java`.
- `entity`: `Usuario.java`, `Viaje.java`, `Rol.java`, `EstadoViaje.java`, `Vehiculo.java`.
- `dto`: `LoginSolicitud.java`, `LoginRespuesta.java`, `ViajeSolicitud.java`, `ViajeRespuesta.java`.
- `security`: `Credenciales.java`, `TokensJwt.java`.
- `config`: `CrearUsuario.java`, `JwtConfig.java`, `PasswordsConfig.java`, `SecurityConfig.java`.
- `exception`: `ApiException.java`, `ApiExceptionHandler.java`.
- Pruebas: `config/JwtTest.java`, `service/ReglasViajeTest.java`, `integration/ViajesMySqlIT.java`.

Los demás archivos son `.gitignore`, `README.md`, `pom.xml`, `mvnw`, `mvnw.cmd`, `.mvn/wrapper/maven-wrapper.properties`, `application.yml`, `application-crear-usuario.yml` y la migración V1.

## MySQL y configuración

En una instancia de desarrollo, un operador con permisos puede crear un esquema vacío y dos cuentas locales. Ejecuta este SQL manualmente en el cliente MySQL. El servidor genera y muestra las contraseñas de ambas cuentas.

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

`ADMIN`, `SUPERVISOR` y `FINANZAS` pueden autenticarse. Los endpoints actuales de viajes se reservan a `TECNICO`, siempre para sus propios viajes. El alta administrativa se realiza exclusivamente por consola.

## Contrato HTTP

Todas las solicitudes con cuerpo usan `Content-Type: application/json`. Para viajes envía `Authorization: Bearer <accessToken>`.

| Método y ruta | Respuesta |
| --- | --- |
| `POST /api/auth/login` | 200 con el JWT y el rol |
| `GET /api/viajes` | 200 con un arreglo de viajes propios, ordenado por `inicioUtc` descendente e `id` ascendente |
| `GET /api/viajes/{id}` | 200 con un viaje propio, 404 si no existe o pertenece a otra cuenta |
| `PUT /api/viajes/{id}` | 200 con el viaje aceptado y su revisión, incluso en la creación o el reenvío idéntico |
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

## Prueba manual de endpoints

Con el servidor iniciado, ejecuta en PowerShell:

```powershell
$base = 'http://localhost:8080'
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

Para integración prepara un MySQL local con un esquema desechable llamado `teqruta_test` y una cuenta de pruebas con permisos de migración y CRUD sobre ese esquema. La suite arranca en un puerto aleatorio, ejecuta Flyway y crea usuarios y viajes ficticios. Usa un esquema descartable porque conserva los registros de prueba. Los reportes están en `target/failsafe-reports`.

```powershell
$env:TEQRUTA_TEST_DB_URL = 'jdbc:mysql://127.0.0.1:3306/teqruta_test'
$env:TEQRUTA_TEST_DB_USERNAME = 'teqruta_it'
$env:TEQRUTA_TEST_DB_PASSWORD = Read-TeqRutaSecret 'Contraseña MySQL de integración'
.\mvnw.cmd -Pmysql-it verify
```

La integración verifica salud, login correcto e incorrecto, acceso sin token y con token inválido, permisos por rol, viajes ajenos, UUID inválido, creación finalizada offline, creación y cierre en línea, edición posterior, reenvíos concurrentes sin duplicados, un solo viaje activo y rechazo de revisiones obsoletas o conflictivas.

## Integración futura con Retrofit

- Modela solicitud y respuesta por separado. En Kotlin usa `String` para el UUID, `Long` para las fechas y versiones, `Int` para odómetros, distancia, peajes y costo, y tipos anulables para el cierre.
- Declara `@PUT("api/viajes/{id}")` con `@Path("id")` y `@Body`. Conserva el UUID y la revisión de Room al reintentar. Mapea exclusivamente los campos del DTO. Room gestiona localmente `indicadorActivo` y `sincronizacion`.
- Al recibir 200, confirma el UUID y la revisión devueltos. Marca el registro como sincronizado en una operación de Room condicionada a que la revisión actual siga siendo la enviada. Si hubo una edición durante la solicitud, conserva la nueva revisión pendiente.
- Envía el token con un interceptor. Ante 401 renueva la sesión mediante login y conserva los pendientes. Ante 409 compara el viaje oficial con el local. Evita incrementar automáticamente la revisión para sobrescribir un conflicto.
- Trabaja con una cola por cuenta autenticada. Si se cierra un viaje y se abre otro sin conexión, sincroniza primero el cierre para liberar el viaje activo del servidor.

## Límites de esta entrega

Tarifas provisionales, listado sin paginación, JWT de corta duración con reautenticación y sin refresh token, y sin permisos de supervisión, finanzas o administración de viajes. Antes de exponer el login públicamente, configura limitación de intentos en el perímetro. La verificación de compilación, arranque, migración y pruebas queda pendiente de ejecución local.


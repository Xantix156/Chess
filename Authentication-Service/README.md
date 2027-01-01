# Authentication Service

Servicio independiente de Game Service y Players Service. Contiene el nucleo
del inicio de sesion, los adaptadores SQLite y Argon2id, y el acceso HTTP con
Javalin y Gson.

Ejecutar `software.ulpgc.authentication.Main` crea la base de cuentas y arranca
el servidor en `http://127.0.0.1:7072`. El alta de cuentas, las sesiones y los
tokens se abordaran despues.

## Estructura hexagonal

```text
src/main/java/software/ulpgc/authentication/
  Main.java
  architecture/application/
    Operation.java
    model/
      Username.java
      Identity.java
      Account.java
      AuthenticationError.java
      AuthenticationResult.java
    ports/
      AccountRepository.java
      PasswordVerifier.java
    usecases/
      LoginUseCase.java
  infrastructure/adapters/
    Argon2PasswordVerifier.java
    AuthenticationConfiguration.java
    AuthenticationHttpServer.java
    AuthenticationHttpController.java
    AuthenticationHttpRequest.java
    AuthenticationHttpResponse.java
    AuthenticationJson.java
    persistence/
      SqliteAccountRepository.java
      SqliteDatabase.java
      AccountSql.java
      SqliteAccountSchema.java
src/main/resources/sql/accounts.sql
```

`architecture` solo importa Java estandar y clases del propio nucleo.
Password4j, SQLite JDBC, Javalin y Gson pertenecen exclusivamente a infraestructura. El modulo
no depende de las clases ni de la base de datos de Players Service.

## Nucleo de autenticacion

`Username` recorta los extremos del nombre, admite entre 1 y 50 caracteres
Unicode y rechaza caracteres de control. Conserva mayusculas y acentos.
`Identity` contiene el identificador de cuenta y el nombre de usuario.
`Account` agrupa esa identidad y un hash almacenado; su `toString()` oculta el hash.
El perfil y el elo pertenecen a Players Service. La relacion entre cuenta y
perfil se concretara con registro.

`AccountRepository` define la busqueda de una cuenta por nombre. Sigue siendo
un puerto de lectura; no tiene operaciones para crear cuentas.
`PasswordVerifier` define la comprobacion de una contrasena contra su hash.
Un hash `null` representa una cuenta ausente: el verificador debe rechazarla
y realizar el trabajo de comprobacion equivalente con un hash auxiliar.

`LoginUseCase` recibe los puertos por constructor y realiza este recorrido:

1. Comprueba los campos de entrada y normaliza el nombre de usuario.
2. Busca la cuenta mediante `AccountRepository`.
3. Delega la comprobacion en `PasswordVerifier`, tambien para una cuenta ausente.
4. Devuelve la identidad o un error mediante `AuthenticationResult`.

La contrasena recibida no se recorta ni transforma. Las reglas de alta se
definiran al abordar registro; para login se rechazan valores ausentes o vacios.
El resultado correcto solo contiene `Identity`, sin contrasena ni hash. No crea
una sesion ni acredita peticiones HTTP posteriores.

| Error | Situacion |
| --- | --- |
| `INVALID_INPUT` | Nombre invalido o contrasena ausente o vacia. |
| `INVALID_CREDENTIALS` | Cuenta inexistente o contrasena incorrecta. |

La cuenta ausente y la contrasena incorrecta devuelven el mismo resultado.
Una cuenta ausente nunca se acepta, incluso si una implementacion del puerto
devolviera `true` para un hash ausente.

## Adaptadores

`Argon2PasswordVerifier` implementa `PasswordVerifier` mediante Password4j 1.8.4.
Acepta hashes Argon2id y obtiene sus parametros y salt del valor almacenado
mediante la biblioteca. Para cuentas ausentes comprueba un hash auxiliar generado
una vez por proceso con salt aleatorio y parametros Argon2id de 19456 KiB, dos
iteraciones y paralelismo uno. Ese hash no pertenece a ninguna cuenta ni se
guarda en SQLite. Evita omitir la comprobacion costosa para cuentas ausentes,
sin garantizar tiempos identicos para todos los hashes y condiciones.
Un hash incompatible o danado deja propagar la excepcion de verificacion;
no se intenta comparar como texto plano.

`SqliteAccountRepository` implementa `AccountRepository`. `open(Path)` crea el
directorio y la tabla si faltan. No inspecciona ni migra tablas existentes.
`findByUsername` realiza una consulta preparada y devuelve la cuenta o un
`Optional` vacio. La comparacion distingue mayusculas y acentos.

`SqliteDatabase` abre y cierra las conexiones, configura una espera de bloqueo
de cinco segundos y convierte errores SQL en excepciones de infraestructura.
`AccountSql` contiene la consulta y la conversion de filas al modelo.
`SqliteAccountSchema` carga y aplica el recurso `sql/accounts.sql`.

La tabla `accounts` contiene `id`, `username` y `password_hash`. El identificador
y el nombre son unicos; todos los campos son obligatorios. La base guarda
hashes, nunca debe recibir contrasenas en texto plano. La restriccion SQL
comprueba que el hash no este vacio; la validacion de su formato corresponde
al adaptador de verificacion.

`Main` conecta los adaptadores con `LoginUseCase` y arranca el servidor. Por
defecto usa `db/sqlite/authentication.db`, separada de `db/sqlite/players.db`:

```java
var accounts = SqliteAccountRepository.open(Path.of("db/sqlite/authentication.db"));
var passwords = new Argon2PasswordVerifier();
var login = new LoginUseCase(accounts, passwords);
```

La base se crea vacia al arrancar: todavia no existe una operacion de registro.
No se incluyen cuentas de ejemplo ni credenciales por defecto. Las pruebas
usan bases temporales y no crean ni modifican las bases del proyecto.

## Arranque y configuracion

Desde la raiz, con JDK 25 y Maven:

```shell
mvn -pl Authentication-Service compile exec:exec
```

En IntelliJ, recargar Maven y ejecutar `Main` del paquete
`software.ulpgc.authentication`. La ruta por defecto resuelve a la misma base
al trabajar desde la raiz de Chess o desde el modulo Authentication-Service.
Al cerrar la ejecucion se detiene el servidor mediante un shutdown hook.

| Variable | Valor por defecto |
| --- | --- |
| `AUTHENTICATION_SERVICE_HOST` | `127.0.0.1` |
| `AUTHENTICATION_SERVICE_PORT` | `7072` |
| `AUTHENTICATION_DB_PATH` | `db/sqlite/authentication.db` en la raiz del proyecto |

Una ruta configurada relativa se resuelve respecto al directorio de trabajo.
Para contenedores se podra configurar una ruta absoluta en un volumen y el
host `0.0.0.0`. El despliegue fuera del entorno local necesitara HTTPS.

## API HTTP

`POST /auth/login` y `POST /api/auth/login` aceptan el mismo cuerpo y comparten
el limite de peticiones. Se requiere `Content-Type: application/json`:

```json
{"username":"Ana","password":"contrasena de una cuenta existente"}
```

Si las credenciales de una cuenta existente coinciden, se devuelve HTTP 200:

```json
{"id":"identificador-de-cuenta","username":"Ana"}
```

Los errores del cliente contienen `error` y `message`. Los fallos internos se
propagan hasta Javalin, que aplica su respuesta HTTP 500 predeterminada.
El cuerpo admite un maximo de 8192 bytes y los
campos presentes deben ser texto o `null`; el caso de uso rechaza los campos
obligatorios ausentes, nulos o vacios.

| HTTP | Codigo |
| --- | --- |
| 400 | `INVALID_REQUEST` para JSON mal formado o tipos incorrectos; `INVALID_INPUT` para credenciales incompletas o invalidas. |
| 401 | `INVALID_CREDENTIALS`, igual para cuenta ausente y contrasena incorrecta. |
| 404 | `NOT_FOUND`. |
| 405 | `METHOD_NOT_ALLOWED`, por ejemplo al abrir el login como GET en el navegador. |
| 413 | `REQUEST_TOO_LARGE`. |
| 415 | `UNSUPPORTED_MEDIA_TYPE`. |
| 429 | `TOO_MANY_REQUESTS`, con `Retry-After: 60`. |
| 500 | Respuesta predeterminada de Javalin; no existe un resultado `INTERNAL_ERROR` propio. |

Todas las respuestas llevan `Cache-Control: no-store`. El limitador de Javalin
permite diez peticiones de login por IP en cada ventana de un minuto. Se usa
la direccion de la conexion y se ignoran cabeceras reenviadas para esta cuenta.
El limite es local a la instancia, se reinicia al arrancar y no se comparte
entre contenedores; ante un proxy todos sus clientes compartiran esa direccion.

Ejemplo desde PowerShell con el servidor en ejecucion:

```powershell
Invoke-RestMethod -Method Post -Uri 'http://127.0.0.1:7072/auth/login' `
  -ContentType 'application/json' `
  -Body '{"username":"Ana","password":"contrasena de una cuenta existente"}'
```

Una base recien creada devolvera 401 para cualquier credencial valida en formato.
El login devuelve la identidad comprobada, sin crear una sesion ni un token.

`AuthenticationHttpServer` configura rutas y ciclo de vida; el controlador llama
al caso de uso a traves de `Operation`. `AuthenticationHttpRequest` lee el cuerpo,
`AuthenticationJson` convierte los datos y `AuthenticationHttpResponse` traduce
resultados a respuestas HTTP. `AuthenticationConfiguration` resuelve las variables
de entorno y la ruta de la base de datos.

## Verificacion y siguiente etapa

Desde la raiz, con JDK 25 y Maven:

```shell
mvn -pl Authentication-Service verify
mvn verify
```

En IntelliJ, recargar Maven despues de cambiar las dependencias y ejecutar las
pruebas del modulo. Las pruebas de infraestructura generan hashes con salt
aleatorio mediante Password4j e insertan cuentas solo en bases temporales.
Usan Argon2id con 19456 KiB, dos iteraciones, paralelismo uno y salida de 32 bytes;
tambien comprueban un hash con otros parametros para verificar su lectura.

Se comprueban contrasenas correctas e incorrectas, Unicode y espacios, salts
distintos, consultas con caracteres SQL, unicidad, reapertura de la base,
fallos de consultas, archivos corruptos y login con los adaptadores reales.
Las pruebas HTTP verifican ambos prefijos, respuestas, limites, errores y
ausencia de credenciales en las respuestas; arrancan servidores en puertos
efimeros y los cierran al terminar. Tambien se comprueba la configuracion desde
la raiz y desde el modulo, y las opciones de entorno.

Las siguientes etapas seran la gestion de sesiones y la integracion con registro,
que necesitara generacion de hashes y alta de cuentas.

Referencias:
[Javalin](https://javalin.io/documentation),
[Argon2 en Password4j](https://github.com/Password4j/password4j/wiki/Argon2),
[almacenamiento de contrasenas de OWASP](https://cheatsheetseries.owasp.org/cheatsheets/Password_Storage_Cheat_Sheet.html)
y [respuestas de autenticacion de OWASP](https://cheatsheetseries.owasp.org/cheatsheets/Authentication_Cheat_Sheet.html#authentication-responses).

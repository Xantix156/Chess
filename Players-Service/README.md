# Players Service

Modulo de perfiles y cuentas de jugadores: modelo, puertos, casos de
uso y adaptadores HTTP y SQLite. Permite la creacion, consulta y cambio de nombre
del perfil, conservando su ID y fecha de creacion. Se compila como modulo del
proyecto Maven Chess con JDK 25. Integra registro y login en este mismo servicio.

El `Main` independiente usa SQLite en `db/sqlite/players.db` y escucha por
defecto en el puerto 7071. Game Service sirve el tablero en el puerto 7070.

## Arquitectura hexagonal

```text
src/main/java/software/ulpgc/players/
  Main.java
  architecture/application/
    domain/
      DuplicatePlayerNameException.java
    model/
      Player.java
      PlayerName.java
      PlayerError.java
      PlayerResult.java
    ports/
      PlayerRepository.java
      PlayerIdGenerator.java
    usecases/
      CreatePlayerUseCase.java
      GetPlayerUseCase.java
      FindPlayerByNameUseCase.java
      UpdatePlayerUseCase.java
  infrastructure/adapters/
    UuidPlayerIdGenerator.java
    PlayerHttpServer.java
    PlayerHttpController.java
    PlayerHttpRequest.java
    PlayerHttpResponse.java
    PlayerJson.java
    persistence/
      SqlitePlayerRepository.java
      SqliteDatabase.java
      SqlitePlayerSchema.java
      PlayerSql.java
```

El nucleo solo utiliza Java estandar. `Player` es inmutable y contiene ID,
nombre visible, fecha de creacion y elo. `PlayerName` recorta los extremos del nombre,
limita su longitud a entre 1 y 50 caracteres Unicode y rechaza caracteres de
control. Los nombres no pueden repetirse. Se comparan exactamente, distinguiendo
mayusculas y acentos: `Ana` y `ana` son nombres distintos; ` Ana ` y `Ana` son
el mismo nombre tras recortarlos. La consulta utiliza la misma comparacion.

Al crear un perfil se asigna siempre elo 1000. El constructor de `Player` y
`withElo` rechazan valores negativos, y cambiar el nombre conserva la puntuacion.
La puntuacion se actualiza al procesar el resultado de un encuentro. El PUT de
perfil sigue cambiando solamente el nombre; no permite elegir un elo arbitrario.

Los controladores reciben directamente los casos de uso por constructor.
Estos usan puertos inyectados; los de perfiles devuelven `PlayerResult` con
un perfil o `PlayerError`. No conocen HTTP, Gson
ni SQLite. `PlayerRepository` define guardado, consulta por ID o nombre y
actualizacion; `PlayerIdGenerator` permite sustituir UUID en las pruebas.

Javalin, Gson, las rutas, los DTO y los codigos HTTP pertenecen a infraestructura.
`PlayerHttpServer` recibe los casos de uso por constructor, de modo que puede
verificarse con SQLite o con un doble. Los dobles de
repositorio estan exclusivamente en `src/test` y no se incluyen en el JAR.

`RegisterPlayerUseCase` valida `Username` y `NewPassword`, genera los IDs,
solicita el hash al puerto `PasswordHasher` y llama una unica vez a
`RegistrationRepository.register(account, player)`. Este puerto garantiza
que cuenta y perfil se creen juntos. `LoginUseCase` utiliza los puertos
`AccountRepository` y `PasswordVerifier`.

Las implementaciones SQLite y Password4j estan en infraestructura. Las clases
de registro no utilizan HTTP entre servicios ni una segunda base de datos.
El servicio no gestiona correos, sesiones ni tokens.

## Ejecucion y configuracion

Desde la raiz del proyecto:

```shell
mvn -pl Players-Service compile exec:exec
```

En IntelliJ, recargar Maven y ejecutar `software.ulpgc.players.Main` del modulo
Players Service. Puede ejecutarse a la vez que el `Main` de Game Service.
Detenerlo con Stop o Ctrl+C libera su puerto.

| Variable | Predeterminado | Funcion |
| --- | --- | --- |
| `PLAYERS_SERVICE_HOST` | `127.0.0.1` | Direccion de escucha. |
| `PLAYERS_SERVICE_PORT` | `7071` | Puerto de la API. |
| `PLAYERS_DB_PATH` | `db/sqlite/players.db` | Archivo SQLite; admite una ruta absoluta o relativa. |
| `PLAYERS_LEGACY_AUTHENTICATION_DB_PATH` | `authentication.db` junto a la base unificada | Origen de la migracion si existe. |
| `PLAYERS_CORS_ORIGINS` | Origenes HTTP de `127.0.0.1` y `localhost`, puertos 7070 y 5173 | Origenes del frontend, separados por comas. |

La ruta predeterminada funciona ejecutando desde la raiz o desde Players-Service.
Una ruta relativa configurada explicitamente se interpreta desde el directorio
de ejecucion. La raiz HTTP no sirve una interfaz; el tablero sigue en Game Service.

## Persistencia SQLite

El esquema reproducible se encuentra en [schema.sql](../db/sqlite/schema.sql)
y se incorpora como recurso al JAR. Al arrancar se crea la tabla si no existe.
Un esquema incompatible se rechaza sin reemplazar ni borrar sus registros.
La tabla usa UUID como `id TEXT`, `name TEXT UNIQUE`, `date TEXT` para la fecha
ISO de creacion y `elo INTEGER NOT NULL DEFAULT 1000` con una restriccion de
entero no negativo. La respuesta HTTP llama `createdAt` a la columna `date`.

`SqlitePlayerRepository` implementa el puerto y delega las sentencias y el mapeo
en `PlayerSql`. Las consultas usan parametros JDBC. `SqliteDatabase` abre y
cierra conexiones, convierte errores y ejecuta las actualizaciones en
transacciones IMMEDIATE con rollback ante fallos. La restriccion UNIQUE resuelve
tambien las altas concurrentes del mismo nombre; no se hace un reemplazo de
filas existentes para resolver duplicados.

Los datos sobreviven al reinicio. El archivo `.db`, sus auxiliares y las copias
de seguridad locales estan excluidos de Git; se versiona el esquema SQL.
La tabla vacia inicial del proyecto se adapto al esquema del servicio,
conservando una copia local `players.db.before-sqlite-integration.bak`.

Para Docker puede montarse toda la carpeta de la base como volumen y configurar
`PLAYERS_DB_PATH` con su ruta dentro del contenedor, junto con
`PLAYERS_SERVICE_HOST=0.0.0.0`. SQLite no requiere un contenedor servidor de
base de datos. No se han incorporado todavia Dockerfile ni Compose.

Referencias: [SQLite JDBC](https://github.com/xerial/sqlite-jdbc),
[restricciones de tablas](https://www.sqlite.org/lang_createtable.html) y
[transacciones](https://www.sqlite.org/lang_transaction.html).

## Contrato HTTP

Los adaptadores registran las rutas siguientes con y sin el prefijo `/api`.
Los cuerpos de POST y PUT requieren `application/json`.

| Metodo | Ruta | Resultado |
| --- | --- | --- |
| POST | `/players` | Crea un perfil y devuelve `201 Created`. |
| GET | `/players/{id}` | Devuelve el perfil con `200 OK`. |
| GET | `/players?name=Ana` | Consulta por nombre exacto con `200 OK`; devuelve 404 si no existe. |
| PUT | `/players/{id}` | Cambia el nombre y devuelve el perfil con `200 OK`. |

POST y PUT reciben:

```json
{"name":"Ana"}
```

Respuesta de perfil en POST, GET y PUT:

```json
{
  "id": "f3fa51df-48b4-4f34-814b-968387cbd6d3",
  "name": "Ana",
  "createdAt": "2026-10-27T10:00:00Z",
  "elo": 1000
}
```

POST incluye `Location: /players/{id}` o `/api/players/{id}`. PUT no crea un perfil
ausente y repetirlo con el mismo nombre conserva el ID y la fecha de creacion.
Los campos adicionales del cuerpo no cambian la identidad ni el elo del perfil.
El nombre de la consulta se codifica como parametro de URL. Un nombre ausente
o invalido produce 400; un nombre ya ocupado al crear o renombrar produce 409.

| HTTP | Error | Significado |
| --- | --- | --- |
| 400 | `INVALID_NAME` | Nombre ausente, vacio, demasiado largo o con caracteres de control. |
| 400 | `INVALID_REQUEST` | JSON invalido, cuerpo distinto de un objeto o `name` de otro tipo. |
| 404 | `PLAYER_NOT_FOUND` | Perfil inexistente. |
| 409 | `NAME_ALREADY_EXISTS` | Ya existe otro jugador con ese nombre. |
| 415 | `UNSUPPORTED_MEDIA_TYPE` | El cuerpo no indica `application/json`. |
| 500 | `INTERNAL_ERROR` | Fallo del repositorio o de ejecucion. |

## Registro, login y base unificada

Las tablas `players` y `accounts` comparten `players.db`. El esquema de cuentas
esta en `src/main/resources/sql/accounts.sql` e incluye `id`, `username`,
`password_hash` y `player_id`. Este ultimo es unico, obligatorio y referencia
`players(id)`. Las conexiones del servicio activan las claves foraneas.

`SqliteRegistrationRepository` inserta ambas filas en una transaccion. Si falla
la insercion de la cuenta, deshace tambien el perfil. El elo inicial es 1000.
Renombrar el perfil conserva el enlace por ID y no cambia el nombre de login.

| Metodo | Ruta | Resultado |
| --- | --- | --- |
| POST | `/api/accounts/register` | 201: cuenta y perfil creados. |
| POST | `/api/accounts/login` | 200: credenciales correctas. |
| GET | `/api/accounts/{id}/player` | 200: perfil asociado a la cuenta; 404 si no existe. |

Estas rutas admiten el alias sin `/api`. Se mantienen en el mismo puerto los
alias `/auth/login`, `/auth/accounts` y `/registrations`, con y sin `/api`.
Ya no existen servidores separados de autenticacion y registro.

Los dos cuerpos tienen la forma `{"username":"Ana","password":"Una frase de prueba"}`.
El registro exige 12 a 128 caracteres Unicode y rechaza contrasenas en blanco.
El login admite contrasenas antiguas mas cortas. El hash Argon2id y su
verificacion utilizan Password4j; las contrasenas no se recortan.
Las respuestas correctas contienen solo `id` y `username`, sin hash ni elo.

La consulta del perfil devuelve el formato de `PlayerJson`, igual que
`GET /players/{id}`. `GetAccountPlayerUseCase` usa el puerto
`AccountPlayerRepository`; `SqliteAccountPlayerRepository` consulta el enlace
`accounts.player_id`, que se conserva al renombrar el perfil. El frontend usa
ese ID para buscar rival. Durante la partida muestra el nombre y elo de ambos
perfiles, sin almacenar la contrasena.

## Puntuacion de los encuentros

`AwardRatingUseCase` usa `RatingRepository` y la regla de dominio `RatingPolicy`.
Si el ganador tiene menos elo que el perdedor, gana 100 puntos y el perdedor
pierde 100. Con mas elo o con la misma puntuacion, el cambio es de 50 puntos.
La puntuacion del perdedor se limita a cero. Las tablas no modifican el elo.

Matches Service envia `POST /rating-results` o `/api/rating-results` con
`matchId`, `winnerId` y `loserId`. El cuerpo no elige la cantidad de puntos.
Una respuesta correcta contiene esos identificadores y `points`.
Los datos invalidos devuelven 400, un jugador inexistente 404 y un resultado
distinto para un encuentro ya puntuado 409.

`SqliteRatingRepository` lee ambos perfiles, aplica la regla y guarda las dos
puntuaciones y el registro en `rating_awards` en una transaccion SQLite
`IMMEDIATE`. Su clave primaria es `match_id`: repetir el resultado devuelve
la asignacion original sin volver a modificar los perfiles, incluso tras
reiniciar o recibir peticiones simultaneas. El esquema adicional se crea
automaticamente al arrancar el Main; no sustituye los jugadores existentes.

El registro devuelve 400 por datos invalidos, 409 por un nombre ocupado y 429
al superar el limite. El login devuelve 400 por datos invalidos y 401 por
credenciales incorrectas. Ambos admiten 10 intentos por IP y minuto; los alias
comparten contador, con contadores separados para registro y login.
Los cuerpos se limitan a 8192 bytes y requieren `application/json`.

Al arrancar, `PlayersDatabase` puede importar la antigua `authentication.db`.
Antes de cambiar la base, `DatabaseBackup` crea instantaneas consistentes con
`VACUUM INTO` y sufijo `.before-merge`; no sobrescribe copias anteriores.
`LegacyAccountsMigration` lee la base antigua en modo de solo lectura y copia
los IDs, nombres y hashes sin generar contrasenas ni volver a calcular hashes.
`LegacyAccountImporter` vincula cada cuenta a su perfil por nombre durante
esta migracion; los enlaces posteriores se mantienen por `player_id`.
Los perfiles existentes conservan ID, fecha y elo. Si falta uno, se crea con
1000. Un conflicto de cuentas deshace la importacion y no sobrescribe registros.
Repetir la importacion conserva los mismos perfiles y cuentas.

La base antigua puede archivarse tras verificar la migracion; solo `players.db`
se utiliza para las nuevas operaciones. El frontend se conecta directamente
al puerto 7071 y Game Service conserva la gestion de partidas en 7070.
Para cambiar la direccion publica de cuentas, usar el meta `players-service-url`
de `Frontend/index.html` y ajustar `PLAYERS_CORS_ORIGINS` en Players Service.

## Verificacion

Desde la raiz del proyecto:

```shell
mvn -pl Players-Service verify
mvn verify
```

En IntelliJ, recargar el proyecto Maven y ejecutar las pruebas del modulo
`Players-Service`. Los tests HTTP arrancan Javalin en puertos asignados por el
sistema y lo detienen al finalizar.

Las pruebas comprueban nombres Unicode, validacion, inmutabilidad, operaciones
con puertos inyectados, errores de aplicacion, aislamiento de perfiles, ambas
variantes de rutas y respuestas HTTP 400, 404, 409, 415 y 500. Las pruebas SQLite
usan bases temporales y comprueban reinicios, nombres con caracteres especiales,
altas concurrentes, actualizaciones de elo concurrentes y restricciones SQL.
No modifican la base de datos del proyecto. Tambien verifican login, hashes,
registro atomico, rollback, importacion de cuentas antiguas, conservacion del
elo, vinculacion por identificador, concurrencia de registros y CORS.

Con Players Service en marcha, crear y consultar desde PowerShell:

```powershell
$body = @{ name = "Ana" } | ConvertTo-Json
Invoke-RestMethod -Method Post -Uri "http://127.0.0.1:7071/players" -ContentType "application/json" -Body $body
Invoke-RestMethod -Uri "http://127.0.0.1:7071/players?name=Ana"
```

Repetir el POST devuelve 409; reiniciar el servicio y repetir el GET recupera
el mismo perfil con su puntuacion.

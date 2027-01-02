# Matches Service

Servicio de encuentros de ajedrez. Relaciona una partida de Game Service
con dos perfiles de Players Service, indicando quien juega con blancas y quien
con negras. Game Service conserva el tablero, las reglas y el historial.

Incluye el nucleo, los adaptadores HTTP y SQLite y un `Main` independiente.
La busqueda de rival consulta Players Service y crea la partida en Game Service.

## Estructura hexagonal

```text
src/main/java/software/ulpgc/matches/
  Main.java
  architecture/application/
    model/
      Match.java
      MatchPlayers.java
      MatchError.java
      MatchResult.java
    domain/
      DuplicateMatchGameException.java
    ports/
      MatchRepository.java
      MatchIdGenerator.java
    usecases/
      CreateMatchUseCase.java
      GetMatchUseCase.java
  infrastructure/adapters/
    MatchesConfiguration.java
    UuidMatchIdGenerator.java
    MatchHttpServer.java
    MatchHttpController.java
    MatchHttpRequest.java
    MatchHttpResponse.java
    MatchJson.java
    persistence/
      SqliteDatabase.java
      SqliteMatchSchema.java
      SqliteMatchRepository.java
      MatchSql.java
```

El nucleo solo utiliza Java estandar. Los casos de uso son clases concretas con
un metodo `execute`, que reciben los puertos por constructor. El modulo no
depende de clases Java de Players Service ni de Game Service. JUnit se utiliza
exclusivamente en las pruebas.

## Modelo

`Match` es un record inmutable con:

| Campo | Significado |
| --- | --- |
| `id` | Identificador propio del encuentro. |
| `gameId` | Identificador de la partida en Game Service. |
| `players` | Los dos participantes y sus colores, mediante `MatchPlayers`. |
| `createdAt` | Fecha de creacion del encuentro. |

`MatchPlayers` contiene `whitePlayerId` y `blackPlayerId`. Son identificadores
de perfiles de Players Service (`players.id`), distintos de los identificadores
de cuentas (`accounts.id`). Ambos son obligatorios y deben ser diferentes.
En la creacion directa los colores quedan establecidos por la entrada del caso
de uso. En la busqueda, quien lleva mas tiempo esperando recibe blancas.

Los identificadores se conservan exactamente como se reciben. La creacion
directa valida que esten presentes y que los participantes sean distintos.
La busqueda comprueba ademas que exista el perfil mediante su API. El nucleo
no consulta las bases de datos de los demas servicios.

## Puertos y casos de uso

`MatchRepository` define el guardado y la consulta por ID del encuentro.
Su contrato de guardado requiere rechazar una partida ya vinculada a otro
encuentro mediante `DuplicateMatchGameException`. El adaptador SQLite garantiza
esa unicidad con una restriccion `UNIQUE` en `game_id`, incluso entre peticiones
simultaneas. `UuidMatchIdGenerator` implementa `MatchIdGenerator` con UUID.

`CreateMatchUseCase` recibe un `Input(gameId, whitePlayerId, blackPlayerId)`.
Valida los datos antes de generar el ID o guardar, construye el encuentro y
lo entrega al repositorio. El caso de uso no crea una partida remota todavia:
recibe el identificador de Game Service como entrada.

`GetMatchUseCase` recibe el ID propio del encuentro y consulta el repositorio.
Un ID ausente o desconocido produce `MATCH_NOT_FOUND`.

Ambos devuelven `MatchResult`, con el encuentro o un `MatchError`:

| Error | Significado |
| --- | --- |
| `INVALID_INPUT` | Faltan datos o los dos participantes son el mismo jugador. |
| `MATCH_NOT_FOUND` | No existe un encuentro con ese identificador. |
| `GAME_ALREADY_MATCHED` | La partida ya esta asociada a un encuentro. |

Los fallos internos de almacenamiento o generacion de identificadores se
propagan. Los resultados del nucleo no contienen codigos HTTP.

## Ejecucion y configuracion

Desde la raiz del proyecto:

```shell
mvn -pl Matches-Service compile exec:exec
```

En IntelliJ, recargar Maven y ejecutar `software.ulpgc.matches.Main`.
El servicio escucha por defecto en `http://127.0.0.1:7072` y crea
`db/sqlite/matches.db` si falta. Game y Players siguen utilizando sus propios
puertos y almacenamiento. La raiz HTTP no sirve una interfaz; los endpoints
de este servicio son `/matches` y `/api/matches`.

| Variable | Predeterminado | Funcion |
| --- | --- | --- |
| `MATCHES_SERVICE_HOST` | `127.0.0.1` | Direccion de escucha. |
| `MATCHES_SERVICE_PORT` | `7072` | Puerto HTTP. |
| `MATCHES_DB_PATH` | `db/sqlite/matches.db` | Archivo SQLite. |
| `GAME_SERVICE_URL` | `http://127.0.0.1:7070` | API de partidas consultada por el servidor. |
| `PLAYERS_SERVICE_URL` | `http://127.0.0.1:7071` | API de perfiles consultada por el servidor. |
| `MATCHES_CORS_ORIGINS` | Origenes de `127.0.0.1` y `localhost`, puertos 7070 y 5173 | Origenes del frontend, separados por comas. |

La ruta predeterminada funciona desde la raiz y desde el directorio del modulo.
Una ruta relativa configurada explicitamente se interpreta desde el directorio
de ejecucion. `Main` conecta repositorio, generador y casos de uso y registra
el cierre del servidor al detener el proceso.

## Persistencia SQLite

`src/main/resources/sql/matches.sql` define la tabla `matches`, con `id`,
`game_id`, `white_player_id`, `black_player_id` y `created_at`. Los IDs son texto
y la fecha se conserva en formato ISO. La clave primaria identifica el encuentro;
`game_id` es unico y los participantes deben ser distintos y no estar vacios.

`SqliteMatchRepository` implementa `MatchRepository`. Delega las consultas y el
mapeo de filas en `MatchSql`, y utiliza `SqliteDatabase` para abrir y cerrar las
conexiones. Cada insercion es una unica sentencia SQLite y no sobrescribe filas.
La duplicacion de `game_id` se traduce a `DuplicateMatchGameException`; una
colision del ID propio permanece como fallo interno.

El esquema se crea con `CREATE TABLE IF NOT EXISTS`. Los identificadores de
Game y Players se guardan como referencias; este servicio no abre sus bases.

## Contrato HTTP

| Metodo | Ruta | Resultado |
| --- | --- | --- |
| POST | `/matches` | 201: crea un encuentro y devuelve `Location`. |
| GET | `/matches/{id}` | 200: consulta por el ID propio del encuentro. |

Ambas rutas admiten el prefijo `/api`.

Cuerpo de creacion:

```json
{
  "gameId": "game-1",
  "whitePlayerId": "player-1",
  "blackPlayerId": "player-2"
}
```

Respuesta de creacion y consulta:

```json
{
  "id": "91b9441e-e10e-43bc-b7bc-828466c8b7ee",
  "gameId": "game-1",
  "players": {
    "whitePlayerId": "player-1",
    "blackPlayerId": "player-2"
  },
  "createdAt": "2027-01-02T00:00:00Z"
}
```

| HTTP | Error | Significado |
| --- | --- | --- |
| 400 | `INVALID_INPUT` | Faltan IDs, estan vacios o los jugadores son el mismo. |
| 400 | `INVALID_REQUEST` | JSON mal formado o identificadores de tipo incorrecto. |
| 404 | `MATCH_NOT_FOUND` | El encuentro solicitado no existe. |
| 404 | `NOT_FOUND` | La ruta no existe. |
| 405 | `METHOD_NOT_ALLOWED` | Metodo no admitido para la ruta. |
| 409 | `GAME_ALREADY_MATCHED` | La partida ya pertenece a un encuentro. |
| 413 | `REQUEST_TOO_LARGE` | El cuerpo supera 8192 bytes. |
| 415 | `UNSUPPORTED_MEDIA_TYPE` | Se requiere `application/json`. |

Los errores del cliente contienen `error` y `message`; las respuestas incluyen
`Cache-Control: no-store`. Los fallos internos se propagan a Javalin con estado
500, sin convertirlos en un error de entrada o duplicacion.

Con el servidor arrancado, se puede probar desde PowerShell:

```powershell
$body = @{ gameId = "game-1"; whitePlayerId = "player-1"; blackPlayerId = "player-2" } | ConvertTo-Json
$match = Invoke-RestMethod -Method Post -Uri "http://127.0.0.1:7072/matches" -ContentType "application/json" -Body $body
Invoke-RestMethod -Uri ("http://127.0.0.1:7072/matches/" + $match.id)
```

Repetir el POST con la misma partida devuelve 409. Tras reiniciar el servicio,
el GET conserva el encuentro con los mismos participantes y fecha.

## Busqueda de rival

`FindMatchUseCase` depende de `MatchmakingQueue`, `PlayerDirectory`,
`GameCreator`, `MatchIdGenerator` y `Clock`. Los adaptadores HTTP consultan
Players y crean una partida con la posicion inicial en Game. El nucleo sigue
sin depender de Javalin, Gson, SQLite ni clases de otros servicios.

| Metodo | Ruta | Resultado |
| --- | --- | --- |
| POST | `/matchmaking/search` | 202: esperando; 200: encuentro asignado. |
| DELETE | `/matchmaking/{requestId}` | 204: busqueda eliminada o ausente; 200: encuentro ya asignado. |

Tambien admiten `/api`. El POST recibe
`{"requestId":"identificador-de-busqueda","playerId":"id-del-perfil"}`.
El navegador genera un UUID y repite la misma peticion cada 1,5 segundos:

```json
{
  "requestId": "identificador-de-busqueda",
  "playerId": "id-del-perfil",
  "status": "WAITING",
  "expiresAt": "2027-01-02T00:00:30Z"
}
```

Al encontrar rival, `status` pasa a `MATCHED` y se incluye `match`, con el mismo
formato de la consulta de encuentros. Ambos jugadores reciben el mismo ID de
encuentro y partida. Repetir una peticion ya resuelta devuelve esa asignacion.
Si se cancela despues del emparejamiento, el DELETE devuelve el encuentro
para que la interfaz lo abra, en lugar de comunicar una cancelacion falsa.

`SqliteMatchmakingQueue` guarda las solicitudes en `match_searches` y reutiliza
la busqueda pendiente del mismo jugador para evitar que se empareje consigo
mismo. Las solicitudes pendientes caducan a los 30 segundos sin renovacion;
las asignaciones se conservan durante 24 horas para recuperar respuestas
perdidas. Los encuentros de `matches` permanecen guardados.

La seleccion del rival y la escritura de ambas asignaciones se realizan en
una transaccion SQLite `IMMEDIATE`. La llamada a Game tiene tiempo limite y
se realiza dentro de ella. Si la llamada falla, se revierte la cola. Esta
transaccion no abarca la base de datos de Game: un fallo despues de crear la
partida remota puede dejar una partida sin encuentro asociado.

Errores de busqueda: 400 para datos invalidos, 404 para un perfil inexistente,
409 si el identificador de solicitud pertenece a otro jugador y 502 si Game
o Players no responde correctamente. Las rutas permiten CORS para los origenes
configurados. Todavia no hay sesiones ni autorizacion de participantes en las APIs.

## Participantes y final de partida

| Metodo | Ruta | Resultado |
| --- | --- | --- |
| GET | `/matches/{id}/players` | Nombres y elo actuales, agrupados en `white` y `black`. |
| POST | `/matches/{id}/result` | Estado final y cambio de puntuacion, si hay ganador. |

Ambas rutas admiten `/api`. `GetMatchParticipantsUseCase` consulta los perfiles
por sus identificadores mediante `PlayerProfiles`; `HttpPlayerProfiles` usa la
API de Players, conservando el servicio propietario de los datos.

`CompleteMatchUseCase` consulta Game mediante `GameOutcomeReader`. El navegador
no decide el ganador ni la cantidad de puntos. Mientras la partida continua,
devuelve `finished: false`; en ahogado devuelve `finished: true` sin puntuacion.
En mate o rendicion obtiene ganador y perdedor a partir del color y de los participantes
del encuentro, y solicita el cambio a Players mediante `RatingGateway`.

Players calcula los 100 o 50 puntos y garantiza una unica aplicacion por ID de
encuentro en su propia base de datos. Asi se pueden reintentar peticiones si
ambas ventanas notifican el mate o se pierde una respuesta. Los fallos de los
servicios remotos producen 502 y permiten reintentar. No hay una transaccion
distribuida entre servicios.

## Rendicion y ofertas de tablas

`POST /matches/{id}/actions` (tambien con `/api`) recibe `playerId` y `action`.
Las acciones son `RESIGN`, `OFFER_DRAW`, `ACCEPT_DRAW` y `DECLINE_DRAW`.
`ApplyMatchActionUseCase` comprueba que el ID corresponda a un participante y
obtiene su color del encuentro; el cliente no elige el color del comando remoto.
`HttpGameActionGateway` llama a `POST /games/{gameId}/actions` con ese color.

Game aplica la accion y persiste el resultado u oferta en el PGN. Solo el rival
puede responder a una oferta pendiente. Una respuesta jugada la rechaza
implicitamente. La rendicion da la victoria al rival; las tablas acordadas
terminan sin ganador. Al rendirse o aceptar tablas, Matches procesa tambien
el resultado para actualizar el elo cuando corresponda.

Una accion correcta devuelve 200 con `accepted: true`. Datos invalidos: 400;
ID ajeno a los participantes: 403; encuentro ausente: 404; partida terminada,
oferta propia o inexistente: 409. Los fallos de servicios remotos siguen
devolviendo 502 y se pueden recuperar consultando el estado de la partida.
La comprobacion usa el ID recibido; las sesiones de usuario siguen pendientes.

## Verificacion

Desde la raiz del proyecto:

```shell
mvn -pl Matches-Service verify
mvn verify
```

Las pruebas comprueban participantes distintos, colores, referencias a partidas,
creacion y consulta, rechazo de datos invalidos antes de llamar a los puertos,
unicidad de la partida e inexistencia de sobrescrituras. Tambien verifican que
los fallos internos no se conviertan en errores de entrada.

Los tests de infraestructura utilizan SQLite real en directorios temporales.
Comprueban persistencia tras reiniciar, restricciones SQL, creaciones concurrentes,
ambos prefijos HTTP, lectura de JSON y estados de error. Los servidores de prueba
usan puertos asignados por el sistema y se detienen al finalizar.

La busqueda se prueba con SQLite real y APIs HTTP simuladas de Game y Players:
asignacion compartida, reintentos, concurrencia, cancelacion, caducidad,
recuperacion tras reiniciar y fallos de servicios remotos.

El doble de repositorio esta en `src/test` para las pruebas del nucleo. Las
pruebas no modifican las bases de datos del proyecto.

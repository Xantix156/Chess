# is2-chess

Proyecto de Ingeniería de Software 2: un sistema para conectar a dos jugadores,
jugar al ajedrez desde el navegador y consultar las partidas registradas. El
frontend se comunica por HTTP con tres servicios Java independientes: Game,
Players y Matches.

Este es el README único del proyecto. Su organización sigue el apartado 3.2
del guion: ejecución, dependencias, arquitectura, contratos, modelo de datos,
emparejamiento, aportaciones propias, capturas, verificación y límites.

## 1. Dependencias y ejecución

### Requisitos

| Componente | Versión o uso |
| --- | --- |
| JDK | 25, definido en el `pom.xml` raíz. |
| Maven | 3.x, o el Maven integrado de IntelliJ IDEA. |
| Navegador | Navegador moderno con módulos JavaScript, Fetch y soporte de `dialog`. |
| Javalin / Gson | 7.2.4 / 2.15.0, para HTTP y JSON en infraestructura. |
| SQLite JDBC | 3.54.1.0, para Players y Matches. No requiere instalar un servidor de base de datos. |
| Password4j | 1.8.4, para almacenar y comprobar hashes Argon2id. |
| JUnit | 5.11.4, únicamente para las pruebas Java. |
| Node.js | 20 o posterior, opcional para pruebas del frontend o su servidor de desarrollo. |

Maven descarga las dependencias declaradas en los `pom.xml`. El frontend usa
HTML, CSS y JavaScript sin frameworks ni dependencias npm.

### Compilar y arrancar

Todos los comandos se ejecutan desde la raíz, donde está el `pom.xml` que
agrega los tres módulos:

```shell
mvn compile
```

Arrancar cada servicio en una terminal distinta:

```shell
mvn -pl Players-Service compile exec:exec
```

```shell
mvn -pl Game-Service compile exec:exec
```

```shell
mvn -pl Matches-Service compile exec:exec
```

| Servicio | Clase ejecutable | Dirección predeterminada |
| --- | --- | --- |
| Game | `software.ulpgc.chess.Main` | `http://127.0.0.1:7070` |
| Players | `software.ulpgc.players.Main` | `http://127.0.0.1:7071` |
| Matches | `software.ulpgc.matches.Main` | `http://127.0.0.1:7072` |

Abrir **[http://127.0.0.1:7070/](http://127.0.0.1:7070/)** para usar la interfaz.
Game sirve también los recursos de `Frontend`, incorporados por Maven al
classpath. No hace falta arrancar Node. Players y Matches exponen APIs; su
raíz no es una página del tablero.

En IntelliJ, abrir el `pom.xml` raíz como proyecto Maven, elegir JDK 25,
recargar Maven y ejecutar los tres `Main` con el directorio de trabajo en la
raíz del proyecto. Si `mvn` no se reconoce en la terminal, instalar Maven y
añadirlo al PATH o utilizar la ventana Maven del IDE. Detener cada proceso con
Stop o `Ctrl+C` antes de volver a arrancarlo en el mismo puerto.

Para desarrollar el frontend en un proceso independiente, mantener los tres
servicios en marcha y ejecutar opcionalmente:

```shell
node Frontend/server.mjs
```

En ese caso, abrir `http://127.0.0.1:5173/`. Este servidor sirve los archivos
directamente y reenvía `/api/games` a Game; cuentas y encuentros se consultan
mediante sus respectivas APIs.

## 2. Arquitectura de sistemas

```mermaid
flowchart LR
    F["Frontend: HTML, CSS y JavaScript"] -->|"HTTP JSON: partidas e historial"| G["Game Service :7070"]
    F -->|"HTTP JSON: registro, login y perfil"| P["Players Service :7071"]
    F -->|"HTTP JSON: búsqueda, encuentro y acciones"| M["Matches Service :7072"]
    M -->|"Crear partida, consultar resultado y aplicar acciones"| G
    M -->|"Consultar jugadores y actualizar elo"| P
    G --> PGN["Archivos PGN: data/games"]
    P --> PDB["SQLite: players.db"]
    M --> MDB["SQLite: matches.db"]
```

Game es propietario del tablero, las reglas, los movimientos y el resultado.
Players mantiene cuentas, perfiles y puntuaciones. Matches relaciona una
partida con dos perfiles y coordina el emparejamiento y la puntuación final.
Los servicios se comunican mediante sus APIs; no abren las bases de datos de
los demás ni dependen de sus clases Java. El navegador no accede al almacenamiento.

Los encuentros se actualizan consultando Game cada 1,5 segundos. No hay
WebSocket. Aunque Game distribuya los archivos estáticos, la UI y su lógica
permanecen en `Frontend` y utilizan contratos HTTP para acceder al backend.

## 3. Estructura y arquitectura hexagonal

```text
Frontend/                 Interfaz, modelos, casos de uso y adaptadores HTTP
Game-Service/             Reglas y persistencia de partidas en PGN
Players-Service/          Cuentas, perfiles y elo en SQLite
Matches-Service/          Encuentros y cola de búsqueda en SQLite
db/sqlite/schema.sql      Esquema reproducible de perfiles
docs/images/              Capturas de la aplicación
pom.xml                   Módulos, JDK y versiones compartidas
```

### Backend

Cada servicio organiza su núcleo en `architecture.application`, con los
paquetes `model`, `domain`, `ports` y `usecases`. Las implementaciones técnicas
están en `infrastructure.adapters`. El núcleo utiliza Java estándar; Javalin,
Gson, JDBC y Password4j pertenecen a infraestructura. Cada `Main` compone los
adaptadores e inyecta los puertos en los casos de uso.

| Servicio | Clases y responsabilidades principales |
| --- | --- |
| Game | `Board`, `State`, `Position`, `Game` y `GameEvent` modelan la partida. `MoveRules` delega en las reglas de cada pieza, `KingSafety`, `CastlingMove` y `EnPassantMove`. `GameAgreementRules` controla rendiciones y ofertas de tablas. |
| Players | `Player`, `PlayerName`, `Account` y `Identity` separan perfil y cuenta. `RegisterPlayerUseCase`, `LoginUseCase` y los casos de uso de perfiles gestionan sus operaciones. `RatingPolicy` calcula la puntuación y `AwardRatingUseCase` la aplica. |
| Matches | `Match`, `MatchPlayers` y `MatchSearch` modelan el encuentro y su búsqueda. `FindMatchUseCase`, `CancelMatchSearchUseCase`, `CompleteMatchUseCase` y `ApplyMatchActionUseCase` coordinan sus flujos. |

Los puertos de salida incluyen `GameRepository`, `GameStore`, `GameSerializer`,
`PlayerRepository`, `AccountRepository`, `RegistrationRepository`,
`PasswordHasher`, `PasswordVerifier`, `RatingRepository` y `MatchmakingQueue`.
La comunicación entre servicios usa puertos como `GameCreator`,
`GameOutcomeReader`, `PlayerProfiles`, `RatingGateway` y `GameActionGateway`.

Los controladores HTTP son adaptadores de entrada. `StoredGameRepository`,
`FileGameStore`, los lectores y escritores PGN, los repositorios `Sqlite*` y
los adaptadores `Http*` implementan las salidas. Las reglas no conocen JSON,
códigos HTTP, archivos ni conexiones. Los casos de uso constituyen las
operaciones de entrada al núcleo y reciben sus dependencias por constructor.

### Frontend

| Capa | Implementación concreta |
| --- | --- |
| Modelo y lógica local | `position.js`, `fen.js`, `GameReplay` y `selectSquare`. |
| Casos de uso | `GameUseCases`, `AccountUseCases`, `MatchmakingUseCases`, `MatchSearchLoop` y `MatchArchiveUseCases`. |
| Puertos de servicio | `GameService`, `AccountService`, `MatchmakingService` y `MatchArchiveService`. |
| Adaptadores de comunicación | `HttpGameService`, `HttpAccountService`, `HttpMatchmakingService` y `HttpMatchArchiveService`. |
| Adaptadores de UI | `GameView`, `BoardView`, `GameInteraction`, `AccountDialog`, `MatchmakingController`, `MatchSession`, `MatchActions`, `MatchArchivePanel` y `ArchivedGameDialog`. |

La UI delega las operaciones de red en los casos de uso y los puertos. Los
adaptadores HTTP construyen las peticiones. `GameReplay` permite recorrer el
historial localmente sin enviar jugadas ni modificar la partida guardada.

Un adaptador puede sustituirse por un doble sin cambiar el caso de uso:

```javascript
import { GameUseCases } from './Frontend/src/architecture/application/usecases/GameUseCases.js';
import { initialPosition } from './Frontend/src/architecture/application/model/position.js';

const service = { get: async id => ({ id, position: initialPosition() }) };
const games = new GameUseCases(service);
const result = await games.load('partida-de-prueba');
```

Las pruebas del frontend utilizan esta inyección. En Java, los repositorios
dobles están en `src/test`, y las pruebas de infraestructura utilizan SQLite,
carpetas y puertos temporales.

## 4. Modelo de datos y persistencia

| Concepto | Datos y almacenamiento |
| --- | --- |
| Cuenta | `Identity`: ID y nombre de acceso. `Account` añade el hash de contraseña. Tabla `accounts`, vinculada al perfil mediante `player_id`. |
| Jugador | `Player`: ID, nombre visible, fecha de creación y elo. Tabla `players`; nombre único, elo inicial 1000 y mínimo 0. |
| Encuentro o sala compartida | `Match`: ID propio, `gameId`, IDs de blancas y negras y fecha de creación. Tabla `matches`; una partida solo pertenece a un encuentro. |
| Búsqueda | `MatchSearch`: identificador de solicitud, jugador, caducidad y encuentro asignado. Tabla `match_searches`. |
| Partida | `Game`: ID, posición inicial, fecha, historial, resolución explícita y oferta de tablas pendiente. Archivos PGN. |
| Posición y movimiento | `Position` agrupa `Board` y `State`; `Move` indica origen, destino y promoción opcional. `GameEvent` guarda la jugada, posición resultante y fecha. |
| Resultado puntuado | Tabla `rating_awards`: encuentro, ganador, perdedor y puntos. Evita aplicar el mismo resultado dos veces. |
| Archivo de encuentros | Tabla `match_archive` en `matches.db`: nombres y elo al registrar el encuentro, su resultado y referencia al `Match`. La fecha de búsqueda es la de inicio del encuentro. |

El ID de cuenta, el del perfil, el del encuentro y el de partida son distintos.
Renombrar un perfil conserva sus relaciones por ID y no cambia su nombre de
acceso. Registro de cuenta y perfil se realiza en una única transacción.

El estado de ajedrez incluye turno, derechos de enroque, casilla de captura al
paso y contadores. El FEN describe posiciones; el PGN conserva partidas y
movimientos en notación SAN. JSON se usa en los contratos HTTP.

Por defecto, Game escribe en `data/games/<prefijo>/<id>.pgn`. Guarda las
cabeceras PGN, resultado, posición inicial cuando no es la habitual y fechas
necesarias para reconstruir el historial. Las etiquetas opcionales `Ending`
y `DrawOfferedBy` conservan rendiciones, tablas acordadas y ofertas pendientes.
Los archivos anteriores a estas etiquetas siguen siendo legibles.

Players crea `db/sqlite/players.db`, con `players`, `accounts` y `rating_awards`.
Matches crea `db/sqlite/matches.db`, con `matches` y `match_searches`. Los esquemas
se crean automáticamente; se versionan los SQL, no las bases con datos.

Las actualizaciones de jugadas se serializan dentro del repositorio. La cola
de encuentros y las actualizaciones de ambos perfiles y su puntuación usan
transacciones SQLite. No hay una transacción distribuida entre los tres servicios.

## 5. Mecanismo para conectar jugadores

Se utiliza emparejamiento, una de las variantes admitidas por el guion. El
encuentro `Match` representa la sala compartida; no hay una entidad adicional
`Room` ni una pantalla independiente para crear salas por código.

1. Crear dos cuentas desde la interfaz e iniciar sesión en dos ventanas con usuarios distintos.
2. Pulsar **Buscar partida** en ambas. La búsqueda puede cancelarse mientras se espera.
3. Matches comprueba los perfiles y empareja a dos jugadores distintos. Quien esperaba primero recibe blancas; el segundo, negras.
4. Matches solicita a Game una partida inicial y guarda el encuentro con ambos perfiles y su `gameId`.
5. Ambos navegadores reciben el mismo encuentro. El tablero del jugador con negras aparece girado.
6. Cada participante mueve su color desde la UI. Los cambios del rival se recuperan mediante consultas periódicas.
7. El enlace `/?game=<gameId>&match=<matchId>` permite recuperar la partida. Al recargar hay que volver a iniciar sesión para recuperar el papel de participante.

Las solicitudes pendientes caducan tras 30 segundos sin renovarse. Las
asignaciones se conservan 24 horas para recuperar respuestas perdidas; los
encuentros permanecen guardados. Repetir una solicitud resuelta devuelve su
asignación. Una cancelación posterior al emparejamiento devuelve el encuentro.

El panel izquierdo permite buscar encuentros finalizados por el nombre parcial
de cualquiera de los jugadores, por su fecha de inicio (UTC) o combinando ambos
filtros. La búsqueda ignora mayúsculas y tildes y devuelve diez entradas por
página. Los nombres se conservan al archivar el encuentro.

`ArchiveMatchUseCase` registra el resultado al completar una partida.
`SearchMatchArchiveUseCase` usa el puerto `MatchArchive`, implementado por
`SqliteMatchArchive`. También comprueba encuentros antiguos todavía no archivados
mediante las APIs de Game y Players, sin volver a aplicar puntuaciones. Si algún
servicio no está disponible, se muestran los registros ya guardados con un aviso.

Al abrir un resultado, `ArchivedGameDialog` carga la partida y su historial a
través de `GameUseCases`. Reutiliza `GameReplay` y `BoardView` en una ventana de
solo lectura: empieza en la posición inicial y permite avanzar, retroceder,
ir al final o elegir una jugada. La partida del tablero principal se conserva.

## 6. Contrato de comunicación

Las rutas siguientes usan el prefijo `/api`; también existen sin ese prefijo.
Los cuerpos JSON requieren `Content-Type: application/json`. Los identificadores
se devuelven como texto y deben codificarse al incorporarlos a una URL.

### Game Service, puerto 7070

| Método y ruta | Entrada o respuesta principal |
| --- | --- |
| `POST /api/games` | Recibe `fen`; devuelve 201 con `id` y cabecera `Location`. |
| `GET /api/games/{id}` | Devuelve `id`, `position`, `outcome` y `drawOffer`. |
| `POST /api/games/{id}/moves` | Recibe `from`, `to` y `promotion` opcional; devuelve la partida actualizada. |
| `GET /api/games/{id}/moves?from=e2` | Devuelve `from` y `destinations`, sin modificar la partida. |
| `POST /api/games/{id}/moves/check` | Recibe la jugada; devuelve `legal` y `error`, sin guardarla. |
| `GET /api/games/{id}/history` | Devuelve `id`, `createdAt`, `initialFen` y `events` con índice, movimiento, FEN resultante y fecha. |
| `POST /api/games/{id}/actions` | Recibe `actor` (`White` o `Black`) y `action`; devuelve la partida actualizada. Se utiliza desde Matches. |

Ejemplos de cuerpos de creación y movimiento, respectivamente:

```json
{"fen":"rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"}
```

```json
{"from":"e2","to":"e4"}
```

`position.board` relaciona casillas con piezas como `WhitePawn`;
`position.state` contiene turno, permisos de enroque, casilla al paso y contadores.
`outcome` contiene `status`, `winner` y `checkedKing`. Sus estados son
`IN_PROGRESS`, `CHECK`, `CHECKMATE`, `STALEMATE`, `UNPLAYABLE`, `RESIGNED` y
`DRAW_AGREED`. `drawOffer` es el color que ofrece tablas o `null`.

La promoción admite `Queen`, `Rook`, `Bishop` o `Knight`; si se omite al coronar,
se usa dama. Enroque y captura al paso se solicitan como un movimiento normal
del rey o peón. No hay PUT para reemplazar posiciones ni editor FEN en la UI.

### Players Service, puerto 7071

| Método y ruta | Entrada o respuesta principal |
| --- | --- |
| `POST /api/accounts/register` | `username` y `password`; devuelve 201 con `id` de cuenta y `username`. |
| `POST /api/accounts/login` | Mismos campos; devuelve 200 con la identidad o 401. |
| `GET /api/accounts/{id}/player` | Devuelve el perfil asociado a la cuenta. |
| `POST /api/players` | Recibe `name`; crea un perfil sin cuenta. |
| `GET /api/players/{id}` | Devuelve `id`, `name`, `createdAt` y `elo`. |
| `GET /api/players?name=Ana` | Consulta por nombre exacto. |
| `PUT /api/players/{id}` | Recibe `name`; conserva identidad, fecha y elo. |
| `POST /api/rating-results` | Matches envía `matchId`, `winnerId` y `loserId`; devuelve esos campos y `points`. |

Los nombres se recortan en los extremos y distinguen mayúsculas y acentos.
Las nuevas contraseñas deben tener entre 12 y 128 caracteres Unicode. El
login comprueba las credenciales; todavía no crea una sesión persistente.
Tras iniciar sesión, la tarjeta «Tu cuenta» muestra el elo del perfil junto
al nombre y lo actualiza al procesar el resultado de una partida.

### Matches Service, puerto 7072

| Método y ruta | Entrada o respuesta principal |
| --- | --- |
| `POST /api/matchmaking/search` | `requestId` y `playerId`; devuelve 202 en espera o 200 con encuentro. |
| `DELETE /api/matchmaking/{requestId}` | Devuelve 204 al cancelar; 200 con el encuentro si ya estaba asignado. |
| `POST /api/matches` | Creación directa con `gameId`, `whitePlayerId` y `blackPlayerId`; devuelve 201. |
| `GET /api/matches/{id}` | Devuelve `id`, `gameId`, `players` y `createdAt`. |
| `GET /api/matches/finished?name=Ana&date=2027-01-02&page=1` | Busca partidas finalizadas; los filtros son opcionales y se combinan. Devuelve `matches`, `total`, `page`, `pageSize` e `incomplete`. |
| `GET /api/matches/{id}/players` | Devuelve perfiles actuales en `white` y `black`. |
| `POST /api/matches/{id}/result` | Consulta el resultado real en Game y devuelve `finished` y, si procede, `rating`. |
| `POST /api/matches/{id}/actions` | Recibe `playerId` y `action`; devuelve 200 con `accepted: true`. |

Búsqueda:

```json
{"requestId":"solicitud-1","playerId":"perfil-1"}
```

La respuesta incluye `requestId`, `playerId`, `expiresAt` y `status`
(`WAITING` o `MATCHED`). Si hay asignación, incluye `match`, cuyos `players`
contienen `whitePlayerId` y `blackPlayerId`.

Acción de un participante:

```json
{"playerId":"perfil-1","action":"OFFER_DRAW"}
```

Las acciones son `RESIGN`, `OFFER_DRAW`, `ACCEPT_DRAW` y `DECLINE_DRAW`.
Matches obtiene el color a partir del encuentro. Solo el rival puede responder
a una oferta; jugar una respuesta la retira. Rendirse da la victoria al rival.
El resultado se comprueba en Game y el cambio de elo se calcula en Players.

En la búsqueda de finalizadas, cada entrada incluye `id`, `gameId`, `createdAt`,
los perfiles `white` y `black` y `result` (`1-0`, `0-1` o `½-½`). Una fecha o
página inválida devuelve 400 `INVALID_FILTER`. `incomplete: true` indica que
no se pudieron comprobar algunos encuentros pendientes de archivarse.

### Errores

Los errores de las APIs contienen `error` y `message`, por ejemplo:

```json
{"error":"GAME_NOT_FOUND","message":"La partida no existe"}
```

| HTTP | Ejemplos y tratamiento |
| --- | --- |
| 400 | Datos incompletos, JSON inválido, coordenadas o movimiento no permitido. |
| 401 | Credenciales incorrectas. |
| 403 | El ID enviado para una acción no pertenece al encuentro. |
| 404 | Partida, perfil o encuentro inexistente. |
| 409 | Nombre ocupado, turno incorrecto, partida terminada u oferta de tablas no disponible. |
| 415 | Tipo de contenido distinto de JSON en operaciones que lo requieren. |
| 429 | Límite de intentos de registro o login. |
| 500 / 502 | Fallo interno o servicio remoto no disponible. La UI muestra el error y permite consultar o reintentar. |

Un movimiento rechazado no cambia la partida. Comprobar una jugada mediante
`/moves/check` devuelve 200 con `legal: false` para una jugada no permitida;
partida inexistente o datos mal formados mantienen su error HTTP.

## 7. Configuración

| Variable | Valor predeterminado o función |
| --- | --- |
| `GAME_SERVICE_HOST`, `PLAYERS_SERVICE_HOST`, `MATCHES_SERVICE_HOST` | `127.0.0.1`. |
| `GAME_SERVICE_PORT` | `7070`. |
| `PLAYERS_SERVICE_PORT` | `7071`. |
| `MATCHES_SERVICE_PORT` | `7072`. |
| `GAME_STORAGE` | `files`; `memory` selecciona almacenamiento no persistente para Game. |
| `GAME_DATA_DIR` | `data/games`, relativo al directorio de trabajo. |
| `PLAYERS_DB_PATH` | `db/sqlite/players.db`. |
| `MATCHES_DB_PATH` | `db/sqlite/matches.db`. |
| `GAME_SERVICE_URL` | `http://127.0.0.1:7070`, utilizado por Matches. |
| `PLAYERS_SERVICE_URL` | `http://127.0.0.1:7071`, utilizado por Matches. |
| `PLAYERS_CORS_ORIGINS`, `MATCHES_CORS_ORIGINS` | Orígenes de `127.0.0.1` y `localhost`, puertos 7070 y 5173, separados por comas. |
| `PLAYERS_LEGACY_AUTHENTICATION_DB_PATH` | `authentication.db` junto a `players.db`; importación opcional de cuentas antiguas si existe. |
| `FRONTEND_HOST`, `FRONTEND_PORT`, `GAME_API_URL` | Servidor Node opcional: `127.0.0.1`, `5173` y `http://127.0.0.1:7070`. |

Para cambiar direcciones públicas de cuentas y encuentros, configurar los meta
`players-service-url` y `matches-service-url` de `Frontend/index.html` con las
bases completas, por ejemplo `http://localhost:7071/api/accounts` y
`http://localhost:7072/api`. Por defecto usan el host de la página y esos puertos.
Actualizar también CORS y las URLs entre servicios si cambian los puertos.

Los esquemas están en [schema.sql](db/sqlite/schema.sql),
[SQL de Players](Players-Service/src/main/resources/sql) y
[SQL de Matches](Matches-Service/src/main/resources/sql). La migración opcional
de cuentas antiguas crea copias `.before-merge` y conserva sus identificadores
y hashes; las nuevas operaciones usan únicamente `players.db`.

No se incluyen archivos `.db`, credenciales, PGN personales ni resultados de
compilación en Git. Docker está previsto, pero todavía no hay Dockerfile ni Compose.

## 8. Reglas y aportaciones propias

Se validan movimientos de las seis piezas, obstáculos, capturas, turnos y
seguridad del rey, incluyendo clavadas y prohibición de capturar al rey.
También se implementan ambos enroques, captura al paso, promoción a cuatro
piezas, jaque, mate y ahogado. Los movimientos se realizan mediante dos clics
o arrastre; las casillas de destino posibles se muestran como pistas.

Como aportación propia, la revisión del historial permite estudiar posiciones
anteriores mediante dos flechas sin alterar la partida real. Se apoya en el
registro PGN y en `GameReplay`, separando reproducción y ejecución de jugadas.
Esto mejora la trazabilidad y permite entender cómo se alcanzó una posición.

Se añaden emparejamiento persistente, ofertas de tablas, rendición y elo
visible por participante. El elo inicial es 1000: ganar contra un rival con
mayor elo suma 100 puntos; contra menor o igual elo, 50. El perdedor pierde esa
cantidad con mínimo 0. Las tablas no cambian la puntuación. `rating_awards`
garantiza una aplicación por encuentro, incluso tras reintentos o reinicios.

## 9. Capturas obligatorias

Capturas reales con dos cuentas ficticias. Corresponden al mismo encuentro,
conservado en PGN y relacionado con sus participantes en SQLite.

**Encuentro compartido:** ambos perfiles están asignados y el segundo jugador
ve el tablero desde negras. El mensaje confirma la unión por emparejamiento.

![Encuentro compartido por dos jugadores](docs/images/encuentro.jpg)

**Tablero funcionando:** posición después de `e2-e4`, `e7-e5` y `g1-f3`.

![Tablero con tres movimientos registrados](docs/images/tablero.jpg)

**Historial registrado:** revisión de la posición 2 de 3. Las flechas no
modifican la partida guardada y hay que regresar a la posición actual para jugar.

![Consulta del historial de la partida](docs/images/historial.jpg)

**Archivo de partidas finalizadas:** filtros a la izquierda y encuentros con
resultado y fecha. El visor se abre aparte y conserva la partida principal.

![Buscador de partidas finalizadas en el panel izquierdo](docs/images/archivo.jpg)

## 10. Verificación reproducible

Pruebas Java de todo el proyecto:

```shell
mvn verify
```

Para continuar comprobando los demás módulos si alguno falla:

```shell
mvn -fae verify
```

Pruebas del frontend:

```shell
cd Frontend
node --test
```

Última comprobación de esta documentación:

| Módulo | Resultado |
| --- | --- |
| Game | 158 pruebas, sin fallos. |
| Matches | 55 pruebas, sin fallos. |
| Players | 114 pruebas; 112 pasan y 2 fallan. |
| Frontend | 67 pruebas, sin fallos. |

Los dos fallos pendientes son
`LoginUseCaseTest.credentialsAreNotIncludedWhenPrintingTheInput` y
`RegisterPlayerUseCaseTest.passwordBoundsCountUnicodeCharactersAndCredentialsAreRedacted`.
Esperan que `Input.toString()` oculte la contraseña, pero los records actuales
no sobrescriben ese método. La suite general no está completamente superada;
esta discrepancia debe resolverse antes de entregar.

Las pruebas cubren reglas y movimientos especiales, errores HTTP, persistencia
PGN y SQLite, reinicios, concurrencia, búsqueda y cancelación, puntuación única,
rendición y ofertas de tablas. Utilizan dobles de puertos y datos temporales;
no modifican las bases de datos del proyecto.

Comprobación manual:

1. Arrancar los tres servicios y abrir dos ventanas con cuentas diferentes.
2. Buscar partida desde ambas y comprobar que comparten enlace y participantes.
3. Jugar `e2-e4`, `e7-e5` y `g1-f3`; comprobar la actualización en el rival.
4. Recorrer el historial, volver al último movimiento y continuar.
5. Probar una petición inválida: `POST /api/games/{id}/moves` con `{"from":"e2","to":"e5"}` desde la posición inicial devuelve 400 y conserva el tablero.
6. Ofrecer tablas y rechazarlas; repetir y aceptarlas. Comprobar el final sin cambio de elo.
7. En otro encuentro, cancelar la confirmación de rendición y después confirmarla. Comprobar ganador, elo y bloqueo de jugadas.
8. Reiniciar los servicios con almacenamiento persistente y abrir el enlace copiado: se conservan posición, historial y resultado; iniciar sesión otra vez para recuperar el papel de participante.
9. Buscar partidas finalizadas por nombre, fecha y ambos; limpiar filtros y comprobar un resultado vacío. Abrir una partida y recorrerla desde la posición inicial hasta la última jugada sin modificar el tablero principal.

La comunicación de dos navegadores, los movimientos y la revisión utilizados
para las capturas se han comprobado con los servicios reales. Las pruebas
Java verifican además la reconstrucción de repositorios y servidores sobre
los mismos archivos temporales.

## 11. Límites y preparación de la entrega

- El acceso comprueba credenciales, pero no hay sesiones ni tokens persistentes. La limitación por color en la UI y la comprobación de IDs de participantes no equivalen a autenticar cada petición del backend.
- No hay reloj, inteligencia artificial, chat ni detección de tablas por repetición, material insuficiente o regla de movimientos.
- La desconexión de la UI produce mensajes de error; una búsqueda abandonada caduca. No existe derrota automática por desconexión durante una partida.
- La búsqueda se bloquea en la interfaz mientras se juega, pero no existe todavía una restricción global de un encuentro activo por jugador entre varias pestañas.
- No hay importación general de PGN ni editor de posiciones. El FEN de creación tiene validación limitada.
- El archivo busca encuentros registrados en Matches. Los PGN sin encuentro asociado no se incluyen; la fecha del filtro corresponde al inicio del encuentro en UTC.
- El PGN conserva el ID de partida y sus jugadas; los participantes se recuperan mediante Matches y Players. Los nombres de las cabeceras PGN no se rellenan con los perfiles.
- Si Game crea una partida y después falla la transacción de Matches, puede quedar una partida sin encuentro asociado. No hay compensación distribuida.
- Antes de entregar: resolver los dos fallos de pruebas, verificar la ejecución desde una copia limpia y publicar la versión final en la rama principal de un repositorio público llamado `chess-software`, como exige el guion. No se ha comprobado aquí la configuración pública del repositorio remoto.

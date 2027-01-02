# Chess

Proyecto de salas de ajedrez organizado por servicios Maven. El proyecto raiz
agrega los modulos y centraliza la version de Java y de las dependencias.
Actualmente contiene los modulos `Game-Service`, `Players-Service` y `Matches-Service`.
El codigo de los servicios retirados se conserva en `legacy-services`, fuera
del reactor Maven y de la ejecucion habitual.
El frontend mantiene su codigo independiente en `Frontend`, con HTML, CSS y
modulos JavaScript, sin frameworks ni dependencias npm. Al ejecutar el `Main` de Game Service,
Javalin sirve la interfaz y la API en el mismo puerto.

## Players Service

`Players-Service` contiene el modelo, los puertos, los casos de uso y los
adaptadores HTTP y SQLite para registrar usuarios, iniciar sesion y crear,
consultar o cambiar el nombre visible de los perfiles. No depende de Game Service.

Ejecutar `software.ulpgc.players.Main` desde IntelliJ o, desde la raiz,
`mvn -pl Players-Service compile exec:exec`. Escucha por defecto en el puerto
7071 y utiliza `db/sqlite/players.db`. El tablero sigue en el puerto 7070.

El perfil contiene `id`, `name`, `createdAt` y `elo`. El elo inicial es 1000 y
no admite valores negativos. Los nombres son unicos; `GET /players?name=Ana`
consulta un perfil por su nombre. El registro y el login estan integrados en
este servicio; las sesiones y los tokens siguen pendientes.

El [README de Players Service](Players-Service/README.md) documenta la
arquitectura, el esquema SQL, la configuracion, los endpoints y las pruebas reproducibles.

## Registro y login

Players Service recibe `POST /api/accounts/register` y `POST /api/accounts/login`
en el puerto 7071. Ambos aceptan JSON con `username` y `password` y devuelven
solo `id` y `username`. El registro devuelve 201 y crea cuenta y perfil con elo
1000 dentro de una misma transaccion; el login devuelve 200 o 401. Las
contrasenas nuevas tienen entre 12 y 128 caracteres Unicode.

Una unica base activa, `db/sqlite/players.db`, contiene `accounts` y `players`,
relacionadas mediante `accounts.player_id`. Password4j conserva el hashing y la
verificacion Argon2id, dentro de infraestructura. El nucleo solo utiliza Java.

Al arrancar, si existe la antigua `authentication.db` junto a `players.db`,
`PlayersDatabase` crea copias SQLite consistentes con sufijo `.before-merge`
y migra las cuentas conservando ID y hash. Los perfiles existentes con el mismo
nombre conservan ID, fecha y elo. Las cuentas sin perfil reciben uno nuevo.
La importacion es transaccional y repetible; un conflicto detiene la migracion
sin sobrescribir las cuentas. El archivo antiguo no se utiliza para registrar
ni autenticar y puede archivarse tras verificar la migracion.

## Matches Service

`Matches-Service` contiene el servicio de encuentros: modelo, puertos,
casos de uso de creacion y consulta y adaptadores HTTP y SQLite. Un encuentro relaciona el ID de una
partida de Game Service con dos perfiles distintos de Players Service y
establece quien juega con blancas y negras.

El nucleo solo depende de Java estandar. Los casos de uso reciben directamente
`MatchRepository` y `MatchIdGenerator`, sin `Operation`. Ejecutar
`software.ulpgc.matches.Main` o `mvn -pl Matches-Service compile exec:exec`
arranca en `127.0.0.1:7072` y crea `db/sqlite/matches.db`. `POST /matches`
crea un encuentro y `GET /matches/{id}` lo consulta; ambos admiten `/api`.
SQLite evita que una partida pertenezca a dos encuentros. Configuracion:
`MATCHES_SERVICE_HOST`, `MATCHES_SERVICE_PORT` y `MATCHES_DB_PATH`.
Se verifica con `mvn -pl Matches-Service verify`. La busqueda de rival usa la
API de Players para comprobar el perfil y la de Game para crear la partida.
La cola se guarda en SQLite; dos jugadores reciben el mismo encuentro y partida.
`POST /api/matchmaking/search` busca o consulta una asignacion y
`DELETE /api/matchmaking/{requestId}` cancela una busqueda pendiente.

El [README de Matches Service](Matches-Service/README.md) explica el modelo,
los contratos de los puertos, las validaciones y las pruebas.

## Estructura de Game Service

```text
Game-Service/
  pom.xml
  src/main/java/software/ulpgc/chess/
    Main.java
    architecture/
      application/
        Operation.java
        model/
          Board.java
          Color.java
          File.java
          Game.java
          GameEvent.java
          Observer.java
          GameError.java
          GameResult.java
          GameStatus.java
          GameOutcome.java
          GameOutcomeResult.java
          LegalMovesResult.java
          Move.java
          Piece.java
          Position.java
          Promotion.java
          Rank.java
          Square.java
          State.java
        ports/
          BoardDeserializer.java
          StateDeserializer.java
          PositionDeserializer.java
          GameRepository.java
          GameIdGenerator.java
          GameStore.java
          GameSerializer.java
          GameDeserializer.java
        domain/
          MoveRules.java
          MoveValidator.java
          InvalidMoveException.java
          PieceMovements.java
          KingSafety.java
          GameOutcomeEvaluator.java
          CastlingMove.java
          EnPassantMove.java
          MoveStateTransition.java
          Squares.java
          rules/
            PieceMovementRule.java
            MovementPath.java
            piecemoves/
              PawnMovementRule.java
              RookMovementRule.java
              KnightMovementRule.java
              BishopMovementRule.java
              QueenMovementRule.java
              KingMovementRule.java
        usecases/
          CreateGameUseCase.java
          GetGameUseCase.java
          GetLegalMovesUseCase.java
          EvaluateGameUseCase.java
          MakeMoveUseCase.java
          CheckMoveUseCase.java
    infrastructure/
      adapters/
        FenBoardDeserializer.java
        FenPositionDeserializer.java
        FenPositionSerializer.java
        FenStateDeserializer.java
        InMemoryGameRepository.java
        UuidGameIdGenerator.java
        GameJson.java
        GameJsonView.java
        GameHttpController.java
        GameHttpRequest.java
        GameHttpResponse.java
        GameHttpServer.java
        JavalinContextInput.java
        persistence/
          GamePersistence.java
          GameFiles.java
          FileGameStore.java
          AtomicGameFile.java
          StoredGameRepository.java
          pgn/
            PgnGameSerializer.java
            PgnGameDeserializer.java
            SanNotation.java
            SanMoveParser.java
            SanDisambiguation.java
            PgnSquares.java
            PgnTags.java
            PgnDocument.java
            PgnTokens.java
            PgnMoveText.java
            PgnMoveMetadata.java
            PgnHistoryReader.java
            PgnResult.java
            PgnLines.java
```

- `architecture.application.model`: datos y estado de ajedrez. `Board` contiene
  las piezas y `State` las condiciones de juego. `Position` agrupa ambos y
  `Game` conserva ID, fecha de creacion, posicion inicial e historial inmutable
  de `GameEvent`. `position()` obtiene la ultima posicion y `moves()` las
  jugadas. Implementa `Iterable<Position>` para recorrer la posicion inicial y
  cada posicion posterior a una jugada aceptada.
- `architecture.application.ports`: contratos para interactuar con el nucleo.
- `architecture.application.domain`: `MoveRules` coordina la validacion y
  aplicacion de jugadas. Delega la geometria de cada pieza en las seis clases
  de `rules.piecemoves`, que implementan `PieceMovementRule`. El contrato
  distingue `canMove` de `attacks`: un peon avanza de frente y ataca en diagonal.
  `MovementPath` comprueba las casillas intermedias sin exigir un destino vacio,
  para permitir capturas. `MoveRules` mantiene la coordinacion mediante
  metodos breves y delega responsabilidades: `PieceMovements` selecciona la
  regla de cada pieza, `KingSafety` comprueba reyes y amenazas,
  `GameOutcomeEvaluator` evalua jaque, mate y ahogado, `CastlingMove` y
  `EnPassantMove` resuelven esos movimientos especiales y `MoveStateTransition`
  actualiza turnos, permisos y contadores. `Squares` comparte las coordenadas
  y el recorrido ordenado del tablero. Estos colaboradores son internos al
  paquete; la API publica de `MoveRules` se conserva. Devuelve una nueva `Position` o lanza
  `InvalidMoveException`, que captura el caso de uso. Todas estas clases
  pertenecen al nucleo y no dependen de bibliotecas externas.
  Antes de registrar una jugada, `Game.add` ejecuta los `Observer` recibidos
  contra la posicion actual y despues aplica la transicion. `MoveValidator`
  es el observador que rechaza jugar una partida terminada o un movimiento
  ausente. La geometria y seguridad se comprueban en `MoveRules.apply`.
  Los observadores se inyectan para cada intento y no se guardan en disco:
  nunca retienen una posicion antigua entre jugadas.
- `architecture.application.usecases`: coordinacion de cada operacion mediante
  el dominio y los puertos, y gestion de sus errores recuperables.
  `CreateGameUseCase` interpreta una posicion, obtiene un identificador y guarda
  la partida. `GetGameUseCase` busca por identificador. Devuelven un
  `GameResult` con la partida o un `GameError`, sin codigos HTTP.
  `MakeMoveUseCase` aplica las reglas a la posicion actual y guarda el resultado
  mediante la operacion atomica `GameRepository.update`.
  `GetLegalMovesUseCase` consulta los destinos sin modificar la partida y
  devuelve un `LegalMovesResult`.
  `EvaluateGameUseCase` obtiene el resultado de una posicion mediante el
  dominio y captura errores de evaluacion. No guarda datos derivados.
  `CheckMoveUseCase` comprueba una jugada sin guardarla. Todos implementan
  `Operation<I, O>`, con entradas y salidas tipadas; las operaciones con varios
  campos usan un `record Input`. El contrato no contiene HTTP, JSON ni bytes.
- `infrastructure.adapters`: lectura y escritura FEN, repositorios en memoria
  y archivos, identificadores UUID, conversion JSON con Gson y transporte
  Javalin. `JavalinContextInput` transforma parametros y cuerpos HTTP en las
  entradas del nucleo. `GameHttpController` conecta las rutas con las
  operaciones, `GameHttpRequest` centraliza la lectura y sus errores y
  `GameHttpResponse` construye las respuestas y decide los codigos HTTP.
  `GameJson` interpreta y serializa JSON; `GameJsonView` prepara sus DTO en
  pasos separados para tablero, estado, resultado e historial.
- `Main`: punto de entrada que construye e inyecta los adaptadores y arranca el
  servidor. Los casos que acceden a partidas comparten la misma instancia del repositorio.

Todo `architecture.application` es el nucleo: solo usa sus propios tipos y la
biblioteca estandar de Java. No debe depender de Javalin, Gson, persistencia,
interfaces visuales ni implementaciones de `infrastructure`.

Los casos de uso reciben sus puertos por constructor. Los adaptadores pueden
depender de los contratos y modelos del nucleo; el nucleo no depende de ellos.
Los controladores Javalin, la conversion JSON con Gson y el almacenamiento
pertenecen a `infrastructure.adapters`. Las dependencias Maven de estas
bibliotecas estan declaradas para la infraestructura del servicio.

Los adaptadores FEN pertenecen al mismo modulo Maven `Game-Service`. El
proyecto raiz solo agrega modulos y no contiene codigo Java de la aplicacion.

## Compilacion y ejecucion actual

Requisitos: JDK 25 y Maven 3.9 o posterior. `JAVA_HOME` debe apuntar al JDK y
Maven debe estar disponible en `PATH`.

Desde la raiz del repositorio:

```shell
mvn verify
```

Para construir solo Game Service y los modulos de los que dependa:

```shell
mvn -pl Game-Service -am verify
```

Para compilar y arrancar el servicio con sus dependencias:

```shell
mvn -pl Game-Service compile exec:exec
```

Abrir `http://127.0.0.1:7070/` para acceder al tablero. El mismo servidor sirve
la interfaz y las peticiones de la API; basta ejecutar `Main` en IntelliJ o el
comando Maven anterior. No es necesario arrancar Node. Se puede detener con
`Ctrl+C`. No necesita base de datos: por defecto guarda partidas e historial
en archivos PGN y los recupera al volver a arrancar.

La configuracion se obtiene de las variables de entorno `GAME_SERVICE_HOST`
(por defecto `127.0.0.1`) y `GAME_SERVICE_PORT` (por defecto `7070`). Por ejemplo,
en PowerShell:

```powershell
$env:GAME_SERVICE_PORT = "8080"
mvn -pl Game-Service compile exec:exec
```

En IntelliJ IDEA, importar o recargar el `pom.xml` raiz y seleccionar JDK 25.
Maven incorpora `Frontend/index.html`, `styles.css` y los modulos `src/**/*.js`
como recursos de `Game-Service`, dentro de `web` en el classpath y en el JAR.
Tras cambiar estos archivos, compilar de nuevo antes de recargar el navegador.

## Persistencia y configuracion

| Variable | Valor predeterminado | Funcion |
| --- | --- | --- |
| `GAME_STORAGE` | `files` | Adaptador de almacenamiento: `files` o `memory`. |
| `GAME_DATA_DIR` | `data/games` | Carpeta de partidas cuando se utiliza `files`. |

`GAME_DATA_DIR` es relativa al directorio de trabajo del proceso, o puede ser
una ruta absoluta. Para compartir las mismas partidas entre IntelliJ y la
terminal, configurar la misma carpeta en ambos. Por ejemplo, desde la raiz:

```powershell
$env:GAME_DATA_DIR = Join-Path (Get-Location) "data/games"
mvn -pl Game-Service compile exec:exec
```

`Main` selecciona e inyecta el repositorio. Con `files`, `GamePersistence`
construye `StoredGameRepository` usando los puertos `GameStore`, `GameSerializer`
y `GameDeserializer`. `PgnGameSerializer` y `PgnGameDeserializer` guardan y
reconstruyen la partida en PGN; el nucleo sigue sin conocer el formato.

Cada partida se guarda como `data/games/{prefijo}/{id}.pgn`, utilizando las
siete cabeceras estandar y movimientos SAN: capturas, desambiguacion entre
piezas, enroques, promociones, jaque y mate. El resultado es `*` mientras sigue
en curso, `1-0` o `0-1` en mate o rendicion y `1/2-1/2` en ahogado o tablas
acordadas. Los jugadores figuran
como `?`, porque todavia no se modelan jugadores registrados.
Referencia: [especificacion PGN](https://www.saremba.de/chessgml/standards/pgn/pgn-complete.htm).

Una posicion inicial diferente se conserva mediante `SetUp` y `FEN`. Al leer
se reproducen las jugadas con las reglas del dominio para reconstruir tablero,
turnos, derechos de enroque, captura al paso y contadores. El contrato HTTP
continua utilizando JSON y las flechas del frontend siguen recibiendo el
mismo historial de posiciones.

Para recuperar exactamente ID, fechas y eventos se utilizan etiquetas
suplementarias (`GameId`, `CreatedAt`, `StorageVersion`, `PlyCount`)
y comentarios PGN con `[%timestamp ...]`. Una promocion a dama elegida por
defecto incluye `[%promotion default]`, para conservar tambien ese dato original.
Los lectores PGN generales pueden ignorar estos metadatos de la aplicacion.

Cada archivo contiene una sola partida y su secuencia continua de movimientos.
El lector de persistencia esta pensado para los archivos generados por la
aplicacion: no hay todavia un endpoint de importacion general de PGN ni soporte
de variantes RAV. Un archivo con varias partidas se rechaza para evitar perder
parte del historial.

La persistencia solo lee y escribe `.pgn`. Los archivos `.json` antiguos se
ignoran y no se migran ni se borran. Un PGN danado produce un error de lectura.

`FileGameStore` crea las carpetas necesarias y distribuye los archivos segun
los dos primeros caracteres del ID, calculados por `GameFiles`. Guarda primero un archivo temporal y lo
sustituye mediante movimiento atomico, delegado en `AtomicGameFile`. La actualizacion mantiene un bloqueo
de archivo durante lectura, validacion y escritura. Un fallo de validacion o
serializacion conserva el contenido anterior. Si el sistema de archivos no
admite sustituciones atomicas, el guardado falla en vez de escribir parcialmente.
Los datos de ejecucion en las carpetas predeterminadas estan excluidos de Git.

Para usar el adaptador en memoria durante una demostracion o prueba:

```powershell
$env:GAME_STORAGE = "memory"
mvn -pl Game-Service compile exec:exec
```

En ese modo las partidas se pierden al detener el proceso. Los casos de uso
y el contrato HTTP son los mismos con ambos adaptadores.

## Frontend

La cabecera incluye el boton `Acceder` y el panel lateral permite `Crear cuenta`.
Ambos abren un formulario con pestanas de registro e inicio de sesion, integrado
en el estilo oscuro del tablero y adaptable a movil. El registro comprueba la
confirmacion de contrasena y, al completarse, permite probar el login con el
nombre ya rellenado. Se muestran mensajes para nombres repetidos, credenciales
incorrectas, limite de intentos y servicios no disponibles.

Para probar cuentas y buscar rival, recargar Maven y ejecutar o reiniciar
los `Main` de Game Service (7070), Players Service (7071) y Matches Service (7072).
Abrir `http://127.0.0.1:7070/`; no hace falta Node.

Iniciar sesion y pulsar `Buscar partida`. El boton muestra la espera y permite
cancelarla. Para probar el encuentro, abrir otra ventana con una cuenta distinta
y buscar tambien: ambos navegadores cargan la misma partida. Quien espera
primero juega con blancas; el segundo, con negras y el tablero girado.
La interfaz permite mover el propio color y consulta los movimientos del rival
cada 1,5 segundos, sin interrumpir una seleccion ni la revision del historial.

Cada lado del tablero muestra el nombre y elo del participante correspondiente,
tambien con el tablero girado. `Buscar partida` queda deshabilitado mientras
el encuentro esta en curso, incluyendo al recargar o revisar su historial.
Al terminar, `MatchSession` solicita a Matches la comprobacion del resultado
real en Game y actualiza los perfiles mostrados. Si falla la comunicacion,
se reintenta automaticamente. El boton vuelve a habilitarse al completar ese paso.

Una victoria contra un rival con mayor elo suma 100 puntos al ganador y resta
100 al perdedor; contra uno de menor o igual elo, el cambio es de 50 puntos.
El perdedor nunca baja de cero y las tablas no cambian la puntuacion.
Players registra cada encuentro puntuado en `rating_awards`, dentro de
`players.db`, para impedir que los reintentos o recargas sumen puntos dos veces.

Durante un encuentro, sus participantes disponen de `Rendirse` y `Ofrecer tablas`.
La rendicion pide confirmacion; cancelarla o pulsar Escape conserva la partida.
Una oferta se muestra en ambas ventanas y solo el rival puede aceptarla o
rechazarla. Tambien se retira cuando el rival juega su respuesta. Aceptar tablas
finaliza sin cambiar el elo; rendirse concede la victoria al rival y aplica la
misma regla de puntuacion que el mate. Los espectadores no ven estos controles.

Game conserva el resultado acordado mediante `GameResolution` y la oferta
pendiente en `Game.drawOffer`. `GameAgreementRules` controla las acciones y
`ApplyGameActionUseCase` las aplica dentro de la actualizacion atomica del
repositorio. El PGN conserva el resultado y las etiquetas opcionales `Ending`
y `DrawOfferedBy`, sin inventar movimientos. Los archivos anteriores siguen
siendo legibles. Los estados HTTP `RESIGNED` y `DRAW_AGREED` bloquean movimientos,
comprobaciones de jugadas y destinos legales igual que un mate o ahogado.

`MatchmakingUseCases` usa el puerto `MatchmakingService` y el adaptador
`HttpMatchmakingService`. `MatchSearchLoop` coordina espera y cancelacion;
`MatchmakingController` integra cuenta, encuentro y tablero; `MatchedGameSync`
actualiza la partida. La API publica de Matches se configura mediante el meta
`matches-service-url` (por defecto, mismo host y puerto 7072, con `/api`).
El servidor usa `GAME_SERVICE_URL` y `PLAYERS_SERVICE_URL` para comunicarse
con los otros servicios y `MATCHES_CORS_ORIGINS` para permitir el frontend.

`AccountUseCases` depende del puerto frontend `AccountService`, implementado por
`HttpAccountService`. Los formularios se organizan en `AccountDialog` y
`AccountForm`. El navegador llama directamente a Players Service en el mismo
host de la pagina y puerto 7071, usando `/api/accounts/register` y
`/api/accounts/login`. Game Service sirve el tablero y gestiona las partidas.
No contiene ningun proxy de cuentas ni dependencias de registro o login.

Players configura CORS para los origenes locales de Game Service y del servidor
Node opcional. Para otro despliegue, configurar `PLAYERS_CORS_ORIGINS` y el
contenido del meta `players-service-url` de `Frontend/index.html` con la URL
publica completa de la API de cuentas, por ejemplo `https://players.example/api/accounts`.

El acceso mostrado es una comprobacion de credenciales para esta pagina;
todavia no existe una sesion ni un token que se conserve al recargar. La
contrasena se borra al cerrar el formulario o completar con exito la operacion y no se
guarda en almacenamiento del navegador. Se puede seguir usando el tablero
sin comprobar una cuenta cuando no hay un encuentro asociado. Al recargar un
enlace con `match`, se recupera el tablero como espectador y hay que iniciar
sesion de nuevo para que la interfaz reconozca al participante. El perfil se
consulta mediante `/api/accounts/{id}/player`, conservando su ID aunque cambie
de nombre. La limitacion por color pertenece a la interfaz; las APIs todavia
no verifican la identidad mediante sesiones o tokens.

Game Service sirve la interfaz al ejecutar su `Main` y abrir
`http://127.0.0.1:7070/`. Cuentas y busqueda requieren tambien sus respectivos
servicios. La interfaz utiliza `/api/games` en el origen de la pagina.
Las rutas originales `/games` continuan disponibles para otros clientes.

El frontend incluye un tablero de 64 casillas, inspeccion de piezas, giro de
orientacion, busqueda de rival para partidas desde la posicion inicial, enlace compartible,
recarga manual y dos flechas para recorrer el historial. No muestra campos
de identificador ni editor FEN; la partida se recupera mediante su enlace.

La flecha izquierda muestra la posicion anterior y la derecha la siguiente.
Se desactivan al llegar al inicio o a la posicion actual, y ambas estan
desactivadas si todavia no hay movimientos. El contador indica la posicion
mostrada respecto al total. La revision es local: nunca envia jugadas
al servidor. Para continuar jugando hay que volver al ultimo movimiento.

La interfaz usa un tema oscuro con fondo azul noche, paneles azul marino,
acciones cian y acentos violeta y fucsia. Los colores y superficies se
centralizan en `Frontend/styles.css`. Conserva la navegacion y disposicion
general, con adaptacion a escritorio, tablet y movil, foco visible de teclado
y respeto a la preferencia de movimiento reducido. El menu de promocion
comparte el mismo tema.

Para mover, crear o abrir una partida y arrastrar una pieza del turno actual
hasta su destino, o seleccionar origen y destino con dos clics o toques.
El arrastre muestra la pieza junto al puntero y resalta el destino; soltar
fuera del tablero, sobre el origen o pulsar Escape cancela el arrastre.
Seleccionar la misma pieza cancela; seleccionar otra
pieza propia cambia el origen. El tablero solo cambia cuando el servidor
confirma la jugada; despues se recupera el historial actualizado.
Si falla, se mantienen la posicion y la seleccion para poder elegir otro
destino. Tambien funciona con el tablero girado.

Al seleccionar una pieza o empezar a arrastrarla, se consultan sus destinos
legales al servidor. Las casillas vacias se marcan con circulos semitransparentes
y las capturas con un aro alrededor de la pieza rival. Las marcas desaparecen
al cancelar la seleccion o completar una jugada; las respuestas de consultas
anteriores no pueden reemplazar las de la seleccion actual.

Al abrir la pagina sin enlace de partida se muestra una vista previa local; no se crea una
partida automaticamente. En esta vista, las casillas solo se inspeccionan.

### Arquitectura hexagonal ligera

```text
Frontend/
  index.html
  styles.css
  server.mjs
  src/
    main.js
    architecture/application/
      model/position.js
      model/fen.js
      model/GameReplay.js
      ports/GameService.js
      usecases/GameUseCases.js
      usecases/selectSquare.js
    infrastructure/adapters/
      HttpGameService.js
      ui/BoardView.js
      ui/BoardDrag.js
      ui/SquareView.js
      ui/GameView.js
      ui/GameControls.js
      ui/GameHints.js
      ui/GameHistoryView.js
      ui/GameInteraction.js
      ui/GamePanel.js
      ui/GameOutcomeView.js
      ui/PromotionMenu.js
  test/
    application.test.js
    server.test.js
    history.test.js
```

La UI es un adaptador de entrada: llama a los casos de uso, sin construir
peticiones HTTP. Los casos de uso dependen del puerto `GameService`, que se
inyecta por constructor. `HttpGameService` implementa el puerto con `fetch` y
puede sustituirse por un doble de prueba. `positionToFen` pertenece al modelo,
sin dependencias de DOM ni red. `src/main.js` compone la aplicacion.

Los adaptadores visuales se dividen por responsabilidad: `GameView` coordina
la sesion; `GameControls` enlaza formularios y botones; `GameHints` gestiona
consultas de destinos y descarta respuestas antiguas; `GameInteraction`
coordina seleccion, movimiento y coronacion; `GamePanel` actualiza textos,
estado y avisos. `BoardView` organiza las casillas, `SquareView` representa
cada una y `BoardDrag` gestiona los eventos del puntero. Los metodos principales
delegan sus pasos en metodos pequenos con nombres descriptivos.

`GameReplay` conserva un cursor local independiente de la partida vigente y
reconstruye las posiciones con el lector FEN del modelo. `GameHistoryView`
obtiene el historial mediante el puerto `GameService.history`, limpia la
seleccion al navegar y actualiza sus indicadores. Durante la revision no
se pueden mover piezas ni pedir destinos legales; el turno, las piezas y los
contadores corresponden a la posicion mostrada. El resultado final se muestra
al volver a la posicion actual. Un fallo de historial conserva el tablero
vigente y permite reintentarlo mediante Recargar.

Javalin sirve los recursos estaticos y las rutas `/api/games`. Esta integracion
pertenece a infraestructura: no introduce dependencias del servidor en los
casos de uso ni en los modelos del frontend o backend.

```mermaid
flowchart LR
    UI[Frontend: UI del tablero] --> UC[Casos de uso frontend]
    UC --> PORT[Puerto GameService]
    PORT --> HTTP[Adaptador HTTP]
    HTTP -->|HTTP JSON /api/games| API[Game Service: 7070]
    API --> REPO[Puerto GameRepository]
    REPO --> FILES[(Archivos PGN: predeterminado)]
    REPO -. GAME_STORAGE=memory .-> MEMORY[(Repositorio en memoria)]
```

### Servidor Node opcional para desarrollo

Para editar el frontend sin recompilar recursos Java, puede utilizarse el
servidor independiente con Node.js 20 o posterior. Con `Main` ejecutandose,
abrir una segunda terminal desde la raiz y ejecutar:

```shell
node Frontend/server.mjs
```

En este modo, abrir `http://127.0.0.1:5173`. `server.mjs` sirve directamente los
archivos y reenvia `/api/games` al backend configurado. No se necesita este
proceso para usar la interfaz desde el puerto 7070.

Variables de entorno del servidor Node opcional:

| Variable | Valor predeterminado | Funcion |
| --- | --- | --- |
| `FRONTEND_HOST` | `127.0.0.1` | Direccion de escucha del frontend. |
| `FRONTEND_PORT` | `5173` | Puerto del frontend. |
| `GAME_API_URL` | `http://127.0.0.1:7070` | Backend al que reenvia el proxy. |

Por ejemplo, si el backend usa 8080, configurar `GAME_API_URL` en la terminal
del frontend antes de arrancarlo:

```powershell
$env:GAME_API_URL = "http://127.0.0.1:8080"
node Frontend/server.mjs
```

El ID se incorpora al enlace `/?game={id}` y los encuentros anaden `match={id}`.
Otro navegador puede recuperar la partida con ese enlace mientras el mismo
backend conserve sus datos. Los encuentros se actualizan automaticamente
mediante consultas periodicas; los enlaces sin encuentro usan Recargar.
Todavia no hay WebSocket.

## Lectura FEN

Los adaptadores reciben el FEN completo. `FenBoardDeserializer` interpreta el
primer campo; `FenStateDeserializer` interpreta turno, permisos de enroque,
captura al paso y contadores. Una captura al paso ausente se representa con
`null`. `FenPositionDeserializer` recibe ambos lectores a traves de sus puertos
por constructor y combina sus resultados en una `Position`.

```java
BoardDeserializer boards = new FenBoardDeserializer();
StateDeserializer states = new FenStateDeserializer();
String fen = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1";
Board board = boards.deserialize(fen);
State state = states.deserialize(fen);
PositionDeserializer positions = new FenPositionDeserializer(boards, states);
Position position = positions.deserialize(fen);
Game game = new Game("game-1", position);
```

## Estado del proyecto

Game Service permite crear y consultar partidas, consultar su historial y mover piezas por HTTP. Usa Javalin para el
transporte y Gson de forma explicita para los JSON, sin necesitar Jackson.
`GameRepository` y `GameIdGenerator` son puertos: los casos de uso no conocen
ni el mapa en memoria, los archivos, Gson ni UUID. JUnit solo se utiliza en las pruebas.

Las partidas y su historial sobreviven al reinicio con `GAME_STORAGE=files`.
Los lectores FEN tienen una validacion
limitada: el caso de uso captura las excepciones de lectura, pero todavia no
se comprueba exhaustivamente la estructura del FEN ni la legalidad de una
posicion. `Board.move` es una transformacion de datos; el endpoint de movimientos
la utiliza a traves de `MoveRules`, que valida la jugada y actualiza `State`.
Todavia no hay salas. El historial de partidas
persistente se consulta por HTTP y puede recorrerse visualmente con las
flechas de movimientos, sin cambiar la partida guardada.

Players Service guarda cuentas y perfiles en SQLite, registra usuarios y
comprueba el login. Mantiene nombres unicos, elo no negativo y consultas por
ID o nombre. Matches Service crea y consulta encuentros por HTTP y los guarda
en SQLite. La busqueda integra los tres servicios mediante sus APIs HTTP.
Las sesiones de usuario quedan pendientes.

## Contrato HTTP

### Crear partida

`POST /games`, con `Content-Type: application/json`:

```json
{"fen":"7k/8/8/3p4/4P3/8/8/K7 b - - 0 12"}
```

Respuesta: `201 Created`, con un identificador UUID generado por el servidor:

```json
{"id":"identificador-de-la-partida"}
```

La cabecera `Location` contiene `/games/{id}`.

### Consultar destinos legales

`GET /games/{id}/moves?from=e2` devuelve `200 OK`:

```json
{"from":"e2","destinations":["e3","e4"]}
```

Es una consulta sin cambios en la partida. `GetLegalMovesUseCase` usa el puerto
`GameRepository` y `MoveRules.legalDestinations`, que reutiliza las reglas de
las jugadas: caminos, capturas, turno y seguridad del rey, incluidos enroque,
captura al paso y promocion. Una pieza bloqueada devuelve una lista vacia.
Origen ausente o invalido: `400`; pieza sin el turno: `409`; partida inexistente:
`404`. Las pistas corresponden a la posicion consultada; al mover, el servidor
vuelve a validar contra la posicion actual.

### Consultar historial

`GET /games/{id}/history` devuelve `200 OK`:

```json
{
  "id": "identificador-de-la-partida",
  "createdAt": "2026-01-01T10:00:00Z",
  "initialFen": "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1",
  "events": [{
    "index": 1,
    "type": "MOVE",
    "move": {"from": "e2", "to": "e4", "promotion": null},
    "fen": "rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq e3 0 1",
    "occurredAt": "2026-01-01T10:00:10Z"
  }]
}
```

Los indices empiezan en uno y cuentan movimientos individuales de cada color,
no numeros de jugada completos. Todos los eventos tienen tipo `MOVE` y contienen
una jugada y su posicion resultante. Una partida nueva tiene `events: []`.
Una partida inexistente devuelve `404`; un fallo de lectura devuelve `500`.
La respuesta permite reconstruir la secuencia de posiciones sin modificarla.

### Comprobar una jugada sin guardarla

`POST /games/{id}/moves/check` recibe el mismo JSON que el endpoint de movimiento,
incluida la eleccion opcional de promocion. Devuelve `200 OK` con
`{"legal":true,"error":null}` si la jugada es posible. Una jugada no permitida
devuelve `{"legal":false,"error":"INVALID_MOVE"}`; tambien puede indicar
`WRONG_TURN` o `GAME_FINISHED`. No modifica tablero, estado, fechas ni historial.

Una peticion JSON mal formada o coordenadas/promocion invalidas devuelve `400`;
tipo de contenido incorrecto, `415`; partida inexistente, `404`; fallo interno,
`500`. La comprobacion utiliza una instantanea: otro cliente puede jugar
despues, por lo que realizar el movimiento siempre lo valida de nuevo.

### Realizar un movimiento

`POST /games/{id}/moves`, con `Content-Type: application/json`:

```json
{"from":"e2","to":"e4"}
```

Devuelve `200 OK` con la partida completa, igual que GET. Conserva el ID y
aplica el movimiento a la posicion guardada en el servidor, no a una copia
enviada por el navegador. Una peticion rechazada no modifica el tablero ni
el estado. El POST no es idempotente: no debe reenviarse automaticamente tras
una perdida de conexion sin consultar antes la partida.

Para enrocar se indica el movimiento del rey, por ejemplo `e1` a `g1`:
el servidor mueve tambien la torre. La captura al paso usa igualmente las
casillas de origen y destino del peon y retira el peon rival de su casilla real.
Para promocionar puede incluirse `promotion`:

```json
{"from":"b7","to":"b8","promotion":"Knight"}
```

Valores: `Queen`, `Rook`, `Bishop` o `Knight`. Si se omite al llegar a la
ultima fila, se promociona a dama. Una eleccion invalida o indicar promocion
en otro movimiento devuelve `400 INVALID_MOVE`. La interfaz permite elegir
las cuatro piezas en un menu vertical junto a la casilla de coronacion,
con figuras del color del peon. Se abre hacia el interior del tablero, tambien
con la orientacion girada, y se recoloca al cambiar el tamano de ventana o
desplazar la pagina. Puede cancelarse con la cruz, Escape o pulsando fuera del menu,
sin modificar la partida. Funciona tanto con dos clics como al arrastrar.

Reglas coordinadas por `MoveRules` y sus reglas de movimiento por pieza:

- Origen ocupado, destino diferente, turno correcto y prohibicion de capturar
  piezas propias o al rey contrario.
- Peones: avance simple y doble desde su fila inicial con camino libre,
  capturas diagonales ordinarias y direccion segun el color.
- Torres, alfiles y damas: geometria y ausencia de piezas intermedias.
- Caballos: salto en L. Reyes: un paso a una casilla no atacada.
- Seguridad del rey: rechaza movimientos que dejen o pongan al propio rey en
  jaque, incluyendo clavadas y reyes adyacentes. Para mover se requiere
  exactamente un rey de cada color.
- Cambio de turno, numero de jugada tras mover negras, reinicio del contador
  de medios movimientos al mover peon o capturar y aumento en otros casos.
- Derechos de enroque: se pierden al mover rey o torre, o al capturar una torre
  en su esquina inicial. La casilla al paso se registra tras el avance doble
  de un peon y caduca en la siguiente jugada.

- Enroque corto y largo para ambos colores: exige derechos conservados,
  rey y torre en sus casillas originales, camino libre y ninguna casilla
  del recorrido del rey atacada. No se permite salir de jaque enrocando.
- Captura al paso: requiere la casilla de estado vigente, la fila correcta
  y un peon enemigo adyacente; tambien comprueba jaques descubiertos al retirarlo.
- Promocion a dama, torre, alfil o caballo, tambien mediante captura.

Reglas de referencia: [Leyes del Ajedrez de la FIDE, articulos 3.7 a 3.9 y 5.1 a 5.2](https://handbook.fide.com/chapter/E012023).
Se detectan jaque, jaque mate y tablas por ahogado. No se detectan otras
causas de tablas (repeticion, material insuficiente o regla de movimientos).
Matches asigna colores a los participantes y la interfaz los respeta, pero
la API de Game permite mover el color del turno sin autenticar al cliente.

`InMemoryGameRepository.update` usa `ConcurrentHashMap.computeIfPresent` para
leer, validar y guardar cada jugada atomicamente. Dos peticiones del mismo
turno no pueden aplicar sendos movimientos sobre la posicion anterior. Los
adaptadores deben conservar este contrato del puerto. `FileGameStore.update`
lo cumple mediante bloqueo de archivo y sustitucion atomica de la instantanea.

### Consultar partida

`GET /games/{id}` devuelve `200 OK`:

```json
{
  "id": "identificador-de-la-partida",
  "position": {
    "board": {
      "a1": "WhiteKing",
      "e4": "WhitePawn",
      "d5": "BlackPawn",
      "h8": "BlackKing"
    },
    "state": {
      "turn": "Black",
      "whiteKingSideCastling": false,
      "whiteQueenSideCastling": false,
      "blackKingSideCastling": false,
      "blackQueenSideCastling": false,
      "enPassantSquare": null,
      "halfmoveClock": 0,
      "fullmoveNumber": 12
    }
  },
  "outcome": {
    "status": "IN_PROGRESS",
    "winner": null,
    "checkedKing": null
  }
}
```

Solo aparecen las casillas ocupadas. Las piezas y el turno utilizan los
nombres de los enums del modelo. La captura al paso se representa con una
coordenada como `e3`, o `null` si no existe. La estructura JSON se define en
DTO del adaptador `GameJson`, sin serializar directamente el mapa de `Board`.

`outcome` se calcula sobre la misma posicion devuelta por GET y POST
de movimientos; no se almacena una copia que pueda quedar desactualizada:

| `status` | Significado |
| --- | --- |
| `IN_PROGRESS` | Hay movimientos legales y el rey del turno no esta en jaque. |
| `CHECK` | Rey en jaque, con al menos una jugada legal para continuar. |
| `CHECKMATE` | Rey en jaque sin ninguna jugada legal; gana el otro color. |
| `STALEMATE` | Sin jugadas legales y sin jaque; tablas por ahogado. |
| `RESIGNED` | Un jugador se ha rendido; gana el otro color. |
| `DRAW_AGREED` | Ambos jugadores han aceptado tablas; sin ganador. |
| `UNPLAYABLE` | Falta un rey o hay reyes duplicados; no se presenta como ahogado. |

`winner` es `White` o `Black` en mate o rendicion. `checkedKing` indica la casilla
del rey en jaque o es `null`. El analisis considera todas las piezas del
turno y las jugadas especiales, no solo las salidas del rey.
Tras mate, ahogado, rendicion o tablas acordadas, POST de movimientos devuelve `409 GAME_FINISHED`
sin modificar la partida y la consulta de destinos devuelve una lista vacia.
El bloqueo se comprueba dentro de la actualizacion atomica del repositorio.
Las posiciones de una partida existente solo cambian mediante jugadas legales.
El FEN permite indicar la posicion inicial al crear otra partida con POST.

La interfaz resalta al rey en jaque y muestra un cartel integrado sobre el
tablero. En mate indica el ganador; en ahogado indica tablas. Los movimientos
quedan bloqueados, mientras que el giro y las flechas de historial siguen disponibles.

### Errores

| HTTP | `error` | Situacion |
| --- | --- | --- |
| 400 | `INVALID_REQUEST` | JSON mal formado o con una estructura incompatible. |
| 400 | `INVALID_POSITION` | FEN ausente, vacio o que el lector no puede interpretar. |
| 404 | `GAME_NOT_FOUND` | No existe la partida solicitada. |
| 400 | `INVALID_MOVE` | Coordenadas incompletas o invalidas, geometria, bloqueo o rey inseguro. |
| 409 | `WRONG_TURN` | La pieza elegida no pertenece al color con el turno actual. |
| 409 | `GAME_FINISHED` | La partida termino por mate, ahogado, rendicion o tablas acordadas. |
| 415 | `UNSUPPORTED_MEDIA_TYPE` | El POST no tiene tipo `application/json`. |
| 500 | `INTERNAL_ERROR` | Fallo interno, por ejemplo al guardar o buscar. |

Ejemplo:

```json
{"error":"GAME_NOT_FOUND","message":"La partida no existe"}
```

## Verificacion reproducible

Con el servidor arrancado, en otra consola PowerShell:

```powershell
$request = @{ fen = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1" } | ConvertTo-Json
$created = Invoke-RestMethod -Method Post -Uri "http://127.0.0.1:7070/games" -ContentType "application/json" -Body $request
Invoke-RestMethod -Uri ("http://127.0.0.1:7070/games/" + $created.id) | ConvertTo-Json -Depth 10
$move = @{ from = "e2"; to = "e4" } | ConvertTo-Json
Invoke-RestMethod -Method Post -Uri ("http://127.0.0.1:7070/games/" + $created.id + "/moves") -ContentType "application/json" -Body $move | ConvertTo-Json -Depth 10
```

Las pruebas automatizadas se ejecutan con `mvn verify`. Incluyen:

- Creacion y consulta mediante puertos inyectados, sustituyendo el repositorio
  y el lector por dobles sin modificar los casos de uso.
- Captura de errores de lectura y almacenamiento.
- Peticiones HTTP reales contra Javalin en un puerto local asignado por el
  sistema: creacion, cabecera Location, consulta de las 32 piezas y el estado.
- Interfaz HTML, CSS y modulos JavaScript servidos por Javalin en el mismo
  puerto, enlaces compartidos y flujo de creacion, movimientos y consultas
  por `/api/games`, compartiendo partidas con las rutas `/games`.
- Independencia entre partidas y respuestas 400, 404 y 415.
- Ausencia de PUT en ambas rutas y conservacion de partida e historial ante
  intentos de reemplazar la posicion.
- Movimiento de todos los tipos de pieza y colores, capturas, turnos,
  obstaculos, clavadas, jaque, contadores y derechos de enroque.
- Dos movimientos simultaneos del mismo color: solo uno puede aplicarse.
- Historial inmutable, iteracion de posiciones y
  observadores que reciben la posicion vigente y pueden impedir una jugada.
- Persistencia en carpetas temporales: reconstruccion del repositorio,
  conservacion de fechas, todos los campos FEN y movimientos especiales,
  fallos de serializacion y archivos no interpretables sin sobrescribirlos.
- Dos repositorios de archivos simultaneos sobre la misma partida: solo se
  aplica un movimiento del turno y queda un unico evento en el historial.
- Reinicio real del servidor HTTP sobre el mismo directorio: conserva tablero,
  historial y resultado de jaque mate, y sigue rechazando jugadas posteriores.
- Escritura y lectura PGN con SAN canonico, cabeceras, resultados, posiciones
  iniciales especiales, fechas exactas y una unica partida por archivo.
- Promociones explicitas y por defecto, ambiguedad por columna/fila/casilla,
  piezas clavadas y deteccion de PGN incompleto o incoherente.
- Archivos JSON antiguos ignorados sin modificarlos y rechazo de contenido
  JSON guardado con extension PGN.
- Consulta HTTP de historial y comprobacion de jugadas sin cambios en datos.
- Flujo HTTP de movimientos, enroque, captura al paso y promocion, elecciones
  invalidas y preservacion de la partida ante un fallo.
- Ambos enroques y colores, derechos perdidos, casillas atacadas, caducidad
  de captura al paso, jaques descubiertos y las cuatro promociones por color.
- Jaque con salida, bloqueo con otra pieza, captura del atacante, mate de ambos
  colores, ahogado, efecto de la promocion sobre el resultado y reyes ausentes
  o duplicados. Flujo HTTP del mate del loco, bloqueo posterior sin cambios,
  destinos vacios al terminar y consulta del resultado sin modificar la partida.

Para las pruebas del frontend:

```shell
cd Frontend
node --test
```

Incluyen conversion a FEN, casos de uso con servicio simulado, peticiones del
adaptador HTTP, archivos estaticos y proxy. Ambas suites abren puertos locales
temporales y cierran sus servidores al terminar.

Comprobacion manual en el navegador: crear partida, realizar varias jugadas,
recorrer el historial con ambas flechas, comprobar los limites y volver a la
posicion actual para continuar. Abrir el enlace de la partida o recargar
debe recuperar el historial sin pedir un identificador en pantalla.
Para los movimientos: crear una partida inicial, intentar `e2-e5` (rechazado),
jugar `e2-e4`, `d7-d5` y capturar `e4-d5`; comprobar 31 piezas y turno de negras.
Recargar la pagina y comprobar que la captura sigue guardada. Girar el tablero
y jugar `g8-f6`. Estas operaciones se han probado con el backend real.
Tambien se ha probado el arrastre con `e2-e4`, la captura `e4-d5`,
`g8-f6` con el tablero girado, el rechazo de `e2-e5` y la cancelacion
al soltar fuera del tablero. Los dos clics y la seleccion por teclado
siguen funcionando despues de arrastrar.
Las pistas se han comprobado con los destinos `e3/e4` del peon y `a3/c3`
del caballo, la cancelacion de seleccion, el tablero girado y el aro de
captura en `d5` tras `e2-e4` y `d7-d5`.
El tema oscuro se ha revisado en escritorio, tablet de 768 px y movil de
390 px, sin desbordamiento horizontal. Tambien se han probado en navegador
enroque, captura al paso, promocion a caballo y dama, cancelacion del dialogo,
arrastre y giro, sin errores de consola.
El menu compacto de coronacion se ha probado con las cuatro piezas, peones
blancos y negros, arrastre, tablero girado, borde del tablero en movil y
cancelacion con Escape o pulsando fuera. La partida solo cambia al confirmar.
Se han comprobado el mate del loco jugando desde la posicion inicial, el aviso
de jaque y su desaparicion al salir de el, el cartel de ahogado, el resultado
tras recargar, el tablero bloqueado y su giro. El cartel entra en pantalla al
terminar y se ha revisado tambien en movil sin desbordamiento horizontal.
Para probar ahogado mediante POST de la API: `7k/5Q2/5K2/8/8/8/8/8 b - - 0 1`.
Para probar mate mediante la API: `7k/6Q1/5K2/8/8/8/8/8 b - - 0 1`.
Se ha comprobado este flujo con el backend real, giro e inspeccion de casillas,
sin errores de consola, y vistas de escritorio y movil sin desbordamiento
horizontal. Los servidores de esa comprobacion se cerraron al terminar.

El nucleo tambien se ha compilado por separado con classpath vacio: solo
depende de la biblioteca estandar de Java (`java.base`).

# Chess

Proyecto de salas de ajedrez organizado por servicios Maven. El proyecto raiz
agrega los modulos y centraliza la version de Java y de las dependencias.
Actualmente contiene el modulo `Game-Service`.
El frontend es una aplicacion independiente en `Frontend`, con HTML, CSS y
modulos JavaScript, sin frameworks ni dependencias npm.

## Estructura de Game Service

```text
Game-Service/
  pom.xml
  src/main/java/software/ulpgc/chess/
    Main.java
    architecture/
      application/
        model/
          Board.java
          Color.java
          File.java
          Game.java
          GameError.java
          GameResult.java
          Piece.java
          Position.java
          Rank.java
          Square.java
          State.java
        ports/
          BoardDeserializer.java
          StateDeserializer.java
          PositionDeserializer.java
          GameRepository.java
          GameIdGenerator.java
        domain/
          package-info.java
        usecases/
          CreateGameUseCase.java
          GetGameUseCase.java
          UpdateGameUseCase.java
          package-info.java
    infrastructure/
      adapters/
        FenBoardDeserializer.java
        FenPositionDeserializer.java
        FenStateDeserializer.java
        InMemoryGameRepository.java
        UuidGameIdGenerator.java
        GameJson.java
        GameHttpController.java
        GameHttpServer.java
```

- `architecture.application.model`: datos y estado de ajedrez. `Board` contiene
  las piezas y `State` las condiciones de juego. `Position` agrupa ambos y
  `Game` identifica una partida mediante un `String id` y su posicion actual.
- `architecture.application.ports`: contratos para interactuar con el nucleo.
- `architecture.application.domain`: reglas y operaciones de ajedrez, como los
  movimientos de las piezas. El paquete esta reservado; sus reglas estan
  pendientes de implementar.
- `architecture.application.usecases`: coordinacion de cada operacion mediante
  el dominio y los puertos, y gestion de sus errores recuperables.
  `CreateGameUseCase` interpreta una posicion, obtiene un identificador y guarda
  la partida. `GetGameUseCase` busca por identificador y `UpdateGameUseCase`
  reemplaza la posicion de una partida existente conservando su ID. Devuelven un
  `GameResult` con la partida o un `GameError`, sin codigos HTTP.
- `infrastructure.adapters`: lectores FEN, repositorio concurrente en memoria,
  generacion de identificadores UUID, DTO y conversion JSON con Gson, y servidor
  y controladores HTTP con Javalin.
- `Main`: punto de entrada que construye e inyecta los adaptadores y arranca el
  servidor. Los tres casos de uso comparten la misma instancia del repositorio.

Todo `architecture.application` es el nucleo: solo usa sus propios tipos y la
biblioteca estandar de Java. No debe depender de Javalin, Gson, persistencia,
interfaces visuales ni implementaciones de `infrastructure`.

Los casos de uso reciben sus puertos por constructor. Los adaptadores pueden
depender de los contratos y modelos del nucleo; el nucleo no depende de ellos.
Los controladores Javalin, la conversion JSON con Gson y el almacenamiento
pertenecen a `infrastructure.adapters`. Las dependencias Maven de estas
bibliotecas estan declaradas para la infraestructura del servicio.

Los tres adaptadores FEN pertenecen al mismo modulo Maven `Game-Service`. El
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

El servidor escucha por defecto en `http://127.0.0.1:7070`. Se puede detener con
`Ctrl+C`. No necesita base de datos: por ahora guarda las partidas en memoria.

La configuracion se obtiene de las variables de entorno `GAME_SERVICE_HOST`
(por defecto `127.0.0.1`) y `GAME_SERVICE_PORT` (por defecto `7070`). Por ejemplo,
en PowerShell:

```powershell
$env:GAME_SERVICE_PORT = "8080"
mvn -pl Game-Service compile exec:exec
```

En IntelliJ IDEA, importar o recargar el `pom.xml` raiz y seleccionar JDK 25.

## Frontend

Requisito adicional: Node.js 20 o posterior. En una segunda terminal, desde la
raiz del repositorio:

```shell
node Frontend/server.mjs
```

Abrir `http://127.0.0.1:5173`. El backend debe seguir ejecutandose en la otra
terminal. La raiz del backend (`7070/`) no sirve esta interfaz.

El frontend incluye un tablero de 64 casillas, inspeccion de piezas, giro de
orientacion, creacion de partidas desde FEN, consulta por ID, enlace compartible,
recarga manual y editor para guardar una nueva posicion mediante PUT. Los
botones Inicial y Ejemplo solo preparan el editor: es necesario crear una
partida o pulsar Guardar posicion para aplicar el contenido al servidor.

Las casillas todavia no permiten realizar movimientos: la interaccion actual
es inspeccionar y cargar posiciones completas. Al abrir la pagina sin ID se
muestra una vista previa local; no se crea una partida automaticamente.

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
      ports/GameService.js
      usecases/GameUseCases.js
    infrastructure/adapters/
      HttpGameService.js
      ui/BoardView.js
      ui/GameView.js
  test/
    application.test.js
    server.test.js
```

La UI es un adaptador de entrada: llama a los casos de uso, sin construir
peticiones HTTP. Los casos de uso dependen del puerto `GameService`, que se
inyecta por constructor. `HttpGameService` implementa el puerto con `fetch` y
puede sustituirse por un doble de prueba. `positionToFen` pertenece al modelo,
sin dependencias de DOM ni red. `src/main.js` compone la aplicacion.

`server.mjs` sirve los archivos estaticos y reenvia `/api/games` al backend.
Este proxy mantiene el mismo origen para las llamadas del navegador sin
acoplar los casos de uso al servidor. Se limita al backend configurado.

```mermaid
flowchart LR
    UI[Frontend: UI del tablero] --> UC[Casos de uso frontend]
    UC --> PORT[Puerto GameService]
    PORT --> HTTP[Adaptador HTTP]
    HTTP -->|HTTP JSON /api/games| PROXY[Servidor frontend: 5173]
    PROXY -->|HTTP JSON /games| API[Game Service: 7070]
    API --> MEMORY[(Repositorio en memoria)]
```

Variables de entorno del frontend:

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

El ID se incorpora al enlace `/?game={id}`. Otro navegador puede recuperar la
partida con ese enlace mientras el mismo backend conserve sus datos. La
sincronizacion es manual mediante Recargar; todavia no hay salas ni WebSocket.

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

Game Service permite crear, consultar y actualizar partidas por HTTP. Usa Javalin para el
transporte y Gson de forma explicita para los JSON, sin necesitar Jackson.
`GameRepository` y `GameIdGenerator` son puertos: los casos de uso no conocen
ni el mapa en memoria ni UUID. JUnit solo se utiliza en las pruebas.

Las partidas se pierden al reiniciar. Los lectores FEN tienen una validacion
limitada: el caso de uso captura las excepciones de lectura, pero todavia no
se comprueba exhaustivamente la estructura del FEN ni la legalidad de una
posicion. `Board.move` solo traslada una pieza, sin validar reglas ni actualizar
`State`. Todavia no hay endpoint de movimientos, salas, historial ni base de
datos.

Matches, Players, autenticacion y registro se incorporaran como servicios
cuando se implementen sus responsabilidades y contratos de comunicacion.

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

### Actualizar partida

`PUT /games/{id}`, con `Content-Type: application/json`, recibe el mismo cuerpo
con `fen` que el POST. Devuelve `200 OK` con la partida completa en el formato
del GET. Conserva el identificador y reemplaza tablero y estado, sin crear una
partida si el ID no existe. Si la lectura de la nueva posicion falla, no se
sobrescribe la posicion anterior. Repetir la misma peticion produce la misma
posicion; no se aplica como un movimiento ni incrementa contadores.

Se usa para cargar o reproducir posiciones, no para validar jugadas. Las
actualizaciones concurrentes no tienen control de version: prevalece la
ultima escritura.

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
  }
}
```

Solo aparecen las casillas ocupadas. Las piezas y el turno utilizan los
nombres de los enums del modelo. La captura al paso se representa con una
coordenada como `e3`, o `null` si no existe. La estructura JSON se define en
DTO del adaptador `GameJson`, sin serializar directamente el mapa de `Board`.

### Errores

| HTTP | `error` | Situacion |
| --- | --- | --- |
| 400 | `INVALID_REQUEST` | JSON mal formado o con una estructura incompatible. |
| 400 | `INVALID_POSITION` | FEN ausente, vacio o que el lector no puede interpretar. |
| 404 | `GAME_NOT_FOUND` | No existe la partida solicitada. |
| 415 | `UNSUPPORTED_MEDIA_TYPE` | El POST o PUT no tiene tipo `application/json`. |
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
```

Las pruebas automatizadas se ejecutan con `mvn verify`. Incluyen:

- Creacion y consulta mediante puertos inyectados, sustituyendo el repositorio
  y el lector por dobles sin modificar los casos de uso.
- Captura de errores de lectura y almacenamiento.
- Peticiones HTTP reales contra Javalin en un puerto local asignado por el
  sistema: creacion, cabecera Location, consulta de las 32 piezas y el estado.
- Independencia entre partidas y respuestas 400, 404 y 415.
- Actualizacion y consulta posterior, conservacion del ID, repeticion de PUT,
  partida inexistente y preservacion de la posicion anterior ante errores.

Para las pruebas del frontend:

```shell
cd Frontend
node --test
```

Incluyen conversion a FEN, casos de uso con servicio simulado, peticiones del
adaptador HTTP, archivos estaticos y proxy. Ambas suites abren puertos locales
temporales y cierran sus servidores al terminar.

Comprobacion manual en el navegador: crear partida, elegir Ejemplo, guardar
posicion, recargar la pagina, abrir por ID y probar un FEN no interpretable.
Se ha comprobado este flujo con el backend real, giro e inspeccion de casillas,
sin errores de consola, y vistas de escritorio y movil sin desbordamiento
horizontal. Los servidores de esa comprobacion se cerraron al terminar.

El nucleo tambien se ha compilado por separado con classpath vacio: solo
depende de la biblioteca estandar de Java (`java.base`).

# Chess

Proyecto de salas de ajedrez organizado por servicios Maven. El proyecto raiz
agrega los modulos y centraliza la version de Java y de las dependencias.
Actualmente contiene el modulo `Game-Service`.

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
  la partida. `GetGameUseCase` busca por identificador. Ambos devuelven un
  `GameResult` con la partida o un `GameError`, sin codigos HTTP.
- `infrastructure.adapters`: lectores FEN, repositorio concurrente en memoria,
  generacion de identificadores UUID, DTO y conversion JSON con Gson, y servidor
  y controladores HTTP con Javalin.
- `Main`: punto de entrada que construye e inyecta los adaptadores y arranca el
  servidor. Los dos casos de uso comparten la misma instancia del repositorio.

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

Game Service permite crear y consultar partidas por HTTP. Usa Javalin para el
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
```

Las pruebas automatizadas se ejecutan con `mvn verify`. Incluyen:

- Creacion y consulta mediante puertos inyectados, sustituyendo el repositorio
  y el lector por dobles sin modificar los casos de uso.
- Captura de errores de lectura y almacenamiento.
- Peticiones HTTP reales contra Javalin en un puerto local asignado por el
  sistema: creacion, cabecera Location, consulta de las 32 piezas y el estado.
- Independencia entre partidas y respuestas 400, 404 y 415.

El nucleo tambien se ha compilado por separado con classpath vacio: solo
depende de la biblioteca estandar de Java (`java.base`).

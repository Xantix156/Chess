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
          Piece.java
          Position.java
          Rank.java
          Square.java
          State.java
        ports/
          BoardDeserializer.java
          StateDeserializer.java
          PositionDeserializer.java
        domain/
          package-info.java
        usecases/
          package-info.java
    infrastructure/
      adapters/
        FenBoardDeserializer.java
        FenPositionDeserializer.java
        FenStateDeserializer.java
```

- `architecture.application.model`: datos y estado de ajedrez. `Board` contiene
  las piezas y `State` las condiciones de juego. `Position` agrupa ambos y
  `Game` identifica una partida mediante un `String id` y su posicion actual.
- `architecture.application.ports`: contratos para interactuar con el nucleo.
- `architecture.application.domain`: reglas y operaciones de ajedrez, como los
  movimientos de las piezas. El paquete esta reservado; sus reglas estan
  pendientes de implementar.
- `architecture.application.usecases`: coordinacion de cada operacion mediante
  el dominio y los puertos, y gestion de sus errores recuperables. El paquete
  esta reservado; los casos de uso estan pendientes de implementar.
- `infrastructure.adapters`: lectura de los formatos externos. Los lectores FEN
  implementan los puertos y construyen objetos del dominio.
- `Main`: punto de entrada y lugar de composicion de la aplicacion. De momento
  conserva el ejemplo de igualdad entre casillas.

Todo `architecture.application` es el nucleo: solo usa sus propios tipos y la
biblioteca estandar de Java. No debe depender de Javalin, Gson, persistencia,
interfaces visuales ni implementaciones de `infrastructure`.

Los casos de uso recibiran sus puertos por constructor. Los adaptadores pueden
depender de los contratos y modelos del nucleo; el nucleo no depende de ellos.
Los controladores Javalin, la conversion JSON con Gson y la persistencia
perteneceran a `infrastructure.adapters`. Las dependencias Maven de estas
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

Para ejecutar el ejemplo actual despues de compilar:

```shell
java -cp Game-Service/target/classes software.ulpgc.chess.Main
```

La salida esperada es `false` y `true`: las dos casillas son objetos distintos
con los mismos valores.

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

Javalin y Gson estan declarados en Game Service; sus versiones se gestionan en
el POM padre. Todavia no hay servidor HTTP, rutas, base de datos ni casos de
uso de partidas. `Game` recibe su identificador por constructor; su generacion
y almacenamiento se implementaran con los casos de uso y la persistencia.
Los lectores asumen entradas validas y `Board.move` solo traslada la
pieza, sin validar reglas ni actualizar `State`.

Matches, Players, autenticacion y registro se incorporaran como servicios
cuando se implementen sus responsabilidades y contratos de comunicacion.

# Matches Service

Base del servicio de encuentros de ajedrez. Relaciona una partida de Game Service
con dos perfiles de Players Service, indicando quien juega con blancas y quien
con negras. Game Service conserva el tablero, las reglas y el historial.

Esta primera etapa contiene el nucleo y sus pruebas. Los adaptadores HTTP,
SQLite y las llamadas a los otros servicios quedan para el siguiente paso.

## Estructura hexagonal

```text
src/main/java/software/ulpgc/matches/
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
Los colores quedan establecidos por la entrada del caso de uso.

Los identificadores se conservan exactamente como se reciben. Esta fase valida
que esten presentes y que los participantes sean distintos; la comprobacion de
su existencia real en los otros servicios se incorporara al implementar esa
comunicacion. El nucleo no consulta las bases de datos de los demas servicios.

## Puertos y casos de uso

`MatchRepository` define el guardado y la consulta por ID del encuentro.
Su contrato de guardado requiere rechazar una partida ya vinculada a otro
encuentro mediante `DuplicateMatchGameException`. El futuro adaptador debe
garantizar esa unicidad de forma atomica. `MatchIdGenerator` proporciona el ID
propio del encuentro.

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

El doble de repositorio esta en `src/test`, no forma parte del codigo de
produccion y no modifica las bases de datos del proyecto. Esta etapa se prueba
mediante JUnit; el servidor y su `Main` se incorporaran con infraestructura.

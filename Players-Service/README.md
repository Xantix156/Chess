# Players Service

Modulo de perfiles de jugadores: modelo, puertos, casos de
uso y adaptadores HTTP y SQLite. Permite la creacion, consulta y cambio de nombre
del perfil, conservando su ID y fecha de creacion. Se compila como modulo del
proyecto Maven Chess con JDK 25.

El `Main` independiente usa SQLite en `db/sqlite/players.db` y escucha por
defecto en el puerto 7071. Game Service sirve el tablero en el puerto 7070.

## Arquitectura hexagonal

```text
src/main/java/software/ulpgc/players/
  Main.java
  architecture/application/
    Operation.java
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
No se ha incorporado todavia el calculo de puntuaciones a partir de resultados
de partidas ni un endpoint publico para cambiar el elo.

Los casos de uso implementan `Operation<I, O>`, usan puertos inyectados y
devuelven `PlayerResult` con un perfil o `PlayerError`. No conocen HTTP, Gson
ni SQLite. `PlayerRepository` define guardado, consulta por ID o nombre y
actualizacion; `PlayerIdGenerator` permite sustituir UUID en las pruebas.

Javalin, Gson, las rutas, los DTO y los codigos HTTP pertenecen a infraestructura.
`PlayerHttpServer` recibe las operaciones por constructor, de modo que puede
verificarse con SQLite o con un doble. Los dobles de
repositorio estan exclusivamente en `src/test` y no se incluyen en el JAR.

Registro, autenticacion y comunicacion con otros servicios quedan pendientes.
Este modulo no gestiona credenciales, correos ni sesiones.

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
No modifican la base de datos del proyecto.

Con Players Service en marcha, crear y consultar desde PowerShell:

```powershell
$body = @{ name = "Ana" } | ConvertTo-Json
Invoke-RestMethod -Method Post -Uri "http://127.0.0.1:7071/players" -ContentType "application/json" -Body $body
Invoke-RestMethod -Uri "http://127.0.0.1:7071/players?name=Ana"
```

Repetir el POST devuelve 409; reiniciar el servicio y repetir el GET recupera
el mismo perfil con su puntuacion.

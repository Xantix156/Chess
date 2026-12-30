# Players Service

Primera version del modulo de perfiles de jugadores: modelo, puertos, casos de
uso y adaptadores HTTP. Permite definir la creacion, consulta y cambio de nombre
del perfil, conservando su ID y fecha de creacion. Se compila como modulo del
proyecto Maven Chess con JDK 25.

Todavia no incorpora adaptadores de almacenamiento ni un `Main` ejecutable.
La implementacion de base de datos y el arranque se incorporaran en otro paso.
Game Service mantiene su funcionamiento y sirve el tablero en el puerto 7070.

## Arquitectura hexagonal

```text
src/main/java/software/ulpgc/players/
  architecture/application/
    Operation.java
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
      UpdatePlayerUseCase.java
  infrastructure/adapters/
    UuidPlayerIdGenerator.java
    PlayerHttpServer.java
    PlayerHttpController.java
    PlayerHttpRequest.java
    PlayerHttpResponse.java
    PlayerJson.java
```

El nucleo solo utiliza Java estandar. `Player` es inmutable y contiene ID,
nombre visible y fecha de creacion. `PlayerName` recorta los extremos del nombre,
limita su longitud a entre 1 y 50 caracteres Unicode y rechaza caracteres de
control. Los nombres pueden repetirse: el ID distingue los perfiles.

Los casos de uso implementan `Operation<I, O>`, usan puertos inyectados y
devuelven `PlayerResult` con un perfil o `PlayerError`. No conocen HTTP, Gson
ni el futuro almacenamiento. `PlayerRepository` define guardado, consulta y
actualizacion; `PlayerIdGenerator` permite sustituir UUID en las pruebas.

Javalin, Gson, las rutas, los DTO y los codigos HTTP pertenecen a infraestructura.
`PlayerHttpServer` recibe las operaciones por constructor, de modo que puede
verificarse sin decidir todavia como almacenar los perfiles. Los dobles de
repositorio estan exclusivamente en `src/test` y no se incluyen en el JAR.

Registro, autenticacion y comunicacion con otros servicios quedan pendientes.
Este modulo no gestiona credenciales, correos ni sesiones.

## Contrato HTTP

Los adaptadores registran las rutas siguientes con y sin el prefijo `/api`.
Solo se arrancan durante las pruebas hasta incorporar el repositorio concreto.
Los cuerpos de POST y PUT requieren `application/json`.

| Metodo | Ruta | Resultado |
| --- | --- | --- |
| POST | `/players` | Crea un perfil y devuelve `201 Created`. |
| GET | `/players/{id}` | Devuelve el perfil con `200 OK`. |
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
  "createdAt": "2026-10-27T10:00:00Z"
}
```

POST incluye `Location: /players/{id}` o `/api/players/{id}`. PUT no crea un perfil
ausente y repetirlo con el mismo nombre conserva el ID y la fecha de creacion.
Los campos adicionales del cuerpo no cambian la identidad del perfil.

| HTTP | Error | Significado |
| --- | --- | --- |
| 400 | `INVALID_NAME` | Nombre ausente, vacio, demasiado largo o con caracteres de control. |
| 400 | `INVALID_REQUEST` | JSON invalido, cuerpo distinto de un objeto o `name` de otro tipo. |
| 404 | `PLAYER_NOT_FOUND` | Perfil inexistente. |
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
variantes de rutas y respuestas HTTP 400, 404, 415 y 500. No requieren archivos
de perfiles ni una base de datos.

# Authentication Service

Servicio independiente de Game Service y Players Service. Contiene el nucleo
del inicio de sesion y, en esta segunda etapa, los adaptadores de consulta de
cuentas en SQLite y verificacion de contrasenas Argon2id.

Todavia no tiene `Main`, endpoints HTTP, alta de cuentas, sesiones ni tokens.
Se comprueba mediante pruebas que conectan el caso de uso con ambos adaptadores.

## Estructura hexagonal

```text
src/main/java/software/ulpgc/authentication/
  architecture/application/
    Operation.java
    model/
      Username.java
      Identity.java
      Account.java
      AuthenticationError.java
      AuthenticationResult.java
    ports/
      AccountRepository.java
      PasswordVerifier.java
    usecases/
      LoginUseCase.java
  infrastructure/adapters/
    Argon2PasswordVerifier.java
    persistence/
      SqliteAccountRepository.java
      SqliteDatabase.java
      AccountSql.java
      SqliteAccountSchema.java
src/main/resources/sql/accounts.sql
```

`architecture` solo importa Java estandar y clases del propio nucleo.
Password4j y SQLite JDBC pertenecen exclusivamente a infraestructura. El modulo
no depende de las clases ni de la base de datos de Players Service.

## Nucleo de autenticacion

`Username` recorta los extremos del nombre, admite entre 1 y 50 caracteres
Unicode y rechaza caracteres de control. Conserva mayusculas y acentos.
`Identity` contiene el identificador de cuenta y el nombre de usuario.
`Account` agrupa esa identidad y un hash almacenado; su `toString()` oculta el hash.
El perfil y el elo pertenecen a Players Service. La relacion entre cuenta y
perfil se concretara con registro.

`AccountRepository` define la busqueda de una cuenta por nombre. Sigue siendo
un puerto de lectura; no tiene operaciones para crear cuentas.
`PasswordVerifier` define la comprobacion de una contrasena contra su hash.

`LoginUseCase` recibe los puertos por constructor y realiza este recorrido:

1. Comprueba los campos de entrada y normaliza el nombre de usuario.
2. Busca la cuenta mediante `AccountRepository`.
3. Si existe, delega la comprobacion en `PasswordVerifier`.
4. Devuelve la identidad o un error mediante `AuthenticationResult`.

La contrasena recibida no se recorta ni transforma. Las reglas de alta se
definiran al abordar registro; para login se rechazan valores ausentes o vacios.
El resultado correcto solo contiene `Identity`, sin contrasena ni hash. No crea
una sesion ni acredita peticiones HTTP posteriores.

| Error | Situacion |
| --- | --- |
| `INVALID_INPUT` | Nombre invalido o contrasena ausente o vacia. |
| `INVALID_CREDENTIALS` | Cuenta inexistente o contrasena incorrecta. |
| `INTERNAL_ERROR` | Fallo de almacenamiento o hash almacenado incompatible o danado. |

La cuenta ausente y la contrasena incorrecta devuelven el mismo resultado. La
uniformidad de tiempos y los controles de los futuros endpoints siguen
pendientes; todavia no se expone el login en red.

## Adaptadores

`Argon2PasswordVerifier` implementa `PasswordVerifier` mediante Password4j 1.8.4.
Acepta hashes Argon2id y obtiene sus parametros y salt del valor almacenado
mediante la biblioteca. No implementa algoritmos criptograficos propios ni
genera hashes nuevos. Un hash incompatible o danado provoca un error interno
en el caso de uso; no se intenta comparar como texto plano.

`SqliteAccountRepository` implementa `AccountRepository`. `open(Path)` crea el
directorio y la tabla si faltan, y comprueba los nombres y tipos de las columnas
esperadas. No migra tablas existentes ni verifica todas sus restricciones.
`findByUsername` realiza una consulta preparada y devuelve la cuenta o un
`Optional` vacio. La comparacion distingue mayusculas y acentos.

`SqliteDatabase` abre y cierra las conexiones, configura una espera de bloqueo
de cinco segundos y convierte errores SQL en excepciones de infraestructura.
`AccountSql` contiene la consulta y la conversion de filas al modelo.
`SqliteAccountSchema` carga y aplica el recurso `sql/accounts.sql`.

La tabla `accounts` contiene `id`, `username` y `password_hash`. El identificador
y el nombre son unicos; todos los campos son obligatorios. La base guarda
hashes, nunca debe recibir contrasenas en texto plano. La restriccion SQL
comprueba que el hash no este vacio; la validacion de su formato corresponde
al adaptador de verificacion.

Para la futura composicion del servicio, se usara una base propia, por ejemplo
`db/sqlite/authentication.db`, separada de `db/sqlite/players.db`:

```java
var accounts = SqliteAccountRepository.open(Path.of("db/sqlite/authentication.db"));
var passwords = new Argon2PasswordVerifier();
var login = new LoginUseCase(accounts, passwords);
```

Este fragmento muestra como conectar los adaptadores; no es todavia un comando
de arranque. Las pruebas usan bases temporales y no crean ni modifican las
bases del proyecto. No se incluyen cuentas de ejemplo ni credenciales por defecto.

## Verificacion y siguiente etapa

Desde la raiz, con JDK 25 y Maven:

```shell
mvn -pl Authentication-Service verify
mvn verify
```

En IntelliJ, recargar Maven despues de cambiar las dependencias y ejecutar las
pruebas del modulo. Las pruebas de infraestructura generan hashes con salt
aleatorio mediante Password4j e insertan cuentas solo en bases temporales.
Usan Argon2id con 19456 KiB, dos iteraciones, paralelismo uno y salida de 32 bytes;
tambien comprueban un hash con otros parametros para verificar su lectura.

Se comprueban contrasenas correctas e incorrectas, Unicode y espacios, salts
distintos, consultas con caracteres SQL, unicidad, reapertura de la base,
esquemas incompatibles, archivos corruptos y login con los adaptadores reales.

La siguiente etapa sera incorporar el acceso HTTP al login. Despues faltaran
sesiones y la integracion con registro, que necesitara generacion de hashes y
alta de cuentas. Antes de exponerlo habra que abordar limites de intentos y
uniformidad de las respuestas de autenticacion.

Referencias:
[Argon2 en Password4j](https://github.com/Password4j/password4j/wiki/Argon2),
[almacenamiento de contrasenas de OWASP](https://cheatsheetseries.owasp.org/cheatsheets/Password_Storage_Cheat_Sheet.html)
y [respuestas de autenticacion de OWASP](https://cheatsheetseries.owasp.org/cheatsheets/Authentication_Cheat_Sheet.html#authentication-responses).

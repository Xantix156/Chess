# Authentication Service

Primera etapa del servicio de autenticacion: modelo, puertos y caso de uso de
inicio de sesion. El modulo es independiente de Game Service y Players Service,
y su codigo de produccion solo depende de Java estandar.

Esta etapa se comprueba mediante pruebas. Todavia no tiene `Main`, servidor HTTP,
base de datos, verificador real de contrasenas, sesiones ni tokens.

## Estructura hexagonal

```text
src/main/java/software/ulpgc/authentication/architecture/application/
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
```

`Username` recorta los extremos del nombre, admite entre 1 y 50 caracteres
Unicode y rechaza caracteres de control. Conserva mayusculas y acentos. Es el
nombre de inicio de sesion de la identidad; el perfil y elo pertenecen a Players
Service. La relacion entre identidad y perfil se concretara con registro.

`Identity` contiene el identificador de cuenta y el nombre de usuario.
`Account` agrupa esa identidad y un hash almacenado de contrasena. El modelo
comprueba que haya un valor, pero todavia no comprueba el formato ni genera
hashes. Su `toString()` oculta ese dato.

`AccountRepository` define la busqueda de una cuenta por nombre. Esta primera
etapa necesita solo lectura; el alta de cuentas se abordara despues.
`PasswordVerifier` define la comprobacion de una contrasena contra el hash
almacenado. Ambos son interfaces, sin implementaciones de produccion.

`LoginUseCase` recibe los dos puertos por constructor y realiza este recorrido:

1. Comprueba los campos de entrada y normaliza el nombre de usuario.
2. Busca la cuenta mediante `AccountRepository`.
3. Si existe, delega la comprobacion en `PasswordVerifier`.
4. Devuelve la identidad o un error mediante `AuthenticationResult`.

La contrasena recibida se pasa al verificador sin recortarla ni transformarla.
En esta fase solo se rechazan contrasenas ausentes o vacias; las reglas de alta
de contrasenas se definiran al abordar registro. El `toString()` de la entrada
oculta las credenciales.

Un resultado correcto contiene exclusivamente `Identity`, sin el hash ni la
contrasena. No crea una sesion ni acredita peticiones HTTP posteriores.
`AuthenticationResult` exige que haya una identidad o un error, nunca ambos ni
ninguno.

| Error | Situacion |
| --- | --- |
| `INVALID_INPUT` | Nombre invalido o contrasena ausente o vacia. |
| `INVALID_CREDENTIALS` | Cuenta inexistente o verificacion de contrasena negativa. |
| `INTERNAL_ERROR` | Excepcion al acceder al repositorio o al verificador. |

El mismo error se utiliza para cuenta inexistente y contrasena incorrecta.
La uniformidad de tiempos y la proteccion de los futuros endpoints todavia no
se han implementado; esta etapa no expone un inicio de sesion en red.

Referencias para los siguientes adaptadores:
[respuestas de autenticacion de OWASP](https://cheatsheetseries.owasp.org/cheatsheets/Authentication_Cheat_Sheet.html#authentication-responses)
y [almacenamiento de contrasenas de OWASP](https://cheatsheetseries.owasp.org/cheatsheets/Password_Storage_Cheat_Sheet.html).

## Verificacion

Desde la raiz, con JDK 25 y Maven:

```shell
mvn -pl Authentication-Service verify
mvn verify
```

En IntelliJ, recargar Maven y ejecutar las pruebas del modulo Authentication-Service.
Los tests utilizan funciones como dobles de los dos puertos: no crean usuarios,
no guardan contrasenas, no calculan hashes ni arrancan servidores.

Se comprueban credenciales aceptadas y rechazadas por el doble, cuenta ausente,
entradas invalidas, preservacion de la contrasena recibida, fallos de los puertos,
invariantes del modelo y exclusion de credenciales en las representaciones de
texto. Las pruebas no sustituyen al futuro verificador real.

El siguiente bloque sera implementar el adaptador de verificacion con una
biblioteca establecida y el repositorio de cuentas. Despues se abordaran HTTP,
sesiones e integracion con registro.

# DriveAcademy Pro — Avance del proyecto por fases (SDD)

Actualizado el 01/12/2026 · Repositorio [xJohaaan/DriveAcademyPro](https://github.com/xJohaaan/DriveAcademyPro)

## Metodología SDD

DriveAcademy Pro se desarrolló con SDD (*Specification-Driven Development*, desarrollo guiado por especificaciones). Antes de escribir código se redacta una especificación técnica con el stack, la arquitectura, el modelo de datos, las rutas y la interfaz; después se implementa siguiendo esa especificación al pie de la letra y, por último, se comprueba con pruebas automáticas que se cumple.

Cada fase sigue el mismo ciclo:

1. **Especificar:** se definen los requisitos, las reglas obligatorias y los entregables.
2. **Implementar:** se escribe el código respetando la especificación.
3. **Verificar:** se ejecutan pruebas automáticas y se revisa la aplicación funcionando.
4. **Entregar:** se sube el resultado a GitHub con un commit.

Hasta ahora hay tres fases completadas:

| Fase | Objetivo | Commit | Fecha |
| --- | --- | --- | --- |
| 1. Autenticación multi-rol | Login, registro, control de acceso por rol y los 4 paneles | `d18c1ef` | 18/11/2026 |
| 2. Landing page y base de datos | Página pública de la escuela y modelo de datos completo en MySQL, desplegado en Railway | `b53b9af` | 24/11/2026 |
| 3. Producción, reglas de negocio y nuevo estilo | Sin datos precargados, reglas de agendamiento con saldo de horas, cierre de sesión corregido y estilo glass | `6320751` a `ee3e463` | 30/11/2026 – 01/12/2026 |

## Fase 1 — Autenticación multi-rol

La primera fase entregó el sistema de acceso: cada persona inicia sesión con su email y entra a un panel distinto según su rol. Se subió a GitHub en el commit `d18c1ef` ("Entrega DriveAcademy Pro", 18/11/2026).

### Especificación

La especificación SDD de esta fase definía:

- **Stack:** Java 17+, Spring Boot 3.x, Maven, Spring Web, Spring Data JPA, Spring Security, Thymeleaf y MySQL.
- **Regla de arquitectura:** sin capa `service`. Los controladores usan los repositorios directamente y el `UserDetailsService` es una lambda dentro de `SecurityConfig`.
- **Estructura de paquetes:** `config`, `controller`, `model` y `repository`.
- **Modelo:** las entidades `Rol` y `Usuario`, con contraseñas encriptadas con BCrypt.
- **Precarga:** 4 roles y 4 usuarios de prueba, uno por rol, con la contraseña `123456`.
- **Seguridad:** login por email, redirección según el rol, rutas protegidas, página 403 y logout.
- **Interfaz:** estilo neomorfismo oscuro (fondo `#1e2024`) con un color por rol.

### Lo implementado

| Requisito | Cómo quedó |
| --- | --- |
| Login por email | Formulario en `/login` con 4 botones de acceso rápido para la demostración |
| Redirección por rol | `CustomSuccessHandler` envía a `/admin`, `/recepcion`, `/instructor` o `/estudiante` + `/dashboard` |
| Control de acceso | `SecurityConfig` protege cada ruta con `hasRole`; un acceso no permitido muestra `/acceso-denegado` (403) |
| Registro | `POST /registro` crea estudiantes; rechaza emails repetidos y contraseñas de menos de 6 caracteres |
| Sin capa service | Los 5 controladores inyectan los repositorios por constructor |
| Precarga | `DataInitializer` crea los roles y los usuarios de prueba si la base está vacía |
| Interfaz | `neumorphism.css`, login, registro, 403 y los 4 paneles |

### Verificación

La clase `AutenticacionTests` comprueba la especificación con pruebas automáticas sobre una base H2 en memoria. Cubre la redirección de los 4 roles, la contraseña incorrecta, el acceso sin sesión, las páginas públicas, los 4 paneles, el bloqueo de un estudiante en el panel de admin, el registro y el email repetido.

## Fase 2 — Landing page y base de datos

La segunda fase convirtió el sistema de acceso en una plataforma completa para la escuela. Añadió una página pública y un modelo de datos que cubre la flota de vehículos, las clases prácticas y los pagos, con la base de datos MySQL alojada en Railway.

### Landing page

Se subió en el commit `b53b9af` ("Agregar landing publica clara con acceso al login", 24/11/2026), que añadió 741 líneas en 4 archivos:

- **`landing.html` (346 líneas):** página pública con el lema "¡Toma las riendas de la vía!" y secciones de inicio, servicios (cursos de conducción, convenios empresariales, servicios corporativos, motos y CDA, renovación y duplicados, exámenes médicos), categorías de licencia, el proceso en tres pasos, financiación, testimonios y contacto. Tiene un botón de acceso al login.
- **`neumorphism.css` (+390 líneas):** los estilos de la landing, que mantienen el mismo tema visual del resto de la aplicación.
- **`AuthController`:** la ruta `/` ahora muestra la landing en lugar de redirigir al login.
- **`AutenticacionTests`:** se añadió una prueba que comprueba que `/` carga la landing y tiene el enlace a `/login`.

### Base de datos

El modelo pasó de 2 tablas en la especificación de la Fase 1 a 5 tablas, que Hibernate crea a partir de las entidades:

| Tabla | Qué guarda | Relaciones |
| --- | --- | --- |
| `roles` | Los 4 roles del sistema | — |
| `usuarios` | Todas las personas: admin, recepcionistas, instructores y estudiantes | N:1 con `roles` |
| `vehiculos` | Inventario de la flota: placa única, marca, modelo, tipo de caja y estado (`DISPONIBLE` o `MANTENIMIENTO`) | — |
| `clases_practicas` | Fecha y hora, tema, estado (`PROGRAMADA`, `COMPLETADA` o `CANCELADA`), calificación de 1 a 5 y observaciones | N:1 con estudiante, instructor y vehículo |
| `pagos_matricula` | Concepto, monto, horas incluidas y fecha | N:1 con el estudiante y con la recepcionista que registró el pago |

Sobre este modelo, los paneles pasaron de solo mostrar información a permitir operaciones:

- **Administrador:** registra vehículos, los pasa a mantenimiento o los vuelve a dejar disponibles, y crea empleados.
- **Recepcionista:** registra pagos y asigna clases.
- **Instructor:** califica sus clases.
- **Estudiante:** agenda y cancela sus clases.

Al agendar, el sistema impide los cruces de horario de vehículos e instructores. Al arrancar, la precarga también crea 3 vehículos: DAP-101, DAP-202 y DAP-303.

### Despliegue en Railway

La aplicación y la base de datos MySQL están desplegadas en Railway. Para eso, `application.properties` lee la conexión de variables de entorno (`DB_URL`, `DB_USER`, `DB_PASSWORD` y `PORT`), así que no hay credenciales escritas en el código. Con `ddl-auto=update`, Hibernate crea y actualiza las tablas en la base de Railway al arrancar.

El código del nuevo modelo de datos y de la configuración para Railway ya estaba en el primer commit (`d18c1ef`), junto con la Fase 1. El segundo commit solo añadió la landing.

## Fase 3 — Producción, reglas de negocio y nuevo estilo

La tercera fase dejó la aplicación lista para usarse de verdad: sin cuentas de prueba ni datos precargados, con reglas que impiden agendar clases inválidas y con un nuevo estilo visual. Se hizo entre el 30/11/2026 y el 01/12/2026 en 4 commits, todos desplegados en Railway.

### Especificación

La especificación SDD de esta fase definía:

- **Sin datos precargados:** ninguna clase crea usuarios de prueba, vehículos ni registros. Todo lo crea el administrador desde su panel.
- **Administrador desde variables de entorno:** la única cuenta inicial se crea con `ADMIN_EMAIL`, `ADMIN_PASSWORD` (mínimo 8 caracteres) y `ADMIN_NOMBRE`, configuradas en Railway y no en el código.
- **Reglas de agendamiento:** cada clase dura 1 hora, debe ser en el futuro, el instructor debe enseñar la categoría de licencia del estudiante y no puede haber cruces de horario.
- **Saldo de horas:** un estudiante solo agenda si tiene horas pagadas disponibles; cancelar una clase devuelve la hora.
- **Cierre de sesión robusto:** cerrar sesión debe funcionar aunque la sesión haya expirado.
- **Interfaz:** estilo glassmorphism combinado con liquid glass en toda la aplicación, con la paleta de colores de la landing.

### Lo implementado

| Requisito | Cómo quedó |
| --- | --- |
| Sin usuarios de prueba | Se quitaron los 4 botones de acceso rápido del login y el archivo `login.js` |
| Sin datos precargados | `DataInitializer` solo crea al administrador; ya no crea vehículos ni usuarios. Cada rol se crea al registrar su primer usuario |
| Administrador seguro | Se crea con las variables de entorno de Railway; si `ADMIN_PASSWORD` cambia, la clave se actualiza al arrancar |
| Usuarios desde el admin | El admin crea instructores, recepcionistas y estudiantes; un instructor debe tener categoría de licencia |
| Cruces de horario | `ClasePracticaRepository` busca clases que se solapen en una ventana de 1 hora para el vehículo, el instructor y el estudiante (antes solo detectaba la misma hora exacta) |
| Fecha y categoría | Se rechazan fechas pasadas y los instructores de otra categoría; el estudiante solo ve instructores de su categoría |
| Saldo de horas | Horas disponibles = horas pagadas − clases programadas o completadas. Se muestra en el panel del estudiante y junto a cada estudiante en recepción |
| Recepción | Al asignar una clase aplica las mismas reglas que el estudiante; al registrar un pago muestra el saldo nuevo |
| Zona horaria | La aplicación usa la hora de Colombia (`America/Bogota`), porque Railway trabaja en UTC |
| Cierre de sesión | Se corrigió el error 405 que salía al cerrar sesión con la sesión vencida; un formulario enviado con la sesión vencida lleva al login con el aviso "Tu sesión expiró" |
| Nuevo estilo | `glass.css` reemplaza a `neumorphism.css`: tarjetas de vidrio translúcido con borde brillante, botones tipo píldora y fondo de manchas de color. Aplica a la landing, login, registro, 403 y los 4 paneles, con la paleta de la landing y un color por rol |

Los cambios están en los commits `6320751`, `32de31c`, `3a76de4` y `ee3e463` (detalle en el historial).

### Verificación

Las pruebas automáticas pasaron de 11 a 26, todas sobre bases H2 en memoria:

| Clase de prueba | Pruebas | Qué comprueba |
| --- | --- | --- |
| `AutenticacionTests` | 13 | Login y redirección de los 4 roles, rutas protegidas, registro, que el login no muestra usuarios de prueba y el cierre de sesión con la sesión vencida |
| `AgendamientoTests` | 10 | Clase válida, fechas pasadas, otra categoría, sin horas, saldo agotado, cruce de 30 minutos con el mismo vehículo, cruce del instructor, cancelar devuelve la hora, recepción con las mismas reglas y creación de usuarios desde el admin |
| `ModoProduccionTests` | 3 | Que al arrancar solo existe el administrador configurado, que no hay vehículos ni otros roles precargados y que la clave del admin se actualiza |

Además se revisó el nuevo estilo con la aplicación funcionando y datos reales de cada rol, en computador y en celular.

### Despliegue

Railway se volvió a crear con una base MySQL nueva y vacía, enlazada al repositorio de GitHub: cada push a `main` despliega la aplicación. En el servicio de la app se configuraron `DB_URL`, `DB_USER`, `DB_PASSWORD`, `ADMIN_EMAIL`, `ADMIN_PASSWORD` y `ADMIN_NOMBRE`. Después de cada commit se comprobó en [driveacademypro-production.up.railway.app](https://driveacademypro-production.up.railway.app) que la landing, el login y el registro cargan, que el panel de admin exige sesión y que el cierre de sesión funciona.

## Historial de commits

El repositorio [xJohaaan/DriveAcademyPro](https://github.com/xJohaaan/DriveAcademyPro) tiene 6 commits de código en la rama `main`.

| Fecha | Commit | Fase | Mensaje | Cambios |
| --- | --- | --- | --- | --- |
| 01/12/2026 10:20 | `ee3e463` | 3 | Nuevo estilo glassmorphism + liquid glass con la paleta de la landing | 10 archivos, +393 / −232 líneas |
| 01/12/2026 00:07 | `3a76de4` | 3 | Corrige error 405 al cerrar sesión con la sesión expirada | 4 archivos, +35 / −2 líneas |
| 30/11/2026 21:57 | `32de31c` | 3 | Reglas de agendamiento, saldo de horas y sin datos precargados | 13 archivos, +439 / −101 líneas |
| 30/11/2026 21:00 | `6320751` | 3 | Quitar usuarios de prueba y crear el administrador desde variables de entorno | 7 archivos, +176 / −73 líneas |
| 24/11/2026 14:00 | `b53b9af` | 2 | Agregar landing publica clara con acceso al login | 4 archivos, +741 / −1 líneas |
| 18/11/2026 17:58 | `d18c1ef` | 1 (y modelo de la 2) | Entrega DriveAcademy Pro | 40 archivos, +3.263 líneas |

## Estado actual

Las tres fases están terminadas y desplegadas en Railway. El proyecto tiene 33 archivos de código (unas 4.400 líneas): 5 entidades, 5 repositorios, 5 controladores, 8 vistas, una hoja de estilos y 26 pruebas automáticas. La base de Railway arranca vacía, salvo el administrador: el admin crea los vehículos y los usuarios, recepción registra pagos y asigna clases, el estudiante agenda según su saldo de horas y el instructor califica.

## Inventario del proyecto

El código está en `src/` y suma 33 archivos y 4.439 líneas al 01/12/2026. El paquete base es `com.driveacademy.pro`.

| Archivo | Paquete o carpeta | Líneas | Función |
| --- | --- | --- | --- |
| `DriveAcademyProApplication` | raíz | 18 | Arranca Spring Boot y fija la zona horaria `America/Bogota` |
| `SecurityConfig` | `config` | 84 | Rutas por rol, login, logout, BCrypt y el `UserDetailsService` como lambda |
| `CustomSuccessHandler` | `config` | 43 | Envía a cada rol a su panel al iniciar sesión |
| `DataInitializer` | `config` | 67 | Crea solo al administrador con las variables de entorno |
| `AuthController` | `controller` | 119 | Landing, login, registro y acceso denegado |
| `AdminController` | `controller` | 166 | Vehículos y creación de usuarios |
| `RecepcionController` | `controller` | 185 | Pagos, saldos y asignación de clases |
| `EstudianteController` | `controller` | 171 | Agendar y cancelar clases con validación de saldo y cruces |
| `InstructorController` | `controller` | 85 | Calificar clases |
| `Usuario` | `model` | 120 | Entidad de personas |
| `ClasePractica` | `model` | 140 | Entidad de clases (duración 1 hora) |
| `PagoMatricula` | `model` | 111 | Entidad de pagos |
| `Vehiculo` | `model` | 94 | Entidad de la flota |
| `Rol` | `model` | 57 | Entidad de roles |
| 5 repositorios | `repository` | 132 | Consultas a la base (ver abajo) |
| `landing.html` | `templates` | 346 | Página pública |
| `admin-dashboard.html` | `templates` | 254 | Panel del administrador |
| `recepcion-dashboard.html` | `templates` | 238 | Panel de recepción |
| `estudiante-dashboard.html` | `templates` | 186 | Panel del estudiante |
| `instructor-dashboard.html` | `templates` | 149 | Panel del instructor |
| `registro.html`, `login.html`, `acceso-denegado.html` | `templates` | 144 | Registro, login y página 403 |
| `glass.css` | `static/css` | 1.035 | Estilo glassmorphism + liquid glass |
| `application.properties` | `resources` | 18 | Conexión a MySQL y administrador desde variables de entorno |
| 3 clases de prueba + `application.properties` | `src/test` | 477 | 26 pruebas automáticas sobre H2 |

Fuera de `src/` están `pom.xml` (dependencias de Maven) y los archivos de configuración de Spring Tools.

### Entidades

| Entidad | Tabla | Atributos |
| --- | --- | --- |
| `Rol` | `roles` | id, nombre (`ROLE_ADMIN`, `ROLE_RECEPCIONISTA`, `ROLE_INSTRUCTOR`, `ROLE_ESTUDIANTE`) |
| `Usuario` | `usuarios` | id, nombreCompleto, email (único), password (BCrypt), licenciaCategoria, activo, rol |
| `Vehiculo` | `vehiculos` | id, placa (única), marca, modelo, tipoCaja, estado (`DISPONIBLE` o `MANTENIMIENTO`) |
| `ClasePractica` | `clases_practicas` | id, estudiante, instructor, vehículo, fechaHora, tema, estado (`PROGRAMADA`, `COMPLETADA` o `CANCELADA`), calificación, observaciones |
| `PagoMatricula` | `pagos_matricula` | id, estudiante, registradoPor, concepto, monto, horasIncluidas, fechaPago |

### Repositorios

| Repositorio | Consultas propias |
| --- | --- |
| `RolRepository` | Buscar un rol por nombre |
| `UsuarioRepository` | Buscar por email, comprobar si un email existe, contar por rol y por estado activo, listar por rol |
| `VehiculoRepository` | Comprobar si una placa existe, listar por estado, contar por estado |
| `ClasePracticaRepository` | `vehiculoOcupado`, `instructorOcupado` y `estudianteOcupado` (cruces en una ventana de 1 hora), contar clases de un estudiante por estado, listar por estudiante o instructor |
| `PagoMatriculaRepository` | Total recaudado, horas pagadas por un estudiante, listar pagos |

### Rutas

| Controlador | Rutas | Quién entra |
| --- | --- | --- |
| `AuthController` | `GET /`, `GET /login`, `GET` y `POST /registro`, `/acceso-denegado` | Público |
| `AdminController` | `GET /admin/dashboard`, `POST /admin/vehiculos/guardar`, `POST /admin/vehiculos/{id}/estado`, `POST /admin/usuarios/guardar` | Administrador |
| `RecepcionController` | `GET /recepcion/dashboard`, `POST /recepcion/pagos/guardar`, `POST /recepcion/clases/asignar` | Recepcionista |
| `EstudianteController` | `GET /estudiante/dashboard`, `POST /estudiante/clases/agendar`, `POST /estudiante/clases/{id}/cancelar` | Estudiante |
| `InstructorController` | `GET /instructor/dashboard`, `POST /instructor/clases/{id}/calificar` | Instructor |

Spring Security añade `POST /login` y `POST /logout`.

# Gestión de Eventos — API REST Segura con JWT, Flyway y OpenAPI

API REST en Spring Boot 4.0.5 (Java 25, Gradle 9.1) para gestionar eventos, organizadores y participantes con autenticación stateless mediante JWT (`jjwt 0.12.5`), autorización por roles (`PARTICIPANTE` y `ORGANIZADOR`), revocación persistente de tokens por `jti`, CORS para cliente Angular, migraciones reproducibles con Flyway y contrato OpenAPI 3.1 versionado.

## 1. Arquitectura de seguridad aplicada

- **Autenticación JWT stateless**: tokens firmados con HMAC-SHA256 (`HS256`) que incluyen `sub` (username), `roles`, `iat`, `exp` y `jti` (UUID único).
- **Contraseñas**: almacenadas exclusivamente como hash BCrypt (`BCryptPasswordEncoder`). Nunca se devuelven en respuestas HTTP.
- **Revocación de tokens (`POST /auth/logout`)**: al cerrar sesión, el `jti` del token y su fecha de expiración se guardan en la tabla `revoked_tokens`. El filtro `JwtAuthenticationFilter` rechaza inmediatamente cualquier token revocado con `401 Unauthorized`.
- **Roles y autorización**:
  - `PARTICIPANTE`: acceso autenticado de lectura (`GET`) a `/api/v1/eventos`, `/api/v1/organizadores`, `/api/v1/participantes`, además de `/auth/me` y `/auth/logout`.
  - `ORGANIZADOR`: todo lo anterior más operaciones de escritura (`POST`, `PUT`, `PATCH`, `DELETE`) sobre `/api/v1/**`.
- **Errores unificados**: tanto el `@RestControllerAdvice` (`ApiExceptionHandler`) como `AuthenticationEntryPoint` (401) y `AccessDeniedHandler` (403) devuelven el esquema uniforme `ApiError`.

### Matriz de rutas públicas y protegidas

| Ruta | Métodos | Acceso |
| --- | --- | --- |
| `/auth/register`, `/auth/login` | `POST` | Público |
| `/api-docs/**` | `GET` | Público |
| `/**` | `OPTIONS` | Público (CORS preflight) |
| `/auth/me` | `GET` | Autenticado (cualquier rol) |
| `/auth/logout` | `POST` | Autenticado (cualquier rol) |
| `/api/v1/eventos/**`, `/api/v1/organizadores/**`, `/api/v1/participantes/**` | `GET` | `PARTICIPANTE` o `ORGANIZADOR` |
| `/api/v1/eventos/**`, `/api/v1/organizadores/**`, `/api/v1/participantes/**` | `POST`, `PUT`, `PATCH`, `DELETE` | Solo `ORGANIZADOR` |

## 2. Cómo arrancar la API y ejecutar pruebas

Requisitos: **JDK 25**. Usa siempre el wrapper de Gradle incluido:

```bash
# Ejecutar toda la suite de pruebas (unitarias, integración JWT/CORS, Flyway y conformidad OpenAPI)
./gradlew test        # En Windows PowerShell: .\gradlew.bat test

# Arrancar en perfil desarrollo (H2 en memoria + Flyway + datos de ejemplo)
./gradlew bootRun --args='--spring.profiles.active=dev --server.address=127.0.0.1'
```

En Windows PowerShell:

```powershell
.\gradlew.bat test
.\gradlew.bat bootRun --args='--spring.profiles.active=dev --server.address=127.0.0.1'
```

### Usuarios demo en perfil `dev`

El `DataInitializer` crea dos cuentas de prueba locales cuando la tabla `usuarios` está vacía (solo en perfil `dev`, nunca en producción):
- Usuario con rol `ORGANIZADOR`: `organizador_demo` / `organizador@demo.local`
- Usuario con rol `PARTICIPANTE`: `participante_demo` / `participante@demo.local`

*(Consulta [DataInitializer.java](src/main/java/daw2a/gestioneventos/config/DataInitializer.java) si necesitas revisar las credenciales ficticias de desarrollo local).*

## 3. Configuración CORS (cliente Angular)

CORS está configurado en `SecurityConfig#corsConfigurationSource()` y parametrizado mediante la propiedad `app.cors.allowed-origins` (por defecto `http://localhost:4200,http://127.0.0.1:4200` en `dev`/`test`, y variable de entorno `CORS_ALLOWED_ORIGINS` en `prod`):

- **Orígenes permitidos**: lista explícita (sin `*`).
- **Métodos**: `GET`, `POST`, `PUT`, `PATCH`, `DELETE`, `OPTIONS`.
- **Headers permitidos**: `Authorization`, `Content-Type`, `Accept`, `Origin`, `X-Requested-With`.
- **Headers expuestos**: `Authorization`.
- **Preflight**: `OPTIONS /**` permitido sin autenticación.

## 4. Endpoints de autenticación (`/auth`)

### `POST /auth/register`

```json
{
  "username": "ana_org",
  "email": "ana@example.com",
  "password": "<password-min-8-caracteres>",
  "rol": "ORGANIZADOR"
}
```

Respuesta `201 Created`:

```json
{
  "token": "<jwt-firmado>",
  "tokenType": "Bearer",
  "expiresAt": "2026-12-14T13:30:00Z",
  "usuario": {
    "id": 1,
    "username": "ana_org",
    "email": "ana@example.com",
    "rol": "ORGANIZADOR"
  }
}
```

### `POST /auth/login`

```json
{
  "username": "ana_org",
  "password": "<password>"
}
```

Respuesta `200 OK`: mismo objeto `AuthResponseDTO` con nuevo JWT y `jti` único.

### `GET /auth/me`

Cabecera obligatoria:

```http
Authorization: Bearer <token>
```

Respuesta `200 OK`:

```json
{
  "id": 1,
  "username": "ana_org",
  "email": "ana@example.com",
  "rol": "ORGANIZADOR"
}
```

### `POST /auth/logout`

Cabecera obligatoria: `Authorization: Bearer <token>`.

Respuesta `200 OK`:

```json
{
  "message": "Sesión cerrada correctamente"
}
```

Cualquier petición posterior con ese token devolverá `401 Unauthorized`.

## 5. Persistencia reproducible con Flyway y perfiles

- `src/main/resources/db/migration/V1__esquema_inicial.sql`: crea secuencias y tablas `organizador`, `evento` y `participante`.
- `src/main/resources/db/migration/V2__seguridad_usuarios_y_tokens.sql`: crea secuencia y tablas `usuarios` y `revoked_tokens`.
- En `dev`, `test` y `prod`, **Flyway** construye y versiona el esquema (`spring.flyway.enabled=true`) y Hibernate únicamente valida (`spring.jpa.hibernate.ddl-auto=validate`). En producción nunca se permite `create`, `create-drop` ni `update`.
- En `prod`, las credenciales de PostgreSQL (`DB_URL`, `DB_USERNAME`, `DB_PASSWORD`) y el secreto JWT (`JWT_SECRET`) se inyectan exclusivamente por variables de entorno.

## 6. Contrato OpenAPI versionado

El contrato OpenAPI 3.1 se versiona junto al código en [`src/main/resources/static/api-docs/gestioneventos-v1.yaml`](src/main/resources/static/api-docs/gestioneventos-v1.yaml) y se contrasta automáticamente mediante `OpenApiContractConformityTest` con MockMvc.

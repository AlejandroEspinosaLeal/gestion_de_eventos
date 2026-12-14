# Informe de Entrega — API REST de Gestión de Eventos (Seguridad JWT, Flyway y OpenAPI)

## 1. Decisiones de diseño

1. **Seguridad stateless con JWT (`jjwt 0.12.5`)**:
   - Se desactiva la gestión de sesión HTTP (`SessionCreationPolicy.STATELESS`) y CSRF (API REST consumida por cliente SPA Angular mediante cabecera `Authorization: Bearer <token>`).
   - Cada JWT firmado con `HS256` contiene `sub` (username), `roles` (`ROLE_PARTICIPANTE` o `ROLE_ORGANIZADOR`), `iat`, `exp` y `jti` (UUID único).
   - Las contraseñas se almacenan hasheadas con `BCryptPasswordEncoder` y nunca se serializan en DTOs de respuesta.
2. **Revocación persistente de tokens en `POST /auth/logout`**:
   - En lugar de depender únicamente del cliente o de memoria volátil, se añade la tabla `revoked_tokens (jti, expires_at)` gestionada por `TokenRevocationService`.
   - `JwtAuthenticationFilter` verifica firma, expiración y ausencia del `jti` en `revoked_tokens` en cada petición.
3. **Autorización granular por roles**:
   - Públicos: `POST /auth/register`, `POST /auth/login`, `OPTIONS /**`, `/api-docs/**`.
   - Autenticados (`PARTICIPANTE` y `ORGANIZADOR`): `GET /auth/me`, `POST /auth/logout` y todas las operaciones `GET /api/v1/**`.
   - Exclusivos de `ORGANIZADOR`: `POST`, `PUT`, `PATCH` y `DELETE` sobre `/api/v1/**`.
4. **CORS específico para Angular**:
   - Configurado mediante `CorsConfigurationSource` en `SecurityConfig` con orígenes parametrizables (`app.cors.allowed-origins`, por defecto `http://localhost:4200,http://127.0.0.1:4200`), sin comodín `*`, permitiendo `Authorization` y `Content-Type`, y rechazando orígenes no autorizados.
5. **DTOs y manejo homogéneo de errores (`ApiError`)**:
   - Ningún controlador expone entidades JPA (`Usuario`, `Evento`, `Organizador`, `Participante`).
   - Todos los endpoints de escritura validan sus payloads con `@Valid`.
   - `ApiExceptionHandler` (`@RestControllerAdvice`), `AuthenticationEntryPoint` (401) y `AccessDeniedHandler` (403) devuelven siempre `ApiError (timestamp, status, error, message, path)`.
6. **Persistencia reproducible con Flyway (RA6.e-g)**:
   - `V1__esquema_inicial.sql`: secuencias y tablas `organizador`, `evento`, `participante`.
   - `V2__seguridad_usuarios_y_tokens.sql`: secuencia `usuarios_seq`, tabla `usuarios` y tabla `revoked_tokens`.
   - `spring.flyway.enabled=true` y `spring.jpa.hibernate.ddl-auto=validate` en `dev`, `test` y `prod`. En producción nunca se crea ni modifica el esquema automáticamente.
7. **Contrato OpenAPI 3.1 versionado (RA7.g-h)**:
   - Definido en `src/main/resources/static/api-docs/gestioneventos-v1.yaml` con `bearerAuth`, todos los endpoints, esquemas DTO y respuestas de error (`400`, `401`, `403`, `404`, `409`).

## 2. Endpoints implementados

| Método | Ruta | Rol / Acceso | Códigos HTTP |
| --- | --- | --- | --- |
| `POST` | `/auth/register` | Público | `201`, `400`, `409` |
| `POST` | `/auth/login` | Público | `200`, `400`, `401` |
| `GET` | `/auth/me` | Autenticado | `200`, `401` |
| `POST` | `/auth/logout` | Autenticado | `200`, `401` |
| `GET` | `/api/v1/eventos` | `PARTICIPANTE`, `ORGANIZADOR` | `200`, `401` |
| `GET` | `/api/v1/eventos/id/{id}` | `PARTICIPANTE`, `ORGANIZADOR` | `200`, `401`, `404` |
| `GET` | `/api/v1/eventos/nombre/{nombre}` | `PARTICIPANTE`, `ORGANIZADOR` | `200`, `401`, `404` |
| `POST` | `/api/v1/eventos` | `ORGANIZADOR` | `201`, `400`, `401`, `403`, `404`, `409` |
| `PUT` | `/api/v1/eventos/{id}` | `ORGANIZADOR` | `200`, `400`, `401`, `403`, `404` |
| `DELETE` | `/api/v1/eventos/{id}` | `ORGANIZADOR` | `204`, `401`, `403`, `404` |
| `GET` | `/api/v1/organizadores` | `PARTICIPANTE`, `ORGANIZADOR` | `200`, `401` |
| `POST` | `/api/v1/organizadores` | `ORGANIZADOR` | `201`, `400`, `401`, `403` |
| `GET` | `/api/v1/participantes` | `PARTICIPANTE`, `ORGANIZADOR` | `200`, `401` |
| `POST` | `/api/v1/participantes` | `ORGANIZADOR` | `201`, `400`, `401`, `403`, `404` |

## 3. Evidencia de pruebas ejecutadas

Comando ejecutado sobre JDK 25 (`java version "25.0.4"` + Gradle wrapper `9.1.0`):

```powershell
.\gradlew.bat test --rerun-tasks
```

Resultado: **`BUILD SUCCESSFUL`** — **31 pruebas ejecutadas, 0 fallos, 0 errores, 0 omitidas**.

| Suite de pruebas | Tests | Fallos | Errores | Cobertura principal |
| --- | ---: | ---: | ---: | --- |
| `AuthSecurityIntegrationTest` | 5 | 0 | 0 | Register/Login/Me/Logout + revocación JTI, 401 credenciales/token inválido, CRUD `ORGANIZADOR` vs 403 `PARTICIPANTE`, CORS preflight Angular (permitido/rechazado), validación 400 |
| `OpenApiContractConformityTest` | 2 | 0 | 0 | Validación del YAML OpenAPI 3.1 y contraste MockMvc de flujos correctos (`201`, `200`) y errores (`401`, `403`) contra los esquemas del contrato |
| `FlywayMigrationAndProdProfileTest` | 2 | 0 | 0 | Aplicación limpia de migraciones V1 y V2 desde cero + verificación de `application-prod.properties` sin `ddl-auto` destructivo |
| `GestionEventosApplicationTests` | 1 | 0 | 0 | Arranque completo del contexto Spring Boot con seguridad y Flyway |
| `EventoControladorTest` | 2 | 0 | 0 | Slice web de eventos (listado paginado y creación) |
| `OrganizadorControladorTest` | 2 | 0 | 0 | Slice web de organizadores con DTOs |
| `ParticipanteControladorTest` | 2 | 0 | 0 | Slice web de participantes con DTOs |
| `EventoServicioTest` | 10 | 0 | 0 | Lógica de negocio de eventos |
| `OrganizadorServiceTest` | 1 | 0 | 0 | Lógica de negocio de organizadores |
| `ParticipanteServiceTest` | 1 | 0 | 0 | Lógica de negocio de participantes |
| `EventoRepoTest` | 1 | 0 | 0 | Persistencia JPA de eventos |
| `OrganizadorRepoTest` | 1 | 0 | 0 | Persistencia JPA de organizadores |
| `ParticipanteRepoTest` | 1 | 0 | 0 | Persistencia JPA de participantes |

## 4. Declaración de IA

Incluida en [DECLARACION-IA.md](DECLARACION-IA.md).

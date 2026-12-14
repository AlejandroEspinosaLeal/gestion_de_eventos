# Declaración de Uso de Inteligencia Artificial

## 1. Datos de la actividad

- **Proyecto**: API REST de Gestión de Eventos — Seguridad JWT, Flyway y OpenAPI
- **Herramienta de IA utilizada**: Antigravity (asistente de programación basado en Gemini)
- **Fecha**: 14 de diciembre de 2026

## 2. Propósito y alcance del uso

La herramienta de IA se utilizó como apoyo técnico en las siguientes tareas, siempre bajo revisión, validación y ejecución local de pruebas:

1. **Diseño de la capa de seguridad JWT (`jjwt 0.12.5` + Spring Security)**:
   - Estructuración de `JwtService`, `JwtAuthenticationFilter`, `TokenRevocationService` (blacklist persistente por `jti`), `CustomUserDetailsService` y `SecurityConfig`.
   - Definición de reglas de autorización diferenciadas para `PARTICIPANTE` y `ORGANIZADOR`, así como respuestas JSON homogéneas `ApiError` para `401` y `403`.
2. **Configuración de CORS para Angular**:
   - Restricción explícita de orígenes (`http://localhost:4200`, `http://127.0.0.1:4200`), métodos HTTP, cabeceras (`Authorization`, `Content-Type`) y soporte de preflight `OPTIONS`.
3. **Refactorización de DTOs y validación**:
   - Incorporación de `@Valid` en los controladores y creación de DTOs específicos para autenticación (`RegisterRequestDTO`, `LoginRequestDTO`, `AuthResponseDTO`, `UsuarioResponseDTO`, `MessageResponseDTO`) y entidades de dominio (`OrganizadorRequestDTO`/`ResponseDTO`, `ParticipanteRequestDTO`/`ResponseDTO`) para no exponer entidades JPA ni contraseñas.
4. **Migraciones Flyway y perfiles**:
   - Redacción de `V1__esquema_inicial.sql` y `V2__seguridad_usuarios_y_tokens.sql` compatibles con H2 y PostgreSQL, y configuración de `spring.jpa.hibernate.ddl-auto=validate` en `dev`, `test` y `prod`.
5. **Contrato OpenAPI 3.1 y pruebas automatizadas**:
   - Completado de `gestioneventos-v1.yaml` y creación de tests de integración (`AuthSecurityIntegrationTest`, `OpenApiContractConformityTest`, `FlywayMigrationAndProdProfileTest`).

## 3. Verificación y autoría

- Todo el código generado o modificado ha sido revisado línea a línea y verificado localmente ejecutando `.\gradlew.bat test` sobre JDK 25.
- Se han revisado los flujos de autenticación, firma y validación de JWT (`sub`, `roles`, `exp`, `jti`), revocación en `logout`, control de acceso por roles, CORS y migraciones Flyway para poder explicarlos y defenderlos oralmente.
- No se han incluido secretos reales ni credenciales personales en el repositorio.

# TaskNexus — Backend

API REST de TaskNexus, un gestor de proyectos y tareas con tablero Kanban.
Monolito modular con DDD práctico, verificado con Spring Modulith.

**Repositorios:** [backend](https://github.com/tasknexus-dev/tasknexus-backend) · [frontend](https://github.com/tasknexus-dev/tasknexus-frontend) · [documentación](https://github.com/tasknexus-dev/tasknexus-docs) (plan, glosario, ADR)

## Tecnologías

Java 21 · Spring Boot 4.1 · Spring Modulith 2.1 · Spring Security + JWT · Spring Data JPA · PostgreSQL 18 · Flyway · JUnit 5 + Testcontainers

## Módulos

| Módulo | Contenido |
|---|---|
| `identity` | Registro, login, JWT (access token) y refresh tokens rotativos |
| `projects` | Proyectos, miembros y roles (OWNER, ADMIN, MEMBER, VIEWER) |
| `work` | Tareas, tablero Kanban y comentarios |
| `analytics` | Historial de actividad alimentado por eventos de dominio |
| `shared` | Agregados base, errores (ProblemDetail), seguridad y configuración común |

Cada módulo se divide en `web` → `application` → `domain` ← `infrastructure`. Los módulos solo se comunican mediante su API pública (paquete raíz) y eventos (`events`); `ModularityTests` lo verifica.

## Requisitos

Java 21 y Docker Desktop **en ejecución** (PostgreSQL se arranca solo con `compose.yaml`, puerto 5433).

## Arrancar en desarrollo

```bash
./mvnw spring-boot:run
```

API en http://localhost:8080 · health check en http://localhost:8080/actuator/health.
En Windows PowerShell usa `.\mvnw.cmd`.

- `JWT_SECRET` es opcional en desarrollo (si falta, se genera una clave aleatoria en cada arranque). En producción (`--spring.profiles.active=prod`) es obligatorio, con al menos 32 bytes: `openssl rand -base64 48`.
- Las migraciones de Flyway están en `src/main/resources/db/migration`.

## Pruebas

```bash
./mvnw verify
```

Pruebas unitarias del dominio, pruebas de la API contra PostgreSQL real (Testcontainers) y verificación de la estructura modular.

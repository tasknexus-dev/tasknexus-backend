-- TaskNexus · V1 · esquema núcleo: usuarios, proyectos, miembros, tareas y comentarios.
-- Los IDs son UUID v7 generados por la aplicación. Las fechas y horas son TIMESTAMPTZ (UTC).
-- Las tablas de refresh tokens (Etapa 3) y de actividad (Etapa 6) llegan en sus propias migraciones.

-- ── identity ────────────────────────────────────────────────────────────────
CREATE TABLE users (
    id            UUID         PRIMARY KEY,
    name          VARCHAR(100) NOT NULL,
    email         VARCHAR(255) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    avatar_url    VARCHAR(500),
    enabled       BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMPTZ  NOT NULL,
    updated_at    TIMESTAMPTZ  NOT NULL,
    version       BIGINT       NOT NULL DEFAULT 0
);

CREATE UNIQUE INDEX ux_users_email ON users (lower(email));

-- ── projects ────────────────────────────────────────────────────────────────
CREATE TABLE projects (
    id          UUID          PRIMARY KEY,
    project_key VARCHAR(10)   NOT NULL,
    name        VARCHAR(100)  NOT NULL,
    description VARCHAR(2000),
    owner_id    UUID          NOT NULL REFERENCES users (id),
    archived    BOOLEAN       NOT NULL DEFAULT FALSE,
    created_at  TIMESTAMPTZ   NOT NULL,
    updated_at  TIMESTAMPTZ   NOT NULL,
    version     BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT uk_projects_key UNIQUE (project_key),
    CONSTRAINT ck_projects_key CHECK (project_key ~ '^[A-Z][A-Z0-9]{1,9}$')
);

CREATE INDEX ix_projects_owner ON projects (owner_id);

CREATE TABLE project_members (
    id         UUID        PRIMARY KEY,
    project_id UUID        NOT NULL REFERENCES projects (id) ON DELETE CASCADE,
    user_id    UUID        NOT NULL REFERENCES users (id),
    role       VARCHAR(20) NOT NULL,
    joined_at  TIMESTAMPTZ NOT NULL,
    CONSTRAINT uk_project_members UNIQUE (project_id, user_id),
    CONSTRAINT ck_project_members_role CHECK (role IN ('OWNER', 'ADMIN', 'MEMBER', 'VIEWER'))
);

CREATE INDEX ix_project_members_user ON project_members (user_id);

-- ── work ────────────────────────────────────────────────────────────────────
CREATE TABLE tasks (
    id           UUID           PRIMARY KEY,
    project_id   UUID           NOT NULL REFERENCES projects (id) ON DELETE CASCADE,
    number       INTEGER        NOT NULL,
    title        VARCHAR(200)   NOT NULL,
    description  VARCHAR(10000),
    status       VARCHAR(20)    NOT NULL,
    priority     VARCHAR(20)    NOT NULL,
    position     NUMERIC(38, 18) NOT NULL,
    assignee_id  UUID           REFERENCES users (id) ON DELETE SET NULL,
    reporter_id  UUID           NOT NULL REFERENCES users (id),
    due_date     DATE,
    completed_at TIMESTAMPTZ,
    created_at   TIMESTAMPTZ    NOT NULL,
    updated_at   TIMESTAMPTZ    NOT NULL,
    version      BIGINT         NOT NULL DEFAULT 0,
    CONSTRAINT uk_tasks_project_number UNIQUE (project_id, number),
    CONSTRAINT ck_tasks_number CHECK (number > 0),
    CONSTRAINT ck_tasks_position CHECK (position > 0),
    CONSTRAINT ck_tasks_status CHECK (status IN ('TODO', 'IN_PROGRESS', 'IN_REVIEW', 'DONE')),
    CONSTRAINT ck_tasks_priority CHECK (priority IN ('LOW', 'MEDIUM', 'HIGH', 'CRITICAL')),
    CONSTRAINT ck_tasks_completed CHECK ((status = 'DONE') = (completed_at IS NOT NULL))
);

-- Tablero: tareas de un proyecto agrupadas por columna y ordenadas.
CREATE INDEX ix_tasks_board ON tasks (project_id, status, position);
CREATE INDEX ix_tasks_assignee ON tasks (assignee_id);

-- Contador de números de tarea por proyecto (TN-1, TN-2…). Se incrementa de forma atómica.
CREATE TABLE task_number_sequences (
    project_id  UUID    PRIMARY KEY REFERENCES projects (id) ON DELETE CASCADE,
    last_number INTEGER NOT NULL
);

CREATE TABLE comments (
    id         UUID          PRIMARY KEY,
    task_id    UUID          NOT NULL REFERENCES tasks (id) ON DELETE CASCADE,
    author_id  UUID          NOT NULL REFERENCES users (id),
    content    VARCHAR(5000) NOT NULL,
    created_at TIMESTAMPTZ   NOT NULL,
    updated_at TIMESTAMPTZ   NOT NULL,
    version    BIGINT        NOT NULL DEFAULT 0
);

CREATE INDEX ix_comments_task ON comments (task_id, created_at);

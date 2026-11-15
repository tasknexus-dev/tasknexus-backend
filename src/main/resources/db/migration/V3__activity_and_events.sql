-- Etapa 6 · Actividad y registro de publicación de eventos.

-- Registro de publicación de Spring Modulith (esquema v2 para PostgreSQL de spring-modulith-events-jdbc).
-- Cada evento que tiene un listener @ApplicationModuleListener se guarda aquí en la misma transacción
-- que el cambio que lo produjo; si la aplicación cae antes de procesarlo, se reenvía al arrancar.
CREATE TABLE event_publication (
    id                     UUID        NOT NULL PRIMARY KEY,
    listener_id            TEXT        NOT NULL,
    event_type             TEXT        NOT NULL,
    serialized_event       TEXT        NOT NULL,
    publication_date       TIMESTAMPTZ NOT NULL,
    completion_date        TIMESTAMPTZ,
    status                 TEXT,
    completion_attempts    INT,
    last_resubmission_date TIMESTAMPTZ
);

CREATE INDEX event_publication_serialized_event_hash_idx ON event_publication USING hash (serialized_event);
CREATE INDEX event_publication_by_completion_date_idx ON event_publication (completion_date);

-- Historial de un proyecto (contexto analytics), alimentado por eventos de projects y work.
-- task_id no tiene FK: el historial de una tarea sobrevive a su borrado.
-- details guarda lo necesario para mostrar la entrada sin consultar otros contextos:
-- taskNumber, taskTitle, subjectId (miembro o responsable afectado), from y to (estado o rol).
CREATE TABLE activity_log (
    id          UUID        PRIMARY KEY,
    project_id  UUID        NOT NULL REFERENCES projects (id) ON DELETE CASCADE,
    task_id     UUID,
    actor_id    UUID        NOT NULL REFERENCES users (id),
    action      VARCHAR(40) NOT NULL,
    details     JSONB       NOT NULL DEFAULT '{}'::jsonb,
    occurred_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT ck_activity_log_action CHECK (action IN (
        'PROJECT_CREATED', 'PROJECT_ARCHIVED', 'PROJECT_RESTORED',
        'MEMBER_ADDED', 'MEMBER_REMOVED', 'MEMBER_ROLE_CHANGED', 'OWNERSHIP_TRANSFERRED',
        'TASK_CREATED', 'TASK_MOVED', 'TASK_ASSIGNED', 'TASK_DELETED', 'COMMENT_ADDED'))
);

CREATE INDEX ix_activity_log_project ON activity_log (project_id, occurred_at DESC, id DESC);
CREATE INDEX ix_activity_log_task ON activity_log (task_id, occurred_at DESC) WHERE task_id IS NOT NULL;

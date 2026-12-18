-- Identificador gerado no aparelho: reenviar a mesma atividade (conexão que caiu no meio)
-- devolve a que já foi salva, em vez de criar outra. Idempotente; aplicada ao iniciar a API.
SET search_path TO fttcrat;

ALTER TABLE activities ADD COLUMN IF NOT EXISTS client_id UUID;
CREATE UNIQUE INDEX IF NOT EXISTS uq_activities_user_client ON activities(user_id, client_id);

-- Plano do Treinador de corrida: um por pessoa, montado e adaptado no app. Idempotente; aplicada ao iniciar a API.
SET search_path TO fttcrat;

CREATE TABLE IF NOT EXISTS coach_plans (
    user_id UUID PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
    plan JSONB NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

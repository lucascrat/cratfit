-- Melhores esforços de cada atividade (melhor tempo em 400 m, 1 km, 1 milha, 5 km...).
-- Formato: {"K1": 287, "K5": 1614, ...} em segundos; {} = calculado e sem esforços.
-- NULL = ainda não calculado (as antigas são preenchidas ao iniciar a API: src/services/bestEfforts.js).
SET search_path TO fttcrat;

ALTER TABLE activities ADD COLUMN IF NOT EXISTS best_efforts JSONB;
CREATE INDEX IF NOT EXISTS idx_activities_user_type_created ON activities(user_id, type, created_at DESC);

-- Análise do Crati (IA) de cada atividade, guardada para não gerar de novo a cada visita.
SET search_path TO fttcrat;

ALTER TABLE activities ADD COLUMN IF NOT EXISTS ai_analysis TEXT;
ALTER TABLE activities ADD COLUMN IF NOT EXISTS ai_analysis_at TIMESTAMPTZ;

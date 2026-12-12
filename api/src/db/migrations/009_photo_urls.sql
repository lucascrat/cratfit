-- Fotos extras da atividade (carrossel do feed), guardadas no R2. Até 6 links.
SET search_path TO fttcrat;

ALTER TABLE activities ADD COLUMN IF NOT EXISTS photo_urls JSONB NOT NULL DEFAULT '[]'::jsonb;

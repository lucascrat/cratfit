-- Links de mídia guardada no R2. Idempotente: roda a cada início da API (src/db/ensureSchema.js).
-- A view feed_activities (002) não é recriada: o feed lê video_url direto de activities.
SET search_path TO fttcrat;

ALTER TABLE activities ADD COLUMN IF NOT EXISTS video_url TEXT;
ALTER TABLE meal_items ADD COLUMN IF NOT EXISTS image_url TEXT;

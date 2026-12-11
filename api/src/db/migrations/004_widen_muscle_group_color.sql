-- muscle_groups.color guarda classes de gradiente (ex.: 'from-red-500 to-orange-500', 27 chars),
-- que não cabiam em VARCHAR(20) e quebravam scripts/seed_exercises.mjs.
SET search_path TO fttcrat;
ALTER TABLE muscle_groups ALTER COLUMN color TYPE VARCHAR(60);

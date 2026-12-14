-- Novos cadastros começam com 10 moedas (contas que já existem não mudam).
SET search_path TO fttcrat;

ALTER TABLE users ALTER COLUMN coins SET DEFAULT 10;

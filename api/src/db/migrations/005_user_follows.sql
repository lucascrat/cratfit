-- Seguir pessoas (perfis da comunidade). Idempotente: também roda automaticamente ao iniciar a API (src/db/ensureSchema.js).
SET search_path TO fttcrat;

CREATE TABLE IF NOT EXISTS user_follows (
    follower_id  UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    following_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    created_at   TIMESTAMPTZ DEFAULT NOW(),
    PRIMARY KEY (follower_id, following_id),
    CHECK (follower_id <> following_id)
);
CREATE INDEX IF NOT EXISTS idx_follows_following ON user_follows(following_id);
CREATE INDEX IF NOT EXISTS idx_activities_public_created ON activities(created_at DESC) WHERE is_public = TRUE;

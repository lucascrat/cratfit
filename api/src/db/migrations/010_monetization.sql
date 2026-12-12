-- Freemium: moedas (ganhas vendo vídeo premiado do AdMob) e assinatura Premium do Google Play.
SET search_path TO fttcrat;

-- Todo usuário começa com 3 moedas de boas-vindas. premium_until: fim do período pago.
ALTER TABLE users ADD COLUMN IF NOT EXISTS coins INTEGER NOT NULL DEFAULT 3;
ALTER TABLE users ADD COLUMN IF NOT EXISTS premium_until TIMESTAMPTZ;

-- Cada vídeo premiado assistido: o nonce vem do app e impede que o mesmo vídeo pague duas vezes.
CREATE TABLE IF NOT EXISTS coin_rewards (
    id BIGSERIAL PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    nonce VARCHAR(64) NOT NULL UNIQUE,
    transaction_id VARCHAR(128) UNIQUE,
    source VARCHAR(10) NOT NULL,          -- 'client' (app avisou) ou 'ssv' (AdMob confirmou)
    amount INTEGER NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS coin_rewards_user_day ON coin_rewards (user_id, created_at);

-- Extrato de moedas (ganhos e gastos), para auditoria.
CREATE TABLE IF NOT EXISTS coin_ledger (
    id BIGSERIAL PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    delta INTEGER NOT NULL,
    reason VARCHAR(40) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS coin_ledger_user ON coin_ledger (user_id, created_at);

-- Assinaturas do Google Play, conferidas na API do Google (o token de compra pertence a uma só conta).
CREATE TABLE IF NOT EXISTS subscriptions (
    purchase_token TEXT PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    product_id VARCHAR(100) NOT NULL,
    state VARCHAR(50),
    expiry_time TIMESTAMPTZ,
    auto_renewing BOOLEAN,
    verified_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS subscriptions_user ON subscriptions (user_id);

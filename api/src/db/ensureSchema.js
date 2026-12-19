const fs = require('fs');
const path = require('path');
const { pool } = require('../config/database');

/**
 * Aplica, ao iniciar, as migrações idempotentes (que só usam IF NOT EXISTS).
 * Falhas não derrubam a API: só ficam registradas no log.
 */
const IDEMPOTENT = ['005_user_follows.sql', '006_media_urls.sql', '007_best_efforts.sql', '008_activity_ai.sql', '009_photo_urls.sql', '010_monetization.sql', '011_safety.sql', '012_signup_coins.sql', '013_activity_client_id.sql', '014_coach_plan.sql'];

async function ensureSchema() {
    for (const file of IDEMPOTENT) {
        const sql = fs.readFileSync(path.join(__dirname, 'migrations', file), 'utf-8');
        const client = await pool.connect();
        try {
            await client.query(sql);
            console.log(`[schema] ok: ${file}`);
        } catch (err) {
            console.error(`[schema] falhou ${file}:`, err.message);
        } finally {
            client.release();
        }
    }
    // melhores esforços das atividades antigas (depende da 007)
    try {
        await require('../services/bestEfforts').backfillBestEfforts();
    } catch (err) {
        console.error('[efforts] falhou:', err.message);
    }
}

module.exports = { ensureSchema };

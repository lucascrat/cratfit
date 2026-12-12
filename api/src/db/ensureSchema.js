const fs = require('fs');
const path = require('path');
const { pool } = require('../config/database');

/**
 * Aplica, ao iniciar, as migrações idempotentes (que só usam IF NOT EXISTS).
 * Falhas não derrubam a API: só ficam registradas no log.
 */
const IDEMPOTENT = ['005_user_follows.sql', '006_media_urls.sql'];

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
}

module.exports = { ensureSchema };

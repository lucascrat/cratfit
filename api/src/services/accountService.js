const { ListObjectsV2Command } = require('@aws-sdk/client-s3');
const { pool } = require('../config/database');
const r2 = require('../config/r2api');

// Cada pessoa tem suas pastas no R2: <pasta>/<userId>/<arquivo>
const USER_FOLDERS = ['avatars', 'posts', 'meals', 'videos'];

/** Apaga a conta e tudo que é da pessoa (banco e arquivos). Retorna false se a conta não existe. */
async function deleteAccount(userId) {
    const client = await pool.connect();
    let deleted = false;
    try {
        await client.query('SET search_path TO fttcrat');
        await client.query('BEGIN');
        // referências sem ON DELETE CASCADE
        await client.query('UPDATE communities SET created_by = NULL WHERE created_by = $1', [userId]);
        await client.query('UPDATE events SET created_by = NULL WHERE created_by = $1', [userId]);
        await client.query('UPDATE feed_videos SET author_id = NULL WHERE author_id = $1', [userId]);
        await client.query('DELETE FROM training_log WHERE user_id = $1', [userId]);
        const r = await client.query('DELETE FROM users WHERE id = $1', [userId]);
        deleted = r.rowCount > 0;
        await client.query('COMMIT');
    } catch (err) {
        await client.query('ROLLBACK').catch(() => {});
        throw err;
    } finally {
        client.release();
    }
    if (deleted) {
        for (const folder of USER_FOLDERS) {
            try { await r2.deletePrefix(`${folder}/${userId}/`, ListObjectsV2Command); }
            catch (err) { console.error(`[account] arquivos de ${folder}/${userId} não apagados:`, err.message); }
        }
    }
    return deleted;
}

module.exports = { deleteAccount };

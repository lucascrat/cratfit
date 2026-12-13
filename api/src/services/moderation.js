const { query } = require('../config/database');

// Com esta quantidade de pessoas diferentes denunciando, o conteúdo some até o administrador olhar.
const AUTO_HIDE_AT = 3;

async function hide(type, id) {
    if (type === 'post') await query('UPDATE activities SET is_public = FALSE, moderated = TRUE WHERE id = $1', [id]);
    if (type === 'comment') await query('UPDATE activity_comments SET moderated = TRUE WHERE id = $1', [id]);
}

async function autoHide(type, id) {
    if (type !== 'post' && type !== 'comment') return;
    const r = await query(
        `SELECT COUNT(*)::int AS n FROM reports WHERE target_type = $1 AND target_id = $2 AND status = 'open'`,
        [type, id]
    );
    if (r.rows[0].n >= AUTO_HIDE_AT) await hide(type, id);
}

module.exports = { hide, autoHide, AUTO_HIDE_AT };

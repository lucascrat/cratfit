const { Router } = require('express');
const rateLimit = require('express-rate-limit');
const TEXTS = require('../i18n/legal');

const router = Router();

// app-ads.txt: o AdMob procura no domínio do "site do desenvolvedor" informado na Play Store.
// O ID de editor é público; ADMOB_PUBLISHER_ID no servidor troca sem mudar o código.
router.get('/app-ads.txt', (req, res) => {
    const id = (process.env.ADMOB_PUBLISHER_ID || 'pub-6105194579101073').trim();
    if (!/^pub-\d{10,20}$/.test(id)) return res.status(404).type('text/plain').send('not configured');
    res.type('text/plain').send(`google.com, ${id}, DIRECT, f08c47fec0942fa0\n`);
});

const escapeHtml = (s) => String(s).replace(/[&<>"]/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c]));

const NAMES = { pt: 'Português', en: 'English', es: 'Español' };

/** Idioma da página: ?lang=, depois o do navegador; navegador em outro idioma vê inglês; sem informação, português. */
function pageLang(req) {
    if (Object.hasOwn(TEXTS, String(req.query.lang))) return req.query.lang;
    const accepted = String(req.headers['accept-language'] || '').split(',').map((s) => s.trim().slice(0, 2).toLowerCase()).filter((s) => /^[a-z]{2}$/.test(s));
    if (!accepted.length) return 'pt';
    return accepted.find((l) => Object.hasOwn(TEXTS, l)) || 'en';
}

/** Leva o idioma junto nos links do site. */
const linkIn = (lang) => (path) => { const [p, hash] = path.split('#'); return `${p}?lang=${lang}${hash ? `#${hash}` : ''}`; };

function render(lang, path, title, body) {
    const t = TEXTS[lang];
    const link = linkIn(lang);
    const langs = Object.keys(TEXTS).map((l) => (l === lang ? `<b>${NAMES[l]}</b>` : `<a href="${linkIn(l)(path)}" hreflang="${l}">${NAMES[l]}</a>`)).join(' ');
    return `<!doctype html>
<html lang="${t.htmlLang}"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1">
<title>${title} - FitCrat</title>
<style>
body{font-family:system-ui,sans-serif;margin:0;line-height:1.6;color:#1b1b1b;background:#fafaf8}
header,main,footer{max-width:720px;margin:0 auto;padding:20px 24px}
header{display:flex;flex-wrap:wrap;justify-content:space-between;align-items:center;gap:8px}
header a.home{font-weight:800;font-size:1.3rem;color:#15803d;text-decoration:none}
nav{font-size:.9rem}nav a,nav b{margin-left:10px}
h1{font-size:1.6rem}h2{font-size:1.15rem;margin-top:28px}
a{color:#15803d}
footer{border-top:1px solid #e5e5e0;font-size:.9rem}footer a{margin-right:16px}
form{background:#fff;border:1px solid #e5e5e0;border-radius:14px;padding:18px;display:grid;gap:10px}
input,textarea{font:inherit;padding:10px;border:1px solid #c9c9c2;border-radius:8px}
button{font:inherit;font-weight:700;padding:12px;border:0;border-radius:10px;background:#b91c1c;color:#fff;cursor:pointer}
button.alt{background:#15803d}
.msg{background:#ecfdf5;border:1px solid #6ee7b7;border-radius:10px;padding:12px}.err{background:#fef2f2;border-color:#fca5a5}
</style></head><body>
<header><a class="home" href="${link('/')}">FitCrat</a><nav>${langs}</nav></header>
<main>${body}</main>
<footer><a href="${link('/privacidade')}">${t.footer.privacy}</a><a href="${link('/termos')}">${t.footer.terms}</a><a href="${link('/excluir-conta')}">${t.footer.account}</a><a href="${link('/excluir-dados')}">${t.footer.data}</a><a href="${link('/suporte')}">${t.footer.support}</a></footer>
</body></html>`;
}

const send = (res, html, status = 200) => res.status(status).type('html').vary('Accept-Language').send(html);

const requestForm = (lang) => (placeholder, button) => `<form method="post" action="${linkIn(lang)('/excluir-conta/pedido')}">
<input type="email" name="email" placeholder="${TEXTS[lang].yourEmail}" required autocomplete="email">
<textarea name="message" rows="4" maxlength="2000" placeholder="${placeholder}"></textarea>
<button type="submit" class="alt">${button}</button>
</form>`;

/** Página só de texto: [caminho, nome do texto em i18n/legal.js]. */
for (const [path, key] of [['/', 'home'], ['/privacidade', 'privacy'], ['/termos', 'terms'], ['/excluir-dados', 'data'], ['/suporte', 'support']]) {
    router.get(path, (req, res) => {
        const lang = pageLang(req);
        const t = TEXTS[lang];
        const link = linkIn(lang);
        const email = escapeHtml((process.env.PRIVACY_CONTACT_EMAIL || 'hlsistemas2025@gmail.com').trim());
        send(res, render(lang, path, t.titles[key], t[key]({ link, contact: t.contact(email, link), updated: t.updated, form: requestForm(lang) })));
    });
}

const deleteForms = (lang, message = '', isError = false) => {
    const t = TEXTS[lang];
    const a = t.account;
    return render(lang, '/excluir-conta', t.titles.account, `
<h1>${a.title}</h1>
${message ? `<p class="msg${isError ? ' err' : ''}">${escapeHtml(message)}</p>` : ''}
${a.intro}
<h2>${a.now}</h2>
<form method="post" action="${linkIn(lang)('/excluir-conta')}">
<input type="email" name="email" placeholder="${a.email}" required autocomplete="email">
<input type="password" name="password" placeholder="${a.password}" required autocomplete="current-password">
<label><input type="checkbox" name="confirm" value="sim" required> ${a.confirm}</label>
<button type="submit">${a.button}</button>
</form>
<h2 id="pedido">${a.request}</h2>
${requestForm(lang)(a.need, t.sendRequest)}
<p>${a.deadline}</p>`);
};

const formLimiter = rateLimit({
    windowMs: 15 * 60 * 1000, max: 10, standardHeaders: true, legacyHeaders: false,
    message: (req) => TEXTS[pageLang(req)].tooMany,
});
const EMAIL_RE = /^[^@\s]+@[^@\s]+\.[^@\s]+$/;

router.get('/excluir-conta', (req, res) => send(res, deleteForms(pageLang(req))));

router.post('/excluir-conta', formLimiter, async (req, res, next) => {
    try {
        const lang = pageLang(req);
        const a = TEXTS[lang].account;
        const { email, password, confirm } = req.body || {};
        if (typeof email !== 'string' || typeof password !== 'string' || confirm !== 'sim') {
            return send(res, deleteForms(lang, a.missing, true), 400);
        }
        const { query } = require('../config/database');
        const { comparePassword } = require('../services/authService');
        const r = await query('SELECT id, password_hash FROM users WHERE LOWER(email) = LOWER($1)', [email.trim()]);
        const user = r.rows[0];
        if (!user?.password_hash || !(await comparePassword(password, user.password_hash))) {
            return send(res, deleteForms(lang, a.wrong, true), 401);
        }
        await require('../services/accountService').deleteAccount(user.id);
        send(res, render(lang, '/excluir-conta', a.doneTitle, `<h1>${a.doneTitle}</h1><p>${a.done}</p>`));
    } catch (err) { next(err); }
});

router.post('/excluir-conta/pedido', formLimiter, async (req, res, next) => {
    try {
        const lang = pageLang(req);
        const t = TEXTS[lang];
        const email = String(req.body?.email || '').trim().slice(0, 255);
        if (!EMAIL_RE.test(email)) return send(res, deleteForms(lang, t.invalidEmail, true), 400);
        const { query } = require('../config/database');
        await query('INSERT INTO deletion_requests (email, message) VALUES ($1, $2)', [email, String(req.body?.message || '').slice(0, 2000)]);
        send(res, render(lang, '/suporte', t.receivedTitle, `<h1>${t.receivedTitle}</h1><p>${t.received}</p>`));
    } catch (err) { next(err); }
});

module.exports = router;

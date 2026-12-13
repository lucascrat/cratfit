const { Router } = require('express');

const router = Router();

// app-ads.txt: o AdMob procura no domínio do "site do desenvolvedor" informado na Play Store.
// O ID de editor é público; ADMOB_PUBLISHER_ID no servidor troca sem mudar o código.
router.get('/app-ads.txt', (req, res) => {
    const id = (process.env.ADMOB_PUBLISHER_ID || 'pub-6105194579101073').trim();
    if (!/^pub-\d{10,20}$/.test(id)) return res.status(404).type('text/plain').send('not configured');
    res.type('text/plain').send(`google.com, ${id}, DIRECT, f08c47fec0942fa0\n`);
});

const escapeHtml = (s) => s.replace(/[&<>"]/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c]));

router.get('/privacidade', (req, res) => {
    const email = (process.env.PRIVACY_CONTACT_EMAIL || '').trim();
    const contact = email
        ? `pelo e-mail <a href="mailto:${escapeHtml(email)}">${escapeHtml(email)}</a>`
        : 'pelo contato informado na página do FitCrat na Google Play';
    res.type('html').send(`<!doctype html>
<html lang="pt-BR"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1">
<title>Política de privacidade - FitCrat</title>
<style>body{font-family:system-ui,sans-serif;max-width:720px;margin:0 auto;padding:24px;line-height:1.6;color:#1b1b1b}h1{font-size:1.6rem}h2{font-size:1.15rem;margin-top:28px}</style></head><body>
<h1>Política de privacidade do FitCrat</h1>
<p>Atualizada em 13 de dezembro de 2026. Esta política explica quais dados o aplicativo FitCrat usa e para quê, conforme a LGPD (Lei 13.709/2018).</p>
<h2>Dados que usamos</h2>
<ul>
<li><b>Conta:</b> nome, e-mail, senha (guardada apenas como hash) ou dados básicos do login com Google.</li>
<li><b>Localização precisa:</b> usada durante a gravação de corridas, caminhadas e pedaladas, inclusive com a tela apagada, para calcular percurso, distância e ritmo.</li>
<li><b>Saúde e atividade:</b> treinos, percursos, peso, altura, idade, metas, refeições, água e jejum que você registrar.</li>
<li><b>Fotos, vídeos e textos:</b> fotos de pratos, fotos e vídeos de atividades, foto de perfil, publicações, comentários e conversas com o Personal IA.</li>
<li><b>Compras:</b> identificador da assinatura do Google Play. Não recebemos dados do seu cartão.</li>
<li><b>Anúncios (plano grátis):</b> identificador de publicidade, dados do aparelho e interações com anúncios, coletados pelo Google AdMob.</li>
</ul>
<h2>Com quem compartilhamos</h2>
<ul>
<li><b>Provedores de inteligência artificial</b> (DeepSeek ou Google Gemini): recebem a foto ou a descrição da refeição, suas mensagens ao Personal IA e os dados de perfil e treino necessários para responder. Esses provedores podem processar dados fora do Brasil.</li>
<li><b>Google:</b> mapas, login, anúncios (AdMob) e pagamentos (Google Play).</li>
<li><b>Hospedagem e armazenamento:</b> nossos servidores e o Cloudflare R2, onde ficam fotos e vídeos.</li>
</ul>
<p>Não vendemos seus dados. O que você publicar no feed ou no perfil (incluindo fotos e percursos publicados) fica visível para outras pessoas.</p>
<h2>Seus direitos</h2>
<p>Você pode pedir acesso, correção, cópia ou exclusão da sua conta e dos seus dados ${contact}. Excluída a conta, os dados são apagados, salvo os que a lei mandar guardar.</p>
<h2>Permissões e controle</h2>
<p>Localização, câmera, notificações e identificador de publicidade podem ser desativados nas configurações do Android. O plano Premium não exibe anúncios.</p>
<h2>Menores</h2>
<p>O FitCrat não é destinado a menores de 13 anos.</p>
</body></html>`);
});

module.exports = router;

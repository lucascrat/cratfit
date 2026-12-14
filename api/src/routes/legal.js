const { Router } = require('express');
const rateLimit = require('express-rate-limit');

const router = Router();
const UPDATED = '13 de dezembro de 2026';

// app-ads.txt: o AdMob procura no domínio do "site do desenvolvedor" informado na Play Store.
// O ID de editor é público; ADMOB_PUBLISHER_ID no servidor troca sem mudar o código.
router.get('/app-ads.txt', (req, res) => {
    const id = (process.env.ADMOB_PUBLISHER_ID || 'pub-6105194579101073').trim();
    if (!/^pub-\d{10,20}$/.test(id)) return res.status(404).type('text/plain').send('not configured');
    res.type('text/plain').send(`google.com, ${id}, DIRECT, f08c47fec0942fa0\n`);
});

const escapeHtml = (s) => String(s).replace(/[&<>"]/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c]));

function contact() {
    const email = (process.env.PRIVACY_CONTACT_EMAIL || 'hlsistemas2025@gmail.com').trim();
    return email
        ? `pelo e-mail <a href="mailto:${escapeHtml(email)}">${escapeHtml(email)}</a>`
        : 'pelo <a href="/excluir-conta#pedido">formulário de contato</a> ou pelo contato informado na página do FitCrat na Google Play';
}

const page = (title, body) => `<!doctype html>
<html lang="pt-BR"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1">
<title>${title} - FitCrat</title>
<style>
body{font-family:system-ui,sans-serif;margin:0;line-height:1.6;color:#1b1b1b;background:#fafaf8}
header,main,footer{max-width:720px;margin:0 auto;padding:20px 24px}
header a{font-weight:800;font-size:1.3rem;color:#15803d;text-decoration:none}
h1{font-size:1.6rem}h2{font-size:1.15rem;margin-top:28px}
a{color:#15803d}
footer{border-top:1px solid #e5e5e0;font-size:.9rem}footer a{margin-right:16px}
form{background:#fff;border:1px solid #e5e5e0;border-radius:14px;padding:18px;display:grid;gap:10px}
input,textarea{font:inherit;padding:10px;border:1px solid #c9c9c2;border-radius:8px}
button{font:inherit;font-weight:700;padding:12px;border:0;border-radius:10px;background:#b91c1c;color:#fff;cursor:pointer}
button.alt{background:#15803d}
.msg{background:#ecfdf5;border:1px solid #6ee7b7;border-radius:10px;padding:12px}.err{background:#fef2f2;border-color:#fca5a5}
</style></head><body>
<header><a href="/">FitCrat</a></header>
<main>${body}</main>
<footer><a href="/privacidade">Privacidade</a><a href="/termos">Termos de uso</a><a href="/excluir-conta">Excluir conta</a><a href="/excluir-dados">Excluir dados</a><a href="/suporte">Suporte</a></footer>
</body></html>`;

router.get('/', (req, res) => res.type('html').send(page('Treino, corrida e nutrição', `
<h1>Treine, corra e coma melhor</h1>
<p>O FitCrat reúne corrida e caminhada com GPS, treinos de academia, diário alimentar com reconhecimento do prato por foto, jejum, Personal com inteligência artificial e uma comunidade para compartilhar suas conquistas.</p>
<ul>
<li>Mapa do percurso em vários estilos e vídeo 3D da atividade, com música.</li>
<li>Foto do prato: calorias e macros estimados em segundos.</li>
<li>Plano grátis com moedas por vídeo; plano Premium sem anúncios.</li>
</ul>
<p>Em breve na Google Play.</p>`)));

router.get('/privacidade', (req, res) => res.type('html').send(page('Política de privacidade', `
<h1>Política de privacidade</h1>
<p>Atualizada em ${UPDATED}. Explica quais dados o aplicativo FitCrat usa e para quê, conforme a LGPD (Lei 13.709/2018).</p>
<h2>Dados que usamos</h2>
<ul>
<li><b>Conta:</b> nome, e-mail, senha (guardada apenas como hash) ou dados básicos do login com Google.</li>
<li><b>Localização precisa:</b> usada durante a gravação de corridas, caminhadas e pedaladas, inclusive com a tela apagada (com uma notificação visível), para calcular percurso, distância e ritmo.</li>
<li><b>Saúde e atividade:</b> treinos, percursos, peso, altura, idade, sexo, metas, refeições, água e jejum que você registrar.</li>
<li><b>Fotos, vídeos e textos:</b> fotos de pratos, fotos e vídeos de atividades, foto de perfil, publicações, comentários e conversas com o Personal IA.</li>
<li><b>Segurança da comunidade:</b> bloqueios e denúncias que você fizer.</li>
<li><b>Compras:</b> identificador da assinatura do Google Play. Não recebemos dados do seu cartão.</li>
<li><b>Anúncios (plano grátis):</b> identificador de publicidade, dados do aparelho e interações com anúncios, coletados pelo Google AdMob.</li>
</ul>
<h2>Para que usamos</h2>
<p>Para fazer o app funcionar, mostrar seu histórico e evolução, gerar as estimativas e respostas da inteligência artificial, cobrar e liberar a assinatura, exibir anúncios no plano grátis, moderar a comunidade e proteger as contas.</p>
<h2>Com quem compartilhamos</h2>
<ul>
<li><b>Provedores de inteligência artificial</b> (DeepSeek ou Google Gemini): recebem a foto ou a descrição da refeição, suas mensagens ao Personal IA e os dados de perfil e treino necessários para responder. Esses provedores podem processar dados fora do Brasil.</li>
<li><b>Google:</b> mapas, login, anúncios (AdMob) e pagamentos (Google Play).</li>
<li><b>Hospedagem e armazenamento:</b> nossos servidores e o Cloudflare R2, onde ficam fotos e vídeos.</li>
</ul>
<p>Não vendemos seus dados. O que você publicar no feed ou no perfil (incluindo fotos, vídeos e percursos publicados) fica visível para outras pessoas. A transmissão dos dados é criptografada (HTTPS).</p>
<h2>Guarda e exclusão</h2>
<p>Guardamos os dados enquanto a conta existir. Você pode excluir a conta no app (Perfil › Excluir conta) ou em <a href="/excluir-conta">/excluir-conta</a>. A exclusão apaga a conta, os registros, as publicações, os comentários e os arquivos, salvo o que a lei mandar guardar. Cópias de segurança são eliminadas na rotação normal.</p>
<h2>Seus direitos</h2>
<p>Você pode pedir acesso, correção, cópia ou exclusão dos seus dados e tirar dúvidas ${contact()}.</p>
<h2>Permissões</h2>
<p>Localização, câmera, notificações e identificador de publicidade podem ser desativados nas configurações do Android. O plano Premium não exibe anúncios.</p>
<h2>Menores</h2>
<p>O FitCrat não é destinado a menores de 13 anos. Menores de 18 anos devem usar com autorização do responsável.</p>`)));

router.get('/termos', (req, res) => res.type('html').send(page('Termos de uso', `
<h1>Termos de uso</h1>
<p>Atualizados em ${UPDATED}. Ao criar uma conta ou usar o FitCrat, você concorda com estes termos e com a <a href="/privacidade">política de privacidade</a>.</p>
<h2>1. Conta</h2>
<p>Você precisa ter pelo menos 13 anos (menores de 18, com autorização do responsável), informar dados verdadeiros e proteger sua senha.</p>
<h2>2. Saúde</h2>
<p>O FitCrat não é um serviço médico nem substitui médico, nutricionista ou profissional de educação física. Calorias, macros, ritmos, análises e sugestões são estimativas e podem conter erros. Consulte um profissional antes de começar treinos, dietas ou jejum, em especial se tiver alguma condição de saúde, estiver grávida ou tiver histórico de transtorno alimentar. Pare e procure ajuda se sentir mal.</p>
<h2>3. Inteligência artificial</h2>
<p>As respostas do Personal IA, as análises de treino e o reconhecimento de pratos são gerados por computador. Confira antes de seguir. Você pode denunciar uma resposta inadequada dentro do app.</p>
<h2>4. Comunidade: o que não pode</h2>
<ul>
<li>Conteúdo ofensivo, discriminatório, violento, sexual ou que envolva menores.</li>
<li>Assédio, ameaça, exposição de dados de outras pessoas ou se passar por alguém.</li>
<li>Spam, golpes, propaganda não autorizada ou conteúdo que viole direitos autorais.</li>
<li>Incentivo a práticas perigosas, dietas extremas ou uso de substâncias ilegais.</li>
</ul>
<p>Você pode denunciar publicações, comentários e perfis e bloquear pessoas. Podemos esconder ou remover conteúdo e suspender contas que descumpram estes termos.</p>
<h2>5. Seu conteúdo</h2>
<p>O que você envia continua sendo seu. Você nos autoriza a guardar, processar e exibir esse conteúdo apenas para operar o app, conforme suas escolhas de publicação.</p>
<h2>6. Plano grátis, moedas e anúncios</h2>
<p>No plano grátis, os recursos de inteligência artificial usam moedas, que podem ser obtidas assistindo a vídeos premiados, quando houver anúncios disponíveis. Moedas não têm valor em dinheiro, não podem ser transferidas nem trocadas, e as regras podem mudar.</p>
<h2>7. Assinatura Premium</h2>
<p>O Premium é uma assinatura mensal (R$ 19,99; o valor vigente é o mostrado na compra), cobrada pelo Google Play e renovada automaticamente até o cancelamento. Cancele quando quiser em Google Play › Assinaturas; o acesso vale até o fim do período pago. Reembolsos seguem as regras do Google Play e a lei brasileira, incluindo o direito de arrependimento de 7 dias. <b>Excluir a conta não cancela a assinatura</b>: cancele antes no Google Play.</p>
<h2>8. Segurança nas atividades</h2>
<p>Ao correr ou pedalar, preste atenção ao trânsito e ao ambiente. O GPS pode ter falhas.</p>
<h2>9. Responsabilidade e mudanças</h2>
<p>O app é oferecido como está e pode ficar indisponível. Nada aqui limita direitos garantidos pelo Código de Defesa do Consumidor. Podemos atualizar estes termos; mudanças importantes serão avisadas. Aplica-se a lei brasileira.</p>
<h2>10. Contato</h2>
<p>Fale com a gente ${contact()}.</p>`)));

const deleteForms = (message = '', isError = false) => page('Excluir conta', `
<h1>Excluir sua conta</h1>
${message ? `<p class="msg${isError ? ' err' : ''}">${escapeHtml(message)}</p>` : ''}
<p><b>No app:</b> Perfil › Excluir conta.</p>
<p>A exclusão é permanente e apaga sua conta, registros de treino, corrida e alimentação, publicações, comentários, fotos e vídeos. Se você tem assinatura Premium, cancele antes em Google Play › Assinaturas: excluir a conta não cancela a cobrança.</p>
<h2>Excluir agora (conta com senha)</h2>
<form method="post" action="/excluir-conta">
<input type="email" name="email" placeholder="E-mail da conta" required autocomplete="email">
<input type="password" name="password" placeholder="Senha" required autocomplete="current-password">
<label><input type="checkbox" name="confirm" value="sim" required> Entendo que não dá para desfazer.</label>
<button type="submit">Excluir minha conta</button>
</form>
<h2 id="pedido">Entrou com o Google, esqueceu a senha ou tem outra dúvida?</h2>
<form method="post" action="/excluir-conta/pedido">
<input type="email" name="email" placeholder="Seu e-mail" required autocomplete="email">
<textarea name="message" rows="4" maxlength="2000" placeholder="O que você precisa (ex.: excluir minha conta)"></textarea>
<button type="submit" class="alt">Enviar pedido</button>
</form>
<p>Respondemos e concluímos os pedidos de exclusão em até 15 dias, depois de confirmar que o e-mail é seu.</p>`);

const formLimiter = rateLimit({
    windowMs: 15 * 60 * 1000, max: 10, standardHeaders: true, legacyHeaders: false,
    message: 'Muitas tentativas. Aguarde alguns minutos.',
});
const EMAIL_RE = /^[^@\s]+@[^@\s]+\.[^@\s]+$/;

router.get('/excluir-conta', (req, res) => res.type('html').send(deleteForms()));

const requestForm = (placeholder, button) => `<form method="post" action="/excluir-conta/pedido">
<input type="email" name="email" placeholder="Seu e-mail" required autocomplete="email">
<textarea name="message" rows="4" maxlength="2000" placeholder="${placeholder}"></textarea>
<button type="submit" class="alt">${button}</button>
</form>`;

// Exclusão de parte dos dados, sem apagar a conta (link do formulário "Segurança dos dados" da Play).
router.get('/excluir-dados', (req, res) => res.type('html').send(page('Excluir dados', `
<h1>Excluir dados sem excluir a conta (FitCrat)</h1>
<h2>No app</h2>
<ul>
<li>Publicações do feed: abra a publicação e escolha "Tirar do feed", ou exclua a atividade.</li>
<li>Alimentos do diário: toque no item e remova.</li>
<li>Conversa com o Personal IA: botão de lixeira no topo da conversa.</li>
</ul>
<h2>Pedir a exclusão de outros dados</h2>
<p>Diga o que quer apagar (por exemplo: corridas e percursos, fotos, refeições, medidas do perfil). Confirmamos pelo e-mail e concluímos em até 15 dias. Mantemos apenas o que a lei exigir.</p>
${requestForm('O que você quer apagar', 'Enviar pedido')}
<p>Para apagar tudo, use <a href="/excluir-conta">Excluir conta</a>.</p>`)));

router.get('/suporte', (req, res) => res.type('html').send(page('Suporte', `
<h1>Suporte FitCrat</h1>
<p>Fale com a gente ${contact()}.</p>
<h2>Envie uma mensagem</h2>
${requestForm('Como podemos ajudar?', 'Enviar mensagem')}`)));

router.post('/excluir-conta', formLimiter, async (req, res, next) => {
    try {
        const { email, password, confirm } = req.body || {};
        if (typeof email !== 'string' || typeof password !== 'string' || confirm !== 'sim') {
            return res.status(400).type('html').send(deleteForms('Preencha o e-mail, a senha e marque a confirmação.', true));
        }
        const { query } = require('../config/database');
        const { comparePassword } = require('../services/authService');
        const r = await query('SELECT id, password_hash FROM users WHERE LOWER(email) = LOWER($1)', [email.trim()]);
        const user = r.rows[0];
        if (!user?.password_hash || !(await comparePassword(password, user.password_hash))) {
            return res.status(401).type('html').send(deleteForms('E-mail ou senha não conferem. Se você entrou com o Google, use o app ou o formulário de pedido.', true));
        }
        await require('../services/accountService').deleteAccount(user.id);
        res.type('html').send(page('Conta excluída', '<h1>Conta excluída</h1><p>Sua conta e seus dados foram apagados.</p>'));
    } catch (err) { next(err); }
});

router.post('/excluir-conta/pedido', formLimiter, async (req, res, next) => {
    try {
        const email = String(req.body?.email || '').trim().slice(0, 255);
        if (!EMAIL_RE.test(email)) return res.status(400).type('html').send(deleteForms('Informe um e-mail válido.', true));
        const { query } = require('../config/database');
        await query('INSERT INTO deletion_requests (email, message) VALUES ($1, $2)', [email, String(req.body?.message || '').slice(0, 2000)]);
        res.type('html').send(page('Pedido recebido', '<h1>Pedido recebido</h1><p>Vamos responder pelo e-mail informado.</p>'));
    } catch (err) { next(err); }
});

module.exports = router;

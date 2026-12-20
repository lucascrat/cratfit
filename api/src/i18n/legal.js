/**
 * Textos das páginas públicas (início, privacidade, termos, exclusão e suporte) em português, inglês e espanhol.
 * Ao mudar uma regra, mude nos três idiomas e atualize a data. link(caminho) mantém o idioma ao navegar;
 * contact(c) recebe { email } ou null (sem e-mail configurado) e devolve o trecho "fale com a gente".
 */
const mail = (email) => `<a href="mailto:${email}">${email}</a>`;

const pt = {
    htmlLang: 'pt-BR',
    updated: '13 de dezembro de 2026',
    contact: (email, link) => (email
        ? `pelo e-mail ${mail(email)}`
        : `pelo <a href="${link('/excluir-conta#pedido')}">formulário de contato</a> ou pelo contato informado na página do FitCrat na Google Play`),
    titles: { home: 'Treino, corrida e nutrição', privacy: 'Política de privacidade', terms: 'Termos de uso', account: 'Excluir conta', data: 'Excluir dados', support: 'Suporte' },
    footer: { privacy: 'Privacidade', terms: 'Termos de uso', account: 'Excluir conta', data: 'Excluir dados', support: 'Suporte' },
    home: () => `
<h1>Treine, corra e coma melhor</h1>
<p>O FitCrat reúne corrida e caminhada com GPS, treinos de academia, diário alimentar com reconhecimento do prato por foto, jejum, Personal com inteligência artificial e uma comunidade para compartilhar suas conquistas.</p>
<ul>
<li>Mapa do percurso em vários estilos e vídeo 3D da atividade, com música.</li>
<li>Foto do prato: calorias e macros estimados em segundos.</li>
<li>Plano grátis com moedas por vídeo; plano Premium sem anúncios.</li>
</ul>
<p>Em breve na Google Play.</p>`,
    privacy: ({ link, contact, updated }) => `
<h1>Política de privacidade</h1>
<p>Atualizada em ${updated}. Explica quais dados o aplicativo FitCrat usa e para quê, conforme a LGPD (Lei 13.709/2018).</p>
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
<p>Guardamos os dados enquanto a conta existir. Você pode excluir a conta no app (Perfil › Excluir conta) ou em <a href="${link('/excluir-conta')}">/excluir-conta</a>. A exclusão apaga a conta, os registros, as publicações, os comentários e os arquivos, salvo o que a lei mandar guardar. Cópias de segurança são eliminadas na rotação normal.</p>
<h2>Seus direitos</h2>
<p>Você pode pedir acesso, correção, cópia ou exclusão dos seus dados e tirar dúvidas ${contact}.</p>
<h2>Permissões</h2>
<p>Localização, câmera, notificações e identificador de publicidade podem ser desativados nas configurações do Android. O plano Premium não exibe anúncios.</p>
<h2>Menores</h2>
<p>O FitCrat não é destinado a menores de 13 anos. Menores de 18 anos devem usar com autorização do responsável.</p>`,
    terms: ({ link, contact, updated }) => `
<h1>Termos de uso</h1>
<p>Atualizados em ${updated}. Ao criar uma conta ou usar o FitCrat, você concorda com estes termos e com a <a href="${link('/privacidade')}">política de privacidade</a>.</p>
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
<p>O Premium é uma assinatura mensal (R$ 22,99; o valor vigente é o mostrado na compra), cobrada pelo Google Play e renovada automaticamente até o cancelamento. Cancele quando quiser em Google Play › Assinaturas; o acesso vale até o fim do período pago. Reembolsos seguem as regras do Google Play e a lei brasileira, incluindo o direito de arrependimento de 7 dias. <b>Excluir a conta não cancela a assinatura</b>: cancele antes no Google Play.</p>
<h2>8. Segurança nas atividades</h2>
<p>Ao correr ou pedalar, preste atenção ao trânsito e ao ambiente. O GPS pode ter falhas.</p>
<h2>9. Responsabilidade e mudanças</h2>
<p>O app é oferecido como está e pode ficar indisponível. Nada aqui limita direitos garantidos pelo Código de Defesa do Consumidor. Podemos atualizar estes termos; mudanças importantes serão avisadas. Aplica-se a lei brasileira.</p>
<h2>10. Contato</h2>
<p>Fale com a gente ${contact}.</p>`,
    account: {
        title: 'Excluir sua conta',
        intro: `<p><b>No app:</b> Perfil › Excluir conta.</p>
<p>A exclusão é permanente e apaga sua conta, registros de treino, corrida e alimentação, publicações, comentários, fotos e vídeos. Se você tem assinatura Premium, cancele antes em Google Play › Assinaturas: excluir a conta não cancela a cobrança.</p>`,
        now: 'Excluir agora (conta com senha)', email: 'E-mail da conta', password: 'Senha', confirm: 'Entendo que não dá para desfazer.', button: 'Excluir minha conta',
        request: 'Entrou com o Google, esqueceu a senha ou tem outra dúvida?', need: 'O que você precisa (ex.: excluir minha conta)',
        deadline: 'Respondemos e concluímos os pedidos de exclusão em até 15 dias, depois de confirmar que o e-mail é seu.',
        missing: 'Preencha o e-mail, a senha e marque a confirmação.',
        wrong: 'E-mail ou senha não conferem. Se você entrou com o Google, use o app ou o formulário de pedido.',
        doneTitle: 'Conta excluída', done: 'Sua conta e seus dados foram apagados.',
    },
    data: ({ link, form }) => `
<h1>Excluir dados sem excluir a conta (FitCrat)</h1>
<h2>No app</h2>
<ul>
<li>Publicações do feed: abra a publicação e escolha "Tirar do feed", ou exclua a atividade.</li>
<li>Alimentos do diário: toque no item e remova.</li>
<li>Conversa com o Personal IA: botão de lixeira no topo da conversa.</li>
</ul>
<h2>Pedir a exclusão de outros dados</h2>
<p>Diga o que quer apagar (por exemplo: corridas e percursos, fotos, refeições, medidas do perfil). Confirmamos pelo e-mail e concluímos em até 15 dias. Mantemos apenas o que a lei exigir.</p>
${form('O que você quer apagar', 'Enviar pedido')}
<p>Para apagar tudo, use <a href="${link('/excluir-conta')}">Excluir conta</a>.</p>`,
    support: ({ contact, form }) => `
<h1>Suporte FitCrat</h1>
<p>Fale com a gente ${contact}.</p>
<h2>Envie uma mensagem</h2>
${form('Como podemos ajudar?', 'Enviar mensagem')}`,
    yourEmail: 'Seu e-mail', sendRequest: 'Enviar pedido', invalidEmail: 'Informe um e-mail válido.',
    receivedTitle: 'Pedido recebido', received: 'Vamos responder pelo e-mail informado.',
    tooMany: 'Muitas tentativas. Aguarde alguns minutos.',
};

const en = {
    htmlLang: 'en',
    updated: 'December 13, 2026',
    contact: (email, link) => (email
        ? `by email at ${mail(email)}`
        : `through the <a href="${link('/excluir-conta#pedido')}">contact form</a> or the contact listed on the FitCrat page on Google Play`),
    titles: { home: 'Workouts, running and nutrition', privacy: 'Privacy policy', terms: 'Terms of use', account: 'Delete account', data: 'Delete data', support: 'Support' },
    footer: { privacy: 'Privacy', terms: 'Terms of use', account: 'Delete account', data: 'Delete data', support: 'Support' },
    home: () => `
<h1>Train, run and eat better</h1>
<p>FitCrat brings together GPS running and walking, gym workouts, a food diary that recognizes your meal from a photo, fasting, an AI Trainer and a community to share your achievements.</p>
<ul>
<li>Route map in several styles and a 3D video of your activity, with music.</li>
<li>Meal photo: calories and macros estimated in seconds.</li>
<li>Free plan with coins for watching videos; Premium plan with no ads.</li>
</ul>
<p>Coming soon to Google Play.</p>`,
    privacy: ({ link, contact, updated }) => `
<h1>Privacy policy</h1>
<p>Updated on ${updated}. It explains what data the FitCrat app uses and why, in line with the Brazilian data protection law, LGPD (Law 13.709/2018).</p>
<h2>Data we use</h2>
<ul>
<li><b>Account:</b> name, email, password (stored only as a hash) or basic data from Google sign-in.</li>
<li><b>Precise location:</b> used while recording runs, walks and rides, including with the screen off (with a visible notification), to calculate route, distance and pace.</li>
<li><b>Health and activity:</b> workouts, routes, weight, height, age, sex, goals, meals, water and fasting that you log.</li>
<li><b>Photos, videos and text:</b> meal photos, activity photos and videos, profile photo, posts, comments and conversations with the AI Trainer.</li>
<li><b>Community safety:</b> blocks and reports you make.</li>
<li><b>Purchases:</b> Google Play subscription identifier. We do not receive your card details.</li>
<li><b>Ads (free plan):</b> advertising ID, device data and interactions with ads, collected by Google AdMob.</li>
</ul>
<h2>Why we use it</h2>
<p>To make the app work, show your history and progress, generate the AI estimates and answers, charge for and unlock the subscription, show ads on the free plan, moderate the community and protect accounts.</p>
<h2>Who we share it with</h2>
<ul>
<li><b>Artificial intelligence providers</b> (DeepSeek or Google Gemini): they receive the photo or description of the meal, your messages to the AI Trainer and the profile and workout data needed to answer. These providers may process data outside Brazil.</li>
<li><b>Google:</b> maps, sign-in, ads (AdMob) and payments (Google Play).</li>
<li><b>Hosting and storage:</b> our servers and Cloudflare R2, where photos and videos are kept.</li>
</ul>
<p>We do not sell your data. What you post to the feed or your profile (including published photos, videos and routes) is visible to other people. Data is encrypted in transit (HTTPS).</p>
<h2>Retention and deletion</h2>
<p>We keep your data for as long as your account exists. You can delete your account in the app (Profile › Delete my account) or at <a href="${link('/excluir-conta')}">Delete account</a>. Deletion erases the account, records, posts, comments and files, except what the law requires us to keep. Backups are removed in their normal rotation.</p>
<h2>Your rights</h2>
<p>You can request access to, correction of, a copy of or deletion of your data, and ask questions, ${contact}.</p>
<h2>Permissions</h2>
<p>Location, camera, notifications and the advertising ID can be turned off in Android settings. The Premium plan shows no ads.</p>
<h2>Minors</h2>
<p>FitCrat is not intended for children under 13. People under 18 must have permission from a parent or guardian.</p>`,
    terms: ({ link, contact, updated }) => `
<h1>Terms of use</h1>
<p>Updated on ${updated}. By creating an account or using FitCrat, you agree to these terms and to the <a href="${link('/privacidade')}">privacy policy</a>.</p>
<h2>1. Account</h2>
<p>You must be at least 13 years old (under 18, with permission from a parent or guardian), provide true information and protect your password.</p>
<h2>2. Health</h2>
<p>FitCrat is not a medical service and does not replace a doctor, nutritionist or fitness professional. Calories, macros, paces, analyses and suggestions are estimates and may contain errors. Talk to a professional before starting workouts, diets or fasting, especially if you have a health condition, are pregnant or have a history of eating disorders. Stop and seek help if you feel unwell.</p>
<h2>3. Artificial intelligence</h2>
<p>The AI Trainer's answers, workout analyses and meal recognition are computer-generated. Check them before following them. You can report an inappropriate answer inside the app.</p>
<h2>4. Community: what is not allowed</h2>
<ul>
<li>Offensive, discriminatory, violent or sexual content, or content involving minors.</li>
<li>Harassment, threats, exposing other people's data or impersonating someone.</li>
<li>Spam, scams, unauthorized advertising or content that infringes copyright.</li>
<li>Encouraging dangerous practices, extreme diets or the use of illegal substances.</li>
</ul>
<p>You can report posts, comments and profiles, and block people. We may hide or remove content and suspend accounts that break these terms.</p>
<h2>5. Your content</h2>
<p>What you submit remains yours. You allow us to store, process and display that content only to operate the app, according to your publishing choices.</p>
<h2>6. Free plan, coins and ads</h2>
<p>On the free plan, AI features use coins, which can be earned by watching rewarded videos when ads are available. Coins have no cash value, cannot be transferred or exchanged, and the rules may change.</p>
<h2>7. Premium subscription</h2>
<p>Premium is a monthly subscription (R$ 22.99 in Brazil; the price that applies is the one shown at purchase), charged by Google Play and renewed automatically until canceled. Cancel anytime in Google Play › Subscriptions; access lasts until the end of the paid period. Refunds follow Google Play rules and Brazilian law, including the 7-day right of withdrawal. <b>Deleting your account does not cancel the subscription</b>: cancel it first on Google Play.</p>
<h2>8. Safety during activities</h2>
<p>When running or cycling, pay attention to traffic and your surroundings. GPS can fail.</p>
<h2>9. Liability and changes</h2>
<p>The app is provided as is and may be unavailable. Nothing here limits rights guaranteed by the Brazilian Consumer Protection Code. We may update these terms; important changes will be announced. Brazilian law applies.</p>
<h2>10. Contact</h2>
<p>Contact us ${contact}.</p>`,
    account: {
        title: 'Delete your account',
        intro: `<p><b>In the app:</b> Profile › Delete my account.</p>
<p>Deletion is permanent and erases your account, workout, running and food records, posts, comments, photos and videos. If you have a Premium subscription, cancel it first in Google Play › Subscriptions: deleting the account does not stop the charges.</p>`,
        now: 'Delete now (account with a password)', email: 'Account email', password: 'Password', confirm: 'I understand this cannot be undone.', button: 'Delete my account',
        request: 'Signed in with Google, forgot your password or have another question?', need: 'What you need (e.g. delete my account)',
        deadline: 'We answer and complete deletion requests within 15 days, after confirming that the email is yours.',
        missing: 'Fill in the email and password and check the confirmation box.',
        wrong: 'Email or password is incorrect. If you signed in with Google, use the app or the request form.',
        doneTitle: 'Account deleted', done: 'Your account and your data have been erased.',
    },
    data: ({ link, form }) => `
<h1>Delete data without deleting your account (FitCrat)</h1>
<h2>In the app</h2>
<ul>
<li>Feed posts: open the post and choose "Remove from feed", or delete the activity.</li>
<li>Food diary items: tap the item and remove it.</li>
<li>Conversation with the AI Trainer: trash button at the top of the conversation.</li>
</ul>
<h2>Ask us to delete other data</h2>
<p>Tell us what you want to erase (for example: runs and routes, photos, meals, profile measurements). We confirm by email and finish within 15 days. We keep only what the law requires.</p>
${form('What you want to erase', 'Send request')}
<p>To erase everything, use <a href="${link('/excluir-conta')}">Delete account</a>.</p>`,
    support: ({ contact, form }) => `
<h1>FitCrat support</h1>
<p>Contact us ${contact}.</p>
<h2>Send a message</h2>
${form('How can we help?', 'Send message')}`,
    yourEmail: 'Your email', sendRequest: 'Send request', invalidEmail: 'Enter a valid email.',
    receivedTitle: 'Request received', received: 'We will reply to the email you provided.',
    tooMany: 'Too many attempts. Wait a few minutes.',
};

const es = {
    htmlLang: 'es',
    updated: '13 de diciembre de 2026',
    contact: (email, link) => (email
        ? `por correo a ${mail(email)}`
        : `mediante el <a href="${link('/excluir-conta#pedido')}">formulario de contacto</a> o el contacto indicado en la página de FitCrat en Google Play`),
    titles: { home: 'Entrenamiento, carrera y nutrición', privacy: 'Política de privacidad', terms: 'Términos de uso', account: 'Eliminar cuenta', data: 'Eliminar datos', support: 'Soporte' },
    footer: { privacy: 'Privacidad', terms: 'Términos de uso', account: 'Eliminar cuenta', data: 'Eliminar datos', support: 'Soporte' },
    home: () => `
<h1>Entrena, corre y come mejor</h1>
<p>FitCrat reúne carrera y caminata con GPS, entrenamientos de gimnasio, un diario de comidas que reconoce tu plato por foto, ayuno, un Trainer con inteligencia artificial y una comunidad para compartir tus logros.</p>
<ul>
<li>Mapa del recorrido en varios estilos y video 3D de la actividad, con música.</li>
<li>Foto del plato: calorías y macros estimados en segundos.</li>
<li>Plan gratis con monedas por ver videos; plan Premium sin anuncios.</li>
</ul>
<p>Próximamente en Google Play.</p>`,
    privacy: ({ link, contact, updated }) => `
<h1>Política de privacidad</h1>
<p>Actualizada el ${updated}. Explica qué datos usa la aplicación FitCrat y para qué, conforme a la ley brasileña de protección de datos, LGPD (Ley 13.709/2018).</p>
<h2>Datos que usamos</h2>
<ul>
<li><b>Cuenta:</b> nombre, correo, contraseña (guardada solo como hash) o datos básicos del inicio de sesión con Google.</li>
<li><b>Ubicación precisa:</b> se usa mientras grabas carreras, caminatas y salidas en bicicleta, incluso con la pantalla apagada (con una notificación visible), para calcular recorrido, distancia y ritmo.</li>
<li><b>Salud y actividad:</b> entrenamientos, recorridos, peso, altura, edad, sexo, metas, comidas, agua y ayuno que registres.</li>
<li><b>Fotos, videos y textos:</b> fotos de platos, fotos y videos de actividades, foto de perfil, publicaciones, comentarios y conversaciones con el Trainer IA.</li>
<li><b>Seguridad de la comunidad:</b> bloqueos y denuncias que hagas.</li>
<li><b>Compras:</b> identificador de la suscripción de Google Play. No recibimos los datos de tu tarjeta.</li>
<li><b>Anuncios (plan gratis):</b> identificador de publicidad, datos del dispositivo e interacciones con anuncios, recopilados por Google AdMob.</li>
</ul>
<h2>Para qué los usamos</h2>
<p>Para que la app funcione, mostrar tu historial y tu progreso, generar las estimaciones y respuestas de la inteligencia artificial, cobrar y activar la suscripción, mostrar anuncios en el plan gratis, moderar la comunidad y proteger las cuentas.</p>
<h2>Con quién los compartimos</h2>
<ul>
<li><b>Proveedores de inteligencia artificial</b> (DeepSeek o Google Gemini): reciben la foto o la descripción de la comida, tus mensajes al Trainer IA y los datos de perfil y entrenamiento necesarios para responder. Estos proveedores pueden procesar datos fuera de Brasil.</li>
<li><b>Google:</b> mapas, inicio de sesión, anuncios (AdMob) y pagos (Google Play).</li>
<li><b>Alojamiento y almacenamiento:</b> nuestros servidores y Cloudflare R2, donde se guardan fotos y videos.</li>
</ul>
<p>No vendemos tus datos. Lo que publiques en el feed o en tu perfil (incluidas las fotos, los videos y los recorridos publicados) es visible para otras personas. La transmisión de los datos está cifrada (HTTPS).</p>
<h2>Conservación y eliminación</h2>
<p>Guardamos los datos mientras exista la cuenta. Puedes eliminar la cuenta en la app (Perfil › Eliminar mi cuenta) o en <a href="${link('/excluir-conta')}">Eliminar cuenta</a>. La eliminación borra la cuenta, los registros, las publicaciones, los comentarios y los archivos, salvo lo que la ley obligue a conservar. Las copias de seguridad se eliminan en su rotación normal.</p>
<h2>Tus derechos</h2>
<p>Puedes pedir acceso, corrección, copia o eliminación de tus datos y resolver dudas ${contact}.</p>
<h2>Permisos</h2>
<p>La ubicación, la cámara, las notificaciones y el identificador de publicidad se pueden desactivar en los ajustes de Android. El plan Premium no muestra anuncios.</p>
<h2>Menores</h2>
<p>FitCrat no está dirigido a menores de 13 años. Los menores de 18 años deben usarlo con autorización de su padre, madre o tutor.</p>`,
    terms: ({ link, contact, updated }) => `
<h1>Términos de uso</h1>
<p>Actualizados el ${updated}. Al crear una cuenta o usar FitCrat, aceptas estos términos y la <a href="${link('/privacidade')}">política de privacidad</a>.</p>
<h2>1. Cuenta</h2>
<p>Debes tener al menos 13 años (los menores de 18, con autorización de su padre, madre o tutor), dar datos verdaderos y proteger tu contraseña.</p>
<h2>2. Salud</h2>
<p>FitCrat no es un servicio médico ni sustituye a un médico, nutricionista o profesional de educación física. Calorías, macros, ritmos, análisis y sugerencias son estimaciones y pueden contener errores. Consulta a un profesional antes de empezar entrenamientos, dietas o ayuno, en especial si tienes alguna condición de salud, estás embarazada o tienes antecedentes de trastornos alimentarios. Detente y busca ayuda si te sientes mal.</p>
<h2>3. Inteligencia artificial</h2>
<p>Las respuestas del Trainer IA, los análisis de entrenamiento y el reconocimiento de platos son generados por computadora. Verifícalos antes de seguirlos. Puedes denunciar una respuesta inadecuada dentro de la app.</p>
<h2>4. Comunidad: lo que no se permite</h2>
<ul>
<li>Contenido ofensivo, discriminatorio, violento, sexual o que involucre a menores.</li>
<li>Acoso, amenazas, exposición de datos de otras personas o hacerse pasar por alguien.</li>
<li>Spam, estafas, publicidad no autorizada o contenido que viole derechos de autor.</li>
<li>Incitación a prácticas peligrosas, dietas extremas o uso de sustancias ilegales.</li>
</ul>
<p>Puedes denunciar publicaciones, comentarios y perfiles, y bloquear personas. Podemos ocultar o eliminar contenido y suspender cuentas que incumplan estos términos.</p>
<h2>5. Tu contenido</h2>
<p>Lo que envías sigue siendo tuyo. Nos autorizas a guardar, procesar y mostrar ese contenido solo para operar la app, según tus opciones de publicación.</p>
<h2>6. Plan gratis, monedas y anuncios</h2>
<p>En el plan gratis, las funciones de inteligencia artificial usan monedas, que se pueden obtener viendo videos con premio cuando haya anuncios disponibles. Las monedas no tienen valor en dinero, no se pueden transferir ni canjear, y las reglas pueden cambiar.</p>
<h2>7. Suscripción Premium</h2>
<p>Premium es una suscripción mensual (R$ 22,99 en Brasil; el precio vigente es el que se muestra en la compra), cobrada por Google Play y renovada automáticamente hasta su cancelación. Cancela cuando quieras en Google Play › Suscripciones; el acceso dura hasta el final del período pagado. Los reembolsos siguen las reglas de Google Play y la ley brasileña, incluido el derecho de desistimiento de 7 días. <b>Eliminar la cuenta no cancela la suscripción</b>: cancélala antes en Google Play.</p>
<h2>8. Seguridad en las actividades</h2>
<p>Al correr o andar en bicicleta, presta atención al tránsito y al entorno. El GPS puede fallar.</p>
<h2>9. Responsabilidad y cambios</h2>
<p>La app se ofrece tal como está y puede no estar disponible. Nada de lo aquí escrito limita los derechos garantizados por el Código de Defensa del Consumidor de Brasil. Podemos actualizar estos términos; avisaremos de los cambios importantes. Se aplica la ley brasileña.</p>
<h2>10. Contacto</h2>
<p>Escríbenos ${contact}.</p>`,
    account: {
        title: 'Eliminar tu cuenta',
        intro: `<p><b>En la app:</b> Perfil › Eliminar mi cuenta.</p>
<p>La eliminación es permanente y borra tu cuenta, los registros de entrenamiento, carrera y alimentación, las publicaciones, los comentarios, las fotos y los videos. Si tienes una suscripción Premium, cancélala antes en Google Play › Suscripciones: eliminar la cuenta no detiene los cobros.</p>`,
        now: 'Eliminar ahora (cuenta con contraseña)', email: 'Correo de la cuenta', password: 'Contraseña', confirm: 'Entiendo que no se puede deshacer.', button: 'Eliminar mi cuenta',
        request: '¿Entraste con Google, olvidaste la contraseña o tienes otra duda?', need: 'Qué necesitas (ej.: eliminar mi cuenta)',
        deadline: 'Respondemos y completamos las solicitudes de eliminación en un máximo de 15 días, después de confirmar que el correo es tuyo.',
        missing: 'Completa el correo y la contraseña, y marca la confirmación.',
        wrong: 'El correo o la contraseña no coinciden. Si entraste con Google, usa la app o el formulario de solicitud.',
        doneTitle: 'Cuenta eliminada', done: 'Tu cuenta y tus datos fueron borrados.',
    },
    data: ({ link, form }) => `
<h1>Eliminar datos sin eliminar la cuenta (FitCrat)</h1>
<h2>En la app</h2>
<ul>
<li>Publicaciones del feed: abre la publicación y elige "Quitar del feed", o elimina la actividad.</li>
<li>Alimentos del diario: toca el elemento y quítalo.</li>
<li>Conversación con el Trainer IA: botón de papelera en la parte superior de la conversación.</li>
</ul>
<h2>Pedir la eliminación de otros datos</h2>
<p>Dinos qué quieres borrar (por ejemplo: carreras y recorridos, fotos, comidas, medidas del perfil). Confirmamos por correo y terminamos en un máximo de 15 días. Conservamos solo lo que la ley exija.</p>
${form('Qué quieres borrar', 'Enviar solicitud')}
<p>Para borrar todo, usa <a href="${link('/excluir-conta')}">Eliminar cuenta</a>.</p>`,
    support: ({ contact, form }) => `
<h1>Soporte de FitCrat</h1>
<p>Escríbenos ${contact}.</p>
<h2>Envía un mensaje</h2>
${form('¿Cómo podemos ayudarte?', 'Enviar mensaje')}`,
    yourEmail: 'Tu correo', sendRequest: 'Enviar solicitud', invalidEmail: 'Escribe un correo válido.',
    receivedTitle: 'Solicitud recibida', received: 'Responderemos al correo indicado.',
    tooMany: 'Demasiados intentos. Espera unos minutos.',
};

module.exports = { pt, en, es };

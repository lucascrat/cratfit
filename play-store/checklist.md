# O que o Play Console pede (confira cada tela; o Google muda os formulários)

## Antes de enviar
- [ ] Conta de desenvolvedor Google Play (taxa única) e verificação de identidade.
- [ ] Domínio fitcrat.appbr.pro apontado para a API no Coolify e as páginas abrindo.
- [ ] Chave de assinatura criada (android/criar-chave.ps1) e guardada com cópia de segurança.
- [ ] Arquivo .aab assinado enviado (android/app/build/outputs/bundle/release/app-release.aab).
- [ ] Chave do Google Maps: adicionar no Google Cloud o SHA-1 da assinatura do Play (Play Console > Integridade do app). Sem isso o mapa fica em branco na versão da loja.
- [ ] Login com Google (se usar): cliente OAuth Android com o mesmo SHA-1.
- [ ] Conta de contas pessoais novas: teste fechado com 12 testadores por 14 dias antes da produção.

## Conteúdo do app (Política > Conteúdo do app)
- Política de privacidade: https://fitcrat.appbr.pro/privacidade
- Anúncios: "Sim, contém anúncios".
- Acesso ao app: exige login. Crie uma conta só para o revisor e informe e-mail e senha.
- Classificação de conteúdo: responder que há conteúdo gerado por usuários e interação entre usuários.
- Público-alvo: 18 anos ou mais é o caminho mais simples (evita as regras de apps para crianças).
- Exclusão de conta: https://fitcrat.appbr.pro/excluir-conta
- ID de publicidade: Sim, usado para publicidade (AdMob).
- Apps de saúde: marcar atividade e fitness, nutrição e controle de peso. Não é dispositivo médico.
- Serviços em primeiro plano: tipo "localização", para gravar o percurso da corrida com a tela apagada. O Google pede um vídeo curto mostrando: iniciar a corrida, a notificação na barra e parar.

## Assinatura
- [ ] Monetização > Assinaturas: criar o produto `fitcrat_premium`, plano básico mensal, R$ 19,99.
- [ ] Conta de serviço com acesso à API do Play em GOOGLE_PLAY_SERVICE_ACCOUNT no Coolify.

## AdMob
- [ ] Criar o app e os blocos (vídeo premiado e banner) e enviar os três IDs para gerar a versão com anúncios.
- [ ] No bloco de vídeo premiado, URL de verificação: https://fitcrat-api.appbr.pro/api/v1/wallet/reward/ssv
- [ ] Depois, no Coolify: REWARD_REQUIRE_SSV=1
- [ ] Sem anúncios ainda: FREE_AI=1 no Coolify libera a IA para todos.

## Moderação (obrigação contínua)
Com o token de administrador:
- GET /api/v1/admin/reports: denúncias abertas.
- POST /api/v1/admin/reports/:id/resolve {"action":"remove"} ou {"action":"dismiss"}
- GET /api/v1/admin/deletion-requests: pedidos de exclusão feitos pelo site (responder em até 15 dias).
Publicação ou comentário com denúncia de 3 pessoas diferentes some sozinho.

# Migração do FitCrat para o Coolify novo (Hostinger)

## O que o repositório já entrega

- `api`: API Node.js na porta interna `3000`; o endpoint de saúde é `/health`.
- `app`: frontend React/Vite servido pelo Nginx na porta interna `80`.
- O PostgreSQL e os arquivos do R2 são serviços externos ao Compose. O Compose não cria nem copia esses dados.
- O backend usa o schema PostgreSQL `fttcrat`. A API aplica automaticamente as migrações idempotentes `005` a `014` ao iniciar.

## Preparar o destino

1. No Coolify novo, crie os recursos na Hostinger. Reproduza a configuração do Coolify antigo, incluindo tipo de deploy, branch, revisão em produção e diretórios de cada recurso. Se o deploy usa o Compose deste repositório, publique a revisão escolhida no Git antes de configurar o painel para usá-la.
2. Configure o caminho do Compose como `docker-compose.yml` e os domínios para `api` (porta interna `3000`) e `app` (porta interna `80`).
3. Adicione no ambiente do recurso os valores de produção usados hoje para os segredos e integrações. Não copie credenciais internas do Coolify antigo nem coloque valores reais neste repositório.
4. Configure `DATABASE_URL` com a URL interna do PostgreSQL novo e confirme que a API e o banco compartilham uma rede. Remova do ambiente de destino qualquer `PUBLIC_DATABASE_URL` que aponte para o servidor antigo. O backend pode preferir essa URL quando detecta um hostname interno do Coolify.
5. Mantenha `JWT_SECRET` e `JWT_REFRESH_SECRET` iguais aos atuais para preservar sessões existentes. Mantenha as credenciais do R2 e o bucket atual para preservar as mídias.

## Variáveis do Compose

Obrigatórias:

- `DATABASE_URL`
- `JWT_SECRET`
- `JWT_REFRESH_SECRET`
- `ADMIN_PASS`

API, integrações e monetização (preencher conforme os recursos atualmente ativos):

- `PUBLIC_DATABASE_URL` (fallback opcional), `CORS_ORIGIN`, `SENTRY_DSN`
- `R2_ACCOUNT_ID`, `R2_ACCESS_KEY_ID`, `R2_SECRET_ACCESS_KEY`, `R2_BUCKET`, `R2_PUBLIC_URL`, `MEDIA_BASE_URL`
- `GEMINI_API_KEY`, `DEEPSEEK_API_KEY`, `DEEPSEEK_MODEL`, `DEEPSEEK_CHAT_MODEL`
- `GOOGLE_MAPS_API_KEY`, `GOOGLE_CLIENT_IDS`
- `GOOGLE_PLAY_SERVICE_ACCOUNT`, `PREMIUM_PRODUCT_ID`, `ANDROID_PACKAGE_NAME`
- `REWARD_REQUIRE_SSV`, `REWARD_COINS`, `REWARD_COINS_FULL`, `REWARD_DAILY_MAX`, `ADMOB_REWARDED_UNIT`, `FREE_AI`
- `ADMOB_PUBLISHER_ID`, `PRIVACY_CONTACT_EMAIL`

Frontend (Vite grava esses valores no bundle da imagem durante o build):

- `VITE_API_URL` (padrão atual: `https://api.fitcrat.pro/api/v1`)
- `VITE_R2_PUBLIC_DOMAIN`, `VITE_GOOGLE_MAPS_API_KEY`, `VITE_SENTRY_DSN`. Configure a chave privada do Gemini na API (`GEMINI_API_KEY`).

## Banco de dados e virada

1. Identifique a versão do PostgreSQL, as extensões e a conta usada pela API no servidor antigo. Exporte a base completa, incluindo o schema `fttcrat`, e guarde uma cópia fora do servidor antigo.
2. Restaure o dump em uma base de ensaio privada na Hostinger. Compare as contagens das tabelas principais e confira o acesso com a conta da API. Prepare o site e a API em endereços temporários e verifique `/health`, os logs de inicialização e uma rota que consulta o banco. Use uma conta de teste e evite operações que escrevam no R2 de produção durante o ensaio.
3. Confira os registros A, AAAA e CNAME existentes e planeje os certificados antes da virada. Durante a janela de manutenção, pause todas as fontes que escrevem no banco antigo, incluindo a API e tarefas agendadas. Gere o dump final, restaure em uma base limpa na Hostinger e valide as contagens antes de liberar a API nova.
4. Vire o DNS dos domínios públicos e valide HTTPS, login, dados, imagens, vídeos e integrações. Durante a propagação, mantenha a API antiga em manutenção ou encaminhando tráfego para a nova. Deve haver apenas um banco aceitando escritas de produção.
5. Preserve o banco antigo e os backups. Antes de o novo banco aceitar escritas, é possível voltar ao servidor antigo. Depois disso, uma reversão exige preservar ou conciliar as escritas novas antes de reativar o banco antigo.

O backup da instância Coolify protege a configuração do painel, mas não substitui o backup do PostgreSQL nem das mídias armazenadas fora do Coolify.

## Domínios a inventariar no Coolify antigo e no DNS

- `fitcrat.pro` e `www.fitcrat.pro` para o site, e `api.fitcrat.pro` para a API, conforme o README e os registros DNS observados.
- `fitcrat-api.appbr.pro` é o padrão no código Android e aparece no callback de anúncios. `fitcrat.appbr.pro` consta na ficha da Play Store para as páginas legais. Confira o destino desses endereços na configuração real e inclua os aliases ainda em uso na virada.

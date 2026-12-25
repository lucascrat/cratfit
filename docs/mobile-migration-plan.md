# Plano: app único Expo (iPhone + Android)

## Decisão
O app web (`app/` React/Vite/Capacitor) **não será mais usado como cliente**. O produto é o app nativo
único em **Expo (React Native)** para Android e iPhone (`mobile/`). O `api/` continua sendo o backend
(servidor) usado por esse app.

## Estado atual (mobile/)
Abas funcionais:
- **Início** — stats semanais, gráfico, histórico recente, feed social.
- **Corrida** — GPS (expo-location), distância/tempo/ritmo, salvar atividade.
- **Nutrição** — calorias do dia, refeições, busca/adição de alimentos.
- **Treino** — plano atual, exercícios, sessões do dia, registrar sessão.
- **Perfil** — perfil, idiomas, login.

## Próximas telas (ordem sugerida, todas só no mobile)
1. **Jejum** — cronômetro de jejum (planos 16:8, etc.), histórico local.
2. **Social** — comunidades, perfil social, feed/hub.
3. **Academia (Gym)** — exercícios, setup, treino, histórico de treinos.
4. **Configurações** — preferências, tema, conta.
5. **IA / Personal** — treinador pessoal e plano de treino.
6. **Detalhes/histórico** — ActivityDetails, NutritionHistory, WorkoutHistory, Explore/mapa.
7. **Admin** — painel administrativo (se necessário no app).

## Padrões
- Rotas em `src/app/` (Expo Router); telas secundárias como rotas empilhadas (`src/app/<nome>.tsx`).
- Texto em pt dentro de `tr('...')`; `en.json` e `es.json` em `src/i18n/`.
- Chamadas via `api()` em `src/api/client.ts`; serviços em `src/api/*.ts`.
- Persistência local: `expo-secure-store`.
- Antes de declarar pronto: `npm test`, `npx tsc --noEmit`, `npx expo lint`.
- Instalar pacotes com `npx @expo/agent-cli install <pkg>`.

## Build / lojas
- `npx eas-cli@latest build --profile development --platform ios` (dev build, pois módulos nativos como
  expo-location não rodam no Expo Go).
- `npx eas-cli@latest build --profile production --platform all` para App Store e Play Store.
- Android: mesma chave de upload (`hldevelopers.jks`, fora do git) e versionCode maior.

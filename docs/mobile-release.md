# Build e release — FitCrat (Expo / EAS)

App único (Android + iPhone) na pasta `mobile/`. Builds na nuvem pelo **EAS Build** (não precisa de Mac).
Submissão às lojas pelo **EAS Submit**.

## Pré-requisitos (uma vez só)

1. Conta Expo: `npx --yes eas-cli@16.0.0 login`
2. Vincular o projeto ao EAS (cria o `projectId` no `app.config.ts`):
   ```powershell
   cd mobile
   npx --yes eas-cli@16.0.0 init
   ```
3. iPhone — conta **Apple Developer** (paga). O EAS cria certificados e perfis.
4. Android — conta **Google Play Console**. Para a Play Store o AAB precisa ser assinado com a
   **mesma chave de upload** do app atual (`hldevelopers.jks`, fora do git). No EAS:
   `npx --yes eas-cli@16.0.0 credentials --platform android` → enviar o keystore existente.
5. Google Sign-In no iOS: criar credencial OAuth "iOS" no Google Cloud com o bundle `com.fitcrat.app`
   e preencher `EXPO_PUBLIC_GOOGLE_IOS_CLIENT_ID` e `GOOGLE_IOS_URL_SCHEME` (invertido) no `.env.local`.
6. Android: gerar/baixar o `google-services.json`? (não usado — o login Google usa o client id web).

## Versão

O `app.config.ts` guarda `version` (ex.: `1.1.0`), `ios.buildNumber` e `android.versionCode`
(`appVersionSource: "local"` no `eas.json`, incremento manual).
- **Sempre** aumente `android.versionCode` e `ios.buildNumber` antes de cada envio às lojas.
- A versão atual é `1.1.0` / Android versionCode `4` / iOS buildNumber `1`.

## Desenvolvimento (dev build — necessário para GPS/login social)

```powershell
cd mobile
npx --yes eas-cli@16.0.0 build --profile development --platform ios
npx --yes eas-cli@16.0.0 build --profile development --platform android
```

## Preview (APK interno Android)

```powershell
npx --yes eas-cli@16.0.0 build --profile preview --platform android
```

## Produção (App Store + Play Store)

```powershell
cd mobile
npx --yes eas-cli@16.0.0 build --profile production --platform all
```

## Enviar às lojas

```powershell
npx --yes eas-cli@16.0.0 submit --platform ios
npx --yes eas-cli@16.0.0 submit --platform android
```

Na primeira vez o `submit` pede:
- **iOS**: Apple ID, App Store Connect App ID e Apple Team ID (criar o app no App Store Connect com o bundle `com.fitcrat.app`).
- **Android**: caminho do JSON da **service account** do Google Play (permissão de "Release manager"), e o app já precisa existir na Play Console com o pacote `com.fitcrat.app`.

## Antes de cada release

```powershell
cd mobile
npm test
npx tsc --noEmit
npx expo lint
```

## Testar no celular pelo Expo Go (rápido, sem build)

```powershell
cd mobile
npx expo start --go --clear
```

Leia o QR code com o app **Expo Go** no Android (ou câmera no iPhone). O celular precisa estar na mesma
rede Wi-Fi do PC; se não conectar, use `npx expo start --go --tunnel`.
No Expo Go, o login por Google e por Apple fica desativado — entre com e-mail e senha.

> `expo-dev-client` foi removido das dependências para o app rodar no Expo Go. Antes de gerar builds de
> desenvolvimento pelo EAS, reinstale: `npx @expo/agent-cli install expo-dev-client`.

## Observações
- `expo-location` exige dev build para o GPS em segundo plano; no Expo Go a localização em primeiro plano funciona.
- `@react-native-google-signin/google-signin` não existe no Expo Go; o código já evita carregá-lo lá.
- `expo-location` já está nos plugins do `app.config.ts` com a mensagem de permissão de localização.
- `ITSAppUsesNonExemptEncryption: false` já configurado (dispensa a pergunta de criptografia da Apple).

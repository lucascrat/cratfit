# FitCrat — app Expo (iPhone e Android)

Novo app em Expo (React Native) que vai substituir o app Kotlin da pasta `android/`.
Usa o mesmo servidor (`api/`), o mesmo pacote `com.fitcrat.app` e as mesmas traduções (pt/en/es).

## Rodar no celular

```powershell
cd mobile
npm install
npx expo start --go
```

Abra o **Expo Go** no iPhone e leia o QR code com a câmera. No Expo Go não aparecem os logins
com Google e com Apple: eles precisam da versão de teste do app (abaixo).

## Versão de teste e lojas (EAS, na nuvem, sem Mac)

```powershell
npx eas-cli@latest login
npx eas-cli@latest build --profile development --platform ios      # versão de teste no iPhone
npx eas-cli@latest build --profile production --platform all       # App Store e Play Store
```

- iPhone: precisa da conta Apple Developer. O EAS cria os certificados.
- Android: a versão da Play Store precisa ser assinada com a mesma chave de upload do app atual
  (`hldevelopers.jks`, fora do git) e ter versionCode maior que o último enviado.

## Textos e idiomas

Escreva o texto em português dentro de `tr('...')`. A tradução fica em `src/i18n/en.json` e `es.json`.
`npm test` avisa se faltar algum texto.

## Antes de salvar

```powershell
npm test
npx tsc --noEmit
npx expo lint
```

import type { ExpoConfig } from 'expo/config';

/**
 * Configuração do app FitCrat (iPhone e Android). Valores que mudam por máquina ficam no arquivo .env
 * (veja .env.example). Mesmo pacote do app Android atual: com.fitcrat.app.
 */
const googleIosUrlScheme = process.env.GOOGLE_IOS_URL_SCHEME; // com.googleusercontent.apps.xxxx (cliente iOS do Google Cloud)

const config: ExpoConfig = {
  name: 'FitCrat',
  slug: 'fitcrat',
  version: '1.1.0',
  orientation: 'portrait',
  icon: './assets/images/icon.png',
  scheme: 'fitcrat',
  userInterfaceStyle: 'light',
  ios: {
    bundleIdentifier: 'com.fitcrat.app',
    buildNumber: '1',
    supportsTablet: false,
    usesAppleSignIn: true,
    config: { usesNonExemptEncryption: false },
  },
  android: {
    package: 'com.fitcrat.app',
    versionCode: 4,
    adaptiveIcon: {
      backgroundColor: '#0B3D1E',
      foregroundImage: './assets/images/android-icon-foreground.png',
      monochromeImage: './assets/images/android-icon-monochrome.png',
    },
    predictiveBackGestureEnabled: false,
  },
  plugins: [
    'expo-router',
    'expo-localization',
    'expo-secure-store',
    'expo-apple-authentication',
    ['expo-image-picker', { cameraPermission: 'O FitCrat usa a câmera para fotografar o seu prato.', photosPermission: 'O FitCrat acessa suas fotos para analisar o prato escolhido.', microphonePermission: false }],
    'expo-web-browser',
    // AdMob: o app do iPhone ainda não existe no AdMob, então usa o ID de exemplo do Google (sem anúncios lá)
    ['react-native-google-mobile-ads', { androidAppId: 'ca-app-pub-6105194579101073~2420161964', iosAppId: 'ca-app-pub-3940256099942544~1458002511', delayAppMeasurementInit: true }],
    'expo-iap',
    // chave do Google Maps (Android); no iPhone o mapa é o da Apple
    ['react-native-maps', { androidGoogleMapsApiKey: process.env.GOOGLE_MAPS_ANDROID_KEY }],
    [
      'expo-location',
      {
        locationWhenInUsePermission: 'O FitCrat usa sua localização para registrar o percurso da corrida.',
        locationAlwaysAndWhenInUsePermission: 'O FitCrat usa sua localização para registrar o percurso da corrida, também com a tela bloqueada.',
        // continua gravando com a tela bloqueada, sem pedir a permissão "o tempo todo" no Android
        isIosBackgroundLocationEnabled: true,
        isAndroidForegroundServiceEnabled: true,
      },
    ],
    ...(googleIosUrlScheme ? [['@react-native-google-signin/google-signin', { iosUrlScheme: googleIosUrlScheme }] as [string, object]] : []),
    [
      'expo-splash-screen',
      { backgroundColor: '#0B3D1E', image: './assets/images/splash-icon.png', imageWidth: 120 },
    ],
  ],
  experiments: { typedRoutes: true, reactCompiler: true },
  extra: {
    hasMapsKey: !!process.env.GOOGLE_MAPS_ANDROID_KEY,
    apiUrl: process.env.EXPO_PUBLIC_API_URL ?? 'https://fitcrat-api.appbr.pro/api/v1/',
    siteUrl: 'https://fitcrat-api.appbr.pro',
    googleWebClientId: process.env.EXPO_PUBLIC_GOOGLE_WEB_CLIENT_ID ?? '',
    googleIosClientId: process.env.EXPO_PUBLIC_GOOGLE_IOS_CLIENT_ID ?? '',
    eas: { projectId: '5e872cee-9bdb-43eb-89b6-8e6b36d4aeea' },
  },
};

export default config;

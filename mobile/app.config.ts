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
    'expo-web-browser',
    ...(googleIosUrlScheme ? [['@react-native-google-signin/google-signin', { iosUrlScheme: googleIosUrlScheme }] as [string, object]] : []),
    [
      'expo-splash-screen',
      { backgroundColor: '#0B3D1E', image: './assets/images/splash-icon.png', imageWidth: 120 },
    ],
  ],
  experiments: { typedRoutes: true, reactCompiler: true },
  extra: {
    apiUrl: process.env.EXPO_PUBLIC_API_URL ?? 'https://fitcrat-api.appbr.pro/api/v1/',
    siteUrl: 'https://fitcrat-api.appbr.pro',
    googleWebClientId: process.env.EXPO_PUBLIC_GOOGLE_WEB_CLIENT_ID ?? '',
    googleIosClientId: process.env.EXPO_PUBLIC_GOOGLE_IOS_CLIENT_ID ?? '',
    ...(process.env.EAS_PROJECT_ID ? { eas: { projectId: process.env.EAS_PROJECT_ID } } : {}),
  },
};

export default config;

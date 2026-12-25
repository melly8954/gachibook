import type { ExpoConfig } from 'expo/config';

const config: ExpoConfig = {
  name: '가치북',
  slug: 'gachibook',
  version: '1.0.0',
  orientation: 'portrait',
  icon: './assets/images/icon.png',
  scheme: 'gachibook',
  userInterfaceStyle: 'automatic',
  android: {
    package: 'com.gachibook.app',
    adaptiveIcon: {
      backgroundColor: '#FFFFFF',
      foregroundImage: './assets/images/android-icon-foreground.png',
      monochromeImage: './assets/images/android-icon-monochrome.png',
    },
  },
  plugins: [
    'expo-router',
    'expo-secure-store',
    ['expo-splash-screen', { backgroundColor: '#FFFFFF', image: './assets/images/splash-icon.png', imageWidth: 76 }],
  ],
  experiments: { typedRoutes: true },
  extra: {
    // Android 실기기에서는 PC의 IP를 넣는다. 휴대폰의 localhost는 휴대폰 자신이다
    apiUrl: process.env.EXPO_PUBLIC_API_URL ?? 'http://localhost:8080',
    // 호스트 대상 알림이 여는 웹 호스트 센터의 기준 주소 (001 research R14)
    webUrl: process.env.EXPO_PUBLIC_WEB_URL ?? 'http://localhost:3000',
  },
};

export default config;

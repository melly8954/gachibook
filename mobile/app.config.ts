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
    // 앱 푸시의 Firebase 설정. 커밋하지 않고 경로만 받으며, 없어도 Expo Go는 그대로 뜬다 (009 research R7)
    ...(process.env.GOOGLE_SERVICES_JSON && { googleServicesFile: process.env.GOOGLE_SERVICES_JSON }),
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
    // 채널 이름은 src/lib/notification/push.ts의 CHANNEL과 같음
    ['expo-notifications', { icon: './assets/images/android-icon-monochrome.png', defaultChannel: 'default' }],
  ],
  experiments: { typedRoutes: true },
  extra: {
    // Android 실기기에서는 PC의 IP를 넣는다. 휴대폰의 localhost는 휴대폰 자신이다
    apiUrl: process.env.EXPO_PUBLIC_API_URL ?? 'http://localhost:8080',
    // 호스트 대상 알림이 여는 웹 호스트 센터의 기준 주소 (001 research R14)
    webUrl: process.env.EXPO_PUBLIC_WEB_URL ?? 'http://localhost:3000',
    // 푸시 토큰을 받을 Expo 프로젝트. 비어 있으면 푸시를 쓰지 않는다 (009 research R7)
    expoProjectId: process.env.EXPO_PROJECT_ID,
  },
};

export default config;

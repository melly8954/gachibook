import Constants from 'expo-constants';

const extra = Constants.expoConfig?.extra as { apiUrl: string; webUrl: string; expoProjectId?: string };

/** 환경마다 다른 주소. 값은 app.config.ts가 정한다 (001 research R16) */
export const config = {
  apiUrl: extra.apiUrl,
  /** 호스트 센터를 열거나 공유 링크를 만들 때 쓰는 웹 기준 주소 (001 research R14) */
  webUrl: extra.webUrl,
  /** 푸시 토큰을 받을 Expo 프로젝트의 번호. 없으면 푸시를 쓰지 않는다 (009 research R7) */
  expoProjectId: extra.expoProjectId,
};

// 서버에서만 읽는 설정. .env 파일에 이름만 있고 값이 비어 있어도 개발용 기본값을 씀

/** API 서버의 주소 */
export const API_ORIGIN = process.env.API_ORIGIN || 'http://localhost:8080';

/** 손님이 여는 웹의 기준 주소. 서버가 메일 링크에 쓰는 값과 같다 */
export const WEB_BASE_URL = process.env.WEB_BASE_URL || 'http://localhost:3000';

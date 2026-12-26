import path from 'node:path';

/** 실제 서버로 도는 테스트의 환경 (002 T046). 서버와 빈 DB는 server의 e2eServer가 띄운다 */
export const API_PORT = 8180;
export const API_ORIGIN = `http://localhost:${API_PORT}`;

/** 이 주소를 부르면 서버와 DB가 스스로 끝난다 */
export const STOP_PORT = 8181;

/** 서버 로그. 보내지 않은 메일의 내용이 들어 있다 */
export const SERVER_LOG = path.resolve(import.meta.dirname, '../../server/build/e2e-server.log');

/** 처음 로그인을 마친 최고 관리자의 로그인. operator-first-login이 남기고 호스트 테스트(hosts.ts)가 이어 쓴다 */
export const ADMIN_LOGIN = path.resolve(import.meta.dirname, '../test-results/admin-login.json');

/** 시험용 최초 최고 관리자. 매번 새로 만드는 빈 DB에만 있다 */
export const BOOTSTRAP_ADMIN = {
  email: 'admin@gachibook.example',
  name: '박운영',
  password: 'Bootstrap-e2e-1!',
};

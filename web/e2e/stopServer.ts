import { STOP_PORT } from './realServer';

/** Windows에서는 강제로 끝난 서버가 DB를 남기므로, 서버가 스스로 끝나게 한다 */
export default async function stopServer() {
  await fetch(`http://127.0.0.1:${STOP_PORT}/stop`, { method: 'POST' }).catch(() => undefined);
}

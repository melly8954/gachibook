import { createHmac } from 'node:crypto';

const STEP_MS = 30_000;
const BASE32 = 'ABCDEFGHIJKLMNOPQRSTUVWXYZ234567';

/** 인증 앱을 흉내 내는 코드 생성기. 서버는 쓴 코드를 다시 받지 않으므로 늘 앞에서 쓴 것보다 뒤의 코드를 준다 */
export class Authenticator {
  private readonly secret: Buffer;
  private lastStep = 0;

  constructor(manualKey: string) {
    const bits = [...manualKey.replace(/[\s=]/g, '')].map((char) => BASE32.indexOf(char).toString(2).padStart(5, '0'));
    const bytes = bits.join('').match(/.{8}/g) ?? [];
    this.secret = Buffer.from(bytes.map((byte) => parseInt(byte, 2)));
  }

  async nextCode(): Promise<string> {
    const step = Math.max(Math.floor(Date.now() / STEP_MS), this.lastStep + 1);
    this.lastStep = step;
    // 서버는 한 칸 뒤의 코드까지 받으므로 그보다 이르면 기다림
    await new Promise((resolve) => setTimeout(resolve, Math.max(0, (step - 1) * STEP_MS - Date.now())));
    const counter = Buffer.alloc(8);
    counter.writeBigUInt64BE(BigInt(step));
    const hash = createHmac('sha1', this.secret).update(counter).digest();
    const offset = hash[hash.length - 1] & 0xf;
    return String((hash.readUInt32BE(offset) & 0x7fffffff) % 1_000_000).padStart(6, '0');
  }
}

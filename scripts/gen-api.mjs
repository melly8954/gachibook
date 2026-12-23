// 서버 명세 내보내기 → TypeScript 타입 생성 (001 research R4)
import { execSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';

const root = fileURLToPath(new URL('..', import.meta.url));
const gradlew = process.platform === 'win32' ? '.\\gradlew.bat' : './gradlew';

execSync(`${gradlew} exportOpenApi`, { cwd: `${root}/server`, stdio: 'inherit' });
execSync('pnpm --filter @gachibook/api-types generate', { cwd: root, stdio: 'inherit' });

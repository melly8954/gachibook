import { randomUUID } from 'node:crypto';
import { readFile } from 'node:fs/promises';

import { expect } from '@playwright/test';

import { SERVER_LOG } from './realServer';

/** 다른 테스트나 지난 실행과 겹치지 않는 이메일 */
export const newEmail = () => `e2e-${randomUUID()}@gachibook.example`;

/** 그 이메일로 간 마지막 메일에서 찾은 값. 메일은 응답 뒤에 나갈 수 있어 기다린다 */
async function findInMail(email: string, subject: string, pattern: RegExp): Promise<string> {
  let found: string | undefined;
  await expect
    .poll(async () => {
      const log = await readFile(SERVER_LOG, 'utf8');
      const mail = log.split(`받는 사람: ${email}`).slice(1).filter((text) => text.trimStart().startsWith(`제목: ${subject}`));
      found = mail.at(-1)?.match(pattern)?.[1];
      return found;
    })
    .toBeTruthy();
  return found as string;
}

export const signupCode = (email: string) => findInMail(email, '[가치북] 이메일 인증 코드', /^(\d{6})\r?$/m);

export const resetLink = (email: string) =>
  findInMail(email, '[가치북] 비밀번호 재설정', /^(http\S+\/password-reset\/confirm#token=\S+)$/m);

import { z } from 'zod';

export const PASSWORD_HINT = '영문, 숫자, 특수문자를 모두 포함해 8자 이상';
export const PHONE_PLACEHOLDER = '010-1234-5678';

const NAME_MAX_LENGTH = 50;
const EMAIL_MAX_LENGTH = 254;

export const email = z
  .string()
  .trim()
  .min(1, '이메일을 입력해 주세요.')
  .max(EMAIL_MAX_LENGTH, `이메일은 ${EMAIL_MAX_LENGTH}자 이하로 입력해 주세요.`)
  .regex(/^[^\s@]+@[^\s@]+$/, '이메일 형식에 맞게 입력해 주세요.');

// 004 C-08: 8자 이상이며 영문, 숫자, 특수문자를 모두 포함. 최종 판단은 서버가 한다
export const newPassword = z
  .string()
  .refine(
    (value) => [...value].length >= 8 && [/[A-Za-z]/, /[0-9]/, /[^\p{L}\p{Nd}\s]/u].every((rule) => rule.test(value)),
    '비밀번호는 8자 이상이며 영문, 숫자, 특수문자를 모두 포함해야 해요.',
  );

export const passwordConfirm = z.string().min(1, '비밀번호를 한 번 더 입력해 주세요.');
export const PASSWORD_MISMATCH = '비밀번호가 서로 달라요. 다시 입력해 주세요.';

export const name = z
  .string()
  .trim()
  .min(1, '이름을 입력해 주세요.')
  .refine((value) => [...value].length <= NAME_MAX_LENGTH, `이름은 ${NAME_MAX_LENGTH}자까지 쓸 수 있어요.`);

export const phone = z
  .string()
  .refine(
    (value) => /^(010\d{8}|01[16-9]\d{7,8})$/.test(value.replace(/[-\s]/g, '')),
    '휴대폰 번호를 확인해 주세요. 예: 010-1234-5678',
  );

/** 실수로 탈퇴하지 않게 확인 창에서 입력받는 문구 (004 C-18). 서버는 검사하지 않는다 */
export const WITHDRAW_PHRASE = '탈퇴하겠습니다';

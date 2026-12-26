/** 입력하는 동안 모양을 맞추는 값의 종류 (ui-design 8장 "입력 중 서식") */
export type InputFormat = 'phone' | 'businessNumber' | 'amount' | 'code';

const MAX_DIGITS: Record<InputFormat, number> = { phone: 11, businessNumber: 10, amount: Infinity, code: 6 };

const digitsOf = (text: string) => text.replace(/\D/g, '');

/** 저장할 자리만 남긴 숫자. 자릿수 제한으로 자르기 전의 값이다 */
function clean(format: InputFormat, text: string): string {
  if (format === 'amount') {
    // 소수점을 그냥 지우면 45000.50이 4,500,050이 됨
    return digitsOf(text.split('.')[0]!).replace(/^0+(?=\d)/, '');
  }
  if (format === 'phone' && /^\s*\+\s*82/.test(text)) {
    return `0${digitsOf(text).slice(2).replace(/^0/, '')}`;
  }
  return digitsOf(text);
}

function phoneGroups(digits: string): string[] {
  if (!digits.startsWith('0')) {
    return [digits];
  }
  const areaLength = digits.startsWith('02') ? 2 : 3;
  const rest = digits.slice(areaLength);
  // 010은 가운데가 늘 네 자리. 다른 번호는 여덟 자리를 다 넣기 전까지 세 자리로 봄
  const middle = digits.startsWith('010') || rest.length > 7 ? 4 : 3;
  return [digits.slice(0, areaLength), rest.slice(0, middle), rest.slice(middle)];
}

function shape(format: InputFormat, digits: string): string {
  switch (format) {
    case 'phone':
      return phoneGroups(digits).filter(Boolean).join('-');
    case 'businessNumber':
      return [digits.slice(0, 3), digits.slice(3, 5), digits.slice(5)].filter(Boolean).join('-');
    case 'amount':
      return digits.replace(/\B(?=(\d{3})+$)/g, ',');
    case 'code':
      return digits;
  }
}

/**
 * 고친 직후의 글자를 서식에 맞춘 결과와 커서가 있을 자리
 *
 * @param caret 고친 직후의 커서 자리. 커서 뒤의 숫자 개수를 지켜 새 자리를 정한다
 */
export function formatEdit(format: InputFormat, raw: string, caret: number): { text: string; caret: number } {
  // 전각 숫자를 보통 숫자로 바꿈. 글자 수가 달라질 수 있어 커서 앞뒤를 따로 바꾼다
  const before = raw.slice(0, caret).normalize('NFKC');
  const after = raw.slice(caret).normalize('NFKC');
  const all = clean(format, before + after);
  const max = format === 'phone' && all.startsWith('02') ? 10 : MAX_DIGITS[format];
  const digits = all.slice(0, max);
  const text = shape(format, digits);

  // 소수점 아래는 버려지므로 커서 뒤의 숫자로 세지 않음
  const kept = format !== 'amount' ? after : before.includes('.') ? '' : after.split('.')[0]!;
  const overflow = all.length - digits.length;
  let remaining = Math.min(digits.length, Math.max(0, digitsOf(kept).length - overflow));
  let at = text.length;
  while (at > 0 && (remaining > 0 || !/\d/.test(text[at - 1]!))) {
    at -= 1;
    if (/\d/.test(text[at]!)) {
      remaining -= 1;
    }
  }
  return { text, caret: at };
}

/** 입력하는 중의 표시 형태. 다 넣은 값은 보여 줄 때의 형식 함수와 모양이 같다 */
export function formatInput(format: InputFormat, text: string): string {
  return formatEdit(format, text, text.length).text;
}

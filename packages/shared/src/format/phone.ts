/** 숫자만 저장한 휴대폰 번호의 표시 형태. 예: 010-1234-5678 (004 research R10) */
export function formatPhone(phone: string): string {
  return phone.replace(/^(\d{3})(\d{3,4})(\d{4})$/, '$1-$2-$3');
}

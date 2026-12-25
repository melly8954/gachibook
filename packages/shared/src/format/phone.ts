/** 숫자만 저장한 연락처의 표시 형태. 예: 010-1234-5678, 02-123-4567 (004 research R10, 005 research R10) */
export function formatPhone(phone: string): string {
  return phone.replace(/^(02|\d{3})(\d{3,4})(\d{4})$/, '$1-$2-$3');
}

/** 숫자만 저장한 사업자등록번호의 표시 형태. 예: 123-45-67890 (005 research R10) */
export function formatBusinessNumber(businessNumber: string): string {
  return businessNumber.replace(/^(\d{3})(\d{2})(\d{5})$/, '$1-$2-$3');
}

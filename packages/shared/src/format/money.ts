/** 금액 표기. 예: 45,000원 (001 FR-006). 0원의 표시는 006 FR-009를 따르므로 부르는 쪽에서 처리한다 */
export function formatMoney(value: number): string {
  return `${String(value).replace(/\B(?=(\d{3})+$)/g, ',')}원`;
}

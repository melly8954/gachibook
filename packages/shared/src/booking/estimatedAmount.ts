/** 예상 금액. 서버는 신청할 때 받은 1인당 가격으로 같은 값을 낸다 (008 FR-013) */
export const estimatedAmount = (unitPrice: number, people: number): number => unitPrice * people;

import { formatMoney } from './money';

const MAN = 10_000;

/** 가격 구간의 표시 문구. 하한 이상 상한 미만이고, 상한이 null이면 끝이 없다. 예: 3만~5만 원 (003 research R10) */
export function formatPriceRange(lowerBound: number, upperBound: number | null): string {
  if (upperBound === null) {
    return `${amount(lowerBound)} 이상`;
  }
  if (lowerBound === 0 && upperBound === 1) {
    return '무료';
  }
  // 1원부터인 구간은 무료를 뺀 것이라 손님에게는 상한만 뜻이 있음
  if (lowerBound <= 1) {
    return `${amount(upperBound)} 미만`;
  }
  if (isManUnit(lowerBound) && isManUnit(upperBound)) {
    return `${man(lowerBound)}~${man(upperBound)} 원`;
  }
  return `${formatMoney(lowerBound)}~${formatMoney(upperBound)}`;
}

const isManUnit = (value: number) => value > 0 && value % MAN === 0;
const man = (value: number) => formatMoney(value / MAN).replace('원', '만');
const amount = (value: number) => (isManUnit(value) ? `${man(value)} 원` : formatMoney(value));

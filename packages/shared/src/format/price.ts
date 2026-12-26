import { formatMoney } from './money';

/** 프로그램 가격 표기. 0원은 "무료"다 (006 FR-009) */
export const formatPrice = (value: number): string => (value === 0 ? '무료' : formatMoney(value));

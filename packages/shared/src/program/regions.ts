import type { ProgramConditions } from './searchParams';

export type PickedRegions = Pick<ProgramConditions, 'sido' | 'regionCode'>;

/** 시·도의 짧은 이름. 예: 서울특별시 → 서울, 충청북도 → 충북 */
export function shortSidoName(name: string): string {
  const split = /^(충청|전라|경상)([남북])도$/.exec(name);
  return split ? `${split[1]!.slice(0, 1)}${split[2]}` : name.replace(/(특별자치|특별|광역)?[시도]$/, '');
}

/** 고른 지역을 켜거나 끈다. 두 자리는 시·도 전체, 다섯 자리는 시·군·구이고, 한 시·도에서는 둘 중 하나만 남는다 (007 C-02) */
export function toggleRegion({ sido, regionCode }: PickedRegions, code: string): PickedRegions {
  const isWhole = code.length === 2;
  const isOn = isWhole ? sido.includes(code) : regionCode.includes(code);
  if (isOn) {
    return { sido: sido.filter((one) => one !== code), regionCode: regionCode.filter((one) => one !== code) };
  }
  return isWhole
    ? { sido: [...sido, code], regionCode: regionCode.filter((one) => !one.startsWith(code)) }
    : { sido: sido.filter((one) => !code.startsWith(one)), regionCode: [...regionCode, code] };
}

import type { components } from '@gachibook/api-types';

/** 배너가 저절로 넘어가는 간격 (010 C-01) */
export const BANNER_INTERVAL_MS = 5000;

/** 다음(1)이나 이전(-1) 배너의 번호(0부터). 마지막과 처음이 이어진다 */
export const stepBanner = (index: number, step: 1 | -1, count: number): number => (index + step + count) % count;

/** 배너가 놓인 자리. 두 장 이상이면 맨 앞에 마지막 배너의 복제본이 있어 하나씩 밀린다 (010 research R11) */
export const bannerSlot = (index: number): number => index + 1;

/** 그 자리에 놓인 배너의 번호. 복제본이면 원래 배너의 번호다 */
export const bannerAt = (slot: number, count: number): number => (slot - 1 + count) % count;

type BannerLink = components['schemas']['PublicBannerLink'];

/** 배너를 누르면 갈 곳. 웹과 앱의 경로가 같다. 연결하지 않았으면 null (010 contracts/screens.md 2장) */
export function bannerPath({ type, id }: BannerLink): string | null {
  switch (type) {
    case 'PROGRAM':
      return `/programs/${id}`;
    case 'CATEGORY':
      return `/programs?categoryId=${id}`;
    case 'NOTICE':
      return `/notices/${id}`;
    case 'NONE':
      return null;
  }
}

const RATIO = 2;
// 픽셀로 자르다 생기는 작은 차이는 알리지 않음 (010 research R5)
const RATIO_TOLERANCE = 0.01;

/** 배너 이미지로 알맞은 가로 2:1인지 */
export const isBannerRatio = (width: number, height: number): boolean =>
  Math.abs(width / height / RATIO - 1) <= RATIO_TOLERANCE;

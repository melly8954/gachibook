import type { components } from '@gachibook/api-types';
import { formatAdminDateTime } from '@gachibook/shared';
import { z } from 'zod';

export type AdminBanner = components['schemas']['AdminBanner'];

export const BANNERS_API = '/api/admin/banners';
export const BANNERS_PATH = '/admin/banners';

/** 노출 기간의 칸. 값은 한국 시각이고, 끝이 시작보다 뒤인지는 서버가 확인한다 */
export const periodSchema = {
  startsAt: z.string().min(1, '노출 시작을 입력하십시오.'),
  endsAt: z.string().min(1, '노출 끝을 입력하십시오.'),
};

type Period = { startsAt: string; endsAt: string };

/** 기기 시간대와 관계없이 한국 시각으로 채움 */
export const toPeriodValues = ({ startsAt, endsAt }: Period): Period => ({
  startsAt: formatAdminDateTime(startsAt).replace(' ', 'T'),
  endsAt: formatAdminDateTime(endsAt).replace(' ', 'T'),
});

export const toPeriodRequest = ({ startsAt, endsAt }: Period): Period => ({
  startsAt: `${startsAt}:00+09:00`,
  endsAt: `${endsAt}:00+09:00`,
});

export const formatPeriod = ({ startsAt, endsAt }: Period) =>
  `${formatAdminDateTime(startsAt)} ~ ${formatAdminDateTime(endsAt)}`;

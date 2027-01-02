import type { components } from '@gachibook/api-types';
import { formatBusinessNumber, formatPhone } from '@gachibook/shared';
import { z } from 'zod';

type HostInfoView = components['schemas']['HostInfoView'];

export const INTRO_MAX_LENGTH = 1000;

const digits = (value: string) => value.replace(/[-\s]/g, '');

/** 앞뒤 공백을 뺀 글이 1자에서 `max`자까지인지 확인. 서버와 같이 글자 단위로 센다 */
const text = (max: number, empty: string, tooLong: string) =>
  z
    .string()
    .trim()
    .min(1, empty)
    .refine((value) => [...value].length <= max, tooLong);

export const activityName = text(30, '활동명을 입력해 주세요.', '활동명은 30자까지 쓸 수 있어요.');

/** 입점 신청과 호스트 프로필의 양식이 함께 가지는 칸 (005 data-model 1장). 최종 판단은 서버가 한다 */
export const hostInfoShape = {
  kind: z.enum(['INDIVIDUAL', 'BUSINESS']),
  intro: text(INTRO_MAX_LENGTH, '소개를 입력해 주세요.', '소개는 1,000자까지 쓸 수 있어요.'),
  phone: z.string().refine((value) => /^0\d{8,10}$/.test(digits(value)), '연락처를 확인해 주세요. 예: 02-123-4567'),
  businessName: z.string().trim(),
  businessNumber: z.string().trim(),
};

type HostInfoValues = z.infer<z.ZodObject<typeof hostInfoShape>>;

/** 사업자이면 상호와 사업자등록번호를 확인 (005 FR-001) */
export function checkBusiness(
  { kind, businessName, businessNumber }: Omit<HostInfoValues, 'intro' | 'phone'>,
  context: z.RefinementCtx,
) {
  if (kind !== 'BUSINESS') {
    return;
  }
  const report = (path: string, message: string) => context.addIssue({ code: 'custom', path: [path], message });
  if (!businessName) {
    report('businessName', '상호를 입력해 주세요.');
  } else if ([...businessName].length > 100) {
    report('businessName', '상호는 100자까지 쓸 수 있어요.');
  }
  if (!/^\d{10}$/.test(digits(businessNumber))) {
    report('businessNumber', '사업자등록번호 10자리를 확인해 주세요.');
  }
}

/** 저장된 호스트 정보를 채운 양식의 값. 없으면 빈 양식이다 */
export const toHostInfoValues = (info: Omit<HostInfoView, 'activityName'> | null): HostInfoValues => ({
  kind: info?.kind ?? 'INDIVIDUAL',
  intro: info?.intro ?? '',
  phone: formatPhone(info?.phone ?? ''),
  businessName: info?.businessName ?? '',
  businessNumber: formatBusinessNumber(info?.businessNumber ?? ''),
});

/** 서버에 보낼 호스트 정보. 개인이면 적어 둔 사업자 정보를 보내지 않는다 */
export const toHostInfoForm = ({ kind, intro, phone, businessName, businessNumber }: HostInfoValues) => ({
  kind,
  intro,
  phone,
  businessName: kind === 'BUSINESS' ? businessName : null,
  businessNumber: kind === 'BUSINESS' ? digits(businessNumber) : null,
});

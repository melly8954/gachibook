import type { components } from '@gachibook/api-types';

export type TermsType = components['schemas']['PublicTerms']['type'];
type TermsStatus = components['schemas']['AdminTermsVersion']['status'];

/** 약관의 종류. 화면에 보이는 순서이며, `slug`는 C-15의 경로에 쓴다 (003 screens 1장) */
export const TERMS_KINDS = [
  { type: 'TERMS_OF_SERVICE', slug: 'service', label: '이용약관' },
  { type: 'PRIVACY_CONSENT', slug: 'privacy-consent', label: '개인정보 수집·이용 동의문' },
  { type: 'PRIVACY_POLICY', slug: 'privacy-policy', label: '개인정보처리방침' },
] as const satisfies { type: TermsType; slug: string; label: string }[];

/** 약관 버전의 상태 이름 (003 data-model 3장) */
export const TERMS_STATUS_LABELS: Record<TermsStatus, string> = {
  UPCOMING: '시행 예정',
  CURRENT: '현재',
  PREVIOUS: '이전',
};

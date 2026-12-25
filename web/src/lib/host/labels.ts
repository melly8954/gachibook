import type { components } from '@gachibook/api-types';

type HostKind = components['schemas']['HostInfoView']['kind'];
type ReviewType = components['schemas']['HostReviewSummary']['type'];

/** 호스트의 구분 (005 FR-001) */
export const HOST_KIND_LABELS: Record<HostKind, string> = { INDIVIDUAL: '개인', BUSINESS: '사업자' };

/** 심사 요청의 종류 (005 A-04) */
export const REVIEW_TYPE_LABELS: Record<ReviewType, string> = { ONBOARDING: '입점 신청', NAME_CHANGE: '활동명 변경' };

import type { components } from '@gachibook/api-types';
import { TERMS_KINDS, type TermsType } from '@gachibook/shared';

export type AdminTerms = components['schemas']['AdminTermsVersion'];
export type AdminTermsSummary = components['schemas']['AdminTermsSummary'];

export const TERMS_API = '/api/admin/terms';

export const toTermsType = (value: unknown): TermsType =>
  (TERMS_KINDS.find(({ type }) => type === value) ?? TERMS_KINDS[0]).type;

export const termsLabel = (type: TermsType) => TERMS_KINDS.find((kind) => kind.type === type)?.label ?? '';

export const termsListPath = (type: TermsType) => `/admin/terms?type=${type}`;

/** 주소의 버전 ID. 번호가 아니면 서버에 묻지 않고 E-01을 보인다 */
export const isTermsId = (id: string) => /^\d{1,15}$/.test(id);

import type { components } from '@gachibook/api-types';

export type AdminNotice = components['schemas']['AdminNotice'];
export type AdminNoticeSummary = components['schemas']['AdminNoticeSummary'];

export const NOTICES_API = '/api/admin/notices';
export const NOTICES_PATH = '/admin/notices';

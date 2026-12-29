import type { components } from '@gachibook/api-types';

import { apiFetch } from '@/lib/api/client';

export type HostProfile = components['schemas']['HostProfileView'];

export const PROFILE_API = '/api/host/profile';

export const readProfile = () => apiFetch<HostProfile>(PROFILE_API);

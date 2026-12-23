import type { components } from './schema';

export type { components, operations, paths } from './schema';

export type ApiError = components['schemas']['ApiError'];
export type ApiFieldError = components['schemas']['ApiFieldError'];
export type ErrorCode = ApiError['code'];

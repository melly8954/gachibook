/** 운영 조회 API (011 contracts/operations-api.md) */
export const ADMIN_MEMBERS_API = '/api/admin/members';
export const ADMIN_PROGRAMS_API = '/api/admin/programs';
export const ADMIN_BOOKINGS_API = '/api/admin/bookings';

/** 백오피스 화면의 주소 (011 contracts/screens.md 1장) */
export const ADMIN_MEMBERS_PATH = '/admin/members';
export const ADMIN_PROGRAMS_PATH = '/admin/programs';
export const ADMIN_BOOKINGS_PATH = '/admin/bookings';

export const adminHostPath = (memberId: number) => `/admin/hosts/${memberId}`;
export const adminMemberPath = (memberId: number) => `${ADMIN_MEMBERS_PATH}/${memberId}`;
export const adminProgramPath = (id: number) => `${ADMIN_PROGRAMS_PATH}/${id}`;
export const adminBookingPath = (id: number) => `${ADMIN_BOOKINGS_PATH}/${id}`;

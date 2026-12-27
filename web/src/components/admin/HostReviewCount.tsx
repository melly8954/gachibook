import { PendingCount } from '@/components/layout/PendingCount';

/** 심사를 처리한 화면은 이 키의 데이터를 다시 읽게 한다 */
export const PENDING_COUNT_API = '/api/admin/host-reviews/pending-count';

/** "입점 신청" 메뉴 옆의 심사 대기 건수 (005 FR-002) */
export const HostReviewCount = () => <PendingCount api={PENDING_COUNT_API} label="심사 대기" />;

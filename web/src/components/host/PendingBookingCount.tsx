import { PendingCount } from '@/components/layout/PendingCount';
import { PENDING_BOOKINGS_API } from '@/lib/host/bookings';

/** "예약" 메뉴 옆의 처리 대기 건수 (009 FR-003) */
export const PendingBookingCount = () => <PendingCount api={PENDING_BOOKINGS_API} label="처리 대기" />;

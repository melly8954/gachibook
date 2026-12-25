import { Screen } from '@/components/layout/Screen';
import { MemberOnly } from '@/components/member/MemberOnly';

// TODO: 내 예약 화면 내용 (specs/008-booking)
export default function BookingsScreen() {
  return (
    <Screen tab title="내 예약">
      <MemberOnly>{() => null}</MemberOnly>
    </Screen>
  );
}

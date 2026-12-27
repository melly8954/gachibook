import { HomeScreen } from '@/components/home/HomeScreen';
import { Screen } from '@/components/layout/Screen';

/** C-01 홈 (010 FR-004) */
export default function HomeTab() {
  return (
    <Screen tab title="홈">
      <HomeScreen />
    </Screen>
  );
}

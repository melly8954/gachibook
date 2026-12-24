import { ScreenHeader } from '@/components/layout/ScreenHeader';
import { ThemePicker } from '@/components/theme/ThemePicker';

export default function Page() {
  return (
    <>
      <ScreenHeader title="화면 모드" />
      <ThemePicker />
    </>
  );
}

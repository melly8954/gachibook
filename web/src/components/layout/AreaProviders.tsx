import { ToastProvider } from '@/components/feedback/Toast';
import { ApiProvider } from '@/lib/api/ApiProvider';
import type { Area } from '@/lib/area/area';
import { AreaProvider } from '@/lib/area/AreaProvider';

/** 영역 레이아웃이 함께 쓰는 감싸개 */
export function AreaProviders({ area, children }: { area: Area; children: React.ReactNode }) {
  return (
    <AreaProvider area={area}>
      <ApiProvider>
        <ToastProvider>{children}</ToastProvider>
      </ApiProvider>
    </AreaProvider>
  );
}

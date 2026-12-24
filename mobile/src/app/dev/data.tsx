import { useQuery } from '@tanstack/react-query';

import { Screen } from '@/components/layout/Screen';
import { QueryView } from '@/components/list/QueryView';
import { AppText } from '@/components/ui/AppText';
import { apiFetch } from '@/lib/api/client';

/** 실제 서버를 부른다. 서버가 꺼져 있거나 비행기 모드면 E-03이 보인다 */
export default function DevDataScreen() {
  const query = useQuery({ queryKey: ['dev-data'], queryFn: () => apiFetch<unknown>('/api/categories') });
  return (
    <Screen title="서버에서 불러오기">
      <QueryView query={query}>{(data) => <AppText>{JSON.stringify(data, null, 2)}</AppText>}</QueryView>
    </Screen>
  );
}

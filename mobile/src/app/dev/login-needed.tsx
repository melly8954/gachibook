import { ApiClientError } from '@gachibook/shared';
import { useQuery } from '@tanstack/react-query';

import { Screen } from '@/components/layout/Screen';
import { QueryView } from '@/components/list/QueryView';

export default function DevLoginNeededScreen() {
  const query = useQuery({
    queryKey: ['dev-login-needed'],
    queryFn: async (): Promise<null> => {
      throw new ApiClientError(401, null);
    },
  });
  return (
    <Screen title="로그인이 필요한 화면">
      <QueryView query={query}>{() => null}</QueryView>
    </Screen>
  );
}

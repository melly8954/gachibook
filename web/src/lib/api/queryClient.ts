import { MutationCache, QueryCache, QueryClient } from '@tanstack/react-query';

/** 화면 데이터 불러오기의 기본값 (001 research R13) */
export function createQueryClient(onError: (error: unknown) => void): QueryClient {
  return new QueryClient({
    queryCache: new QueryCache({ onError }),
    mutationCache: new MutationCache({ onError }),
    defaultOptions: {
      queries: {
        // 채널 사이의 상태가 같게, 화면이 열릴 때마다 서버에서 다시 받음 (001 SC-002)
        staleTime: 0,
        refetchOnMount: true,
        // 창에 돌아올 때마다 개인정보 접근 기록이 쌓이는 것을 막음 (012 FR-002)
        refetchOnWindowFocus: false,
        // 실패하면 바로 알리고 사용자가 다시 시도 (001 FR-013, FR-015)
        retry: false,
        // 네트워크가 끊겨도 기다리지 않고 일시 오류로 보임
        networkMode: 'always',
      },
      mutations: { networkMode: 'always' },
    },
  });
}

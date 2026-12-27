import type { ErrorCode } from '@gachibook/api-types';
import { ApiClientError, errorKind } from '@gachibook/shared';
import { useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';

import { currentStatus } from '@/components/feedback/ConflictNotice';
import { useToast } from '@/components/feedback/Toast';
import { apiFetch } from '@/lib/api/client';
import { useActionError } from '@/lib/api/useActionError';
import { useArea } from '@/lib/area/AreaProvider';

type ProcessOptions = {
  /** 처리한 뒤 다시 읽을 데이터의 키. 처리 API는 바뀐 내용을 돌려주지 않는다 (005 host-api 3장) */
  reload: string[];
  /** 상태 값의 화면 이름 */
  statusLabels: Record<string, string>;
  /** 거절되면 화면이 옛 내용이라는 뜻이라, 알린 뒤 다시 읽을 오류 */
  staleCodes?: ErrorCode[];
};

type Request = {
  method?: 'POST' | 'PUT' | 'DELETE';
  json?: unknown;
  /** 서버의 안내 문구 대신 보일 문구. 없으면 null을 돌려준다 */
  toMessage?: (error: ApiClientError) => string | null;
};

/**
 * 목록이나 읽기 상세에서 승인, 정지, 삭제 같은 처리를 하고 화면의 데이터를 다시 읽는다 (005 screens 2장)
 *
 * 이미 처리된 건이면 현재 상태를 알리고 다시 읽는다. 그사이 내용이 바뀌었으면 `conflict`에 담아 화면이 안내하게 한다.
 */
export function useProcess<Name extends string>({ reload, statusLabels, staleCodes = [] }: ProcessOptions) {
  const toast = useToast();
  const { copy } = useArea();
  const showActionError = useActionError();
  const queryClient = useQueryClient();
  const [pending, setPending] = useState<Name | 'reload' | null>(null);
  const [conflict, setConflict] = useState<ApiClientError | null>(null);

  // 다시 읽는 동안에도 누를 수 없게, 끝날 때까지 기다림
  const readAgain = async () => {
    await Promise.all(reload.map((key) => queryClient.invalidateQueries({ queryKey: [key] })));
    setConflict(null);
  };

  /** 처리한 뒤 서버의 응답을 `data`에 담아 돌려준다. 실패하면 알리고 null을 돌려준다. `done`은 처리했다는 안내다 */
  const run = async <T>(
    name: Name,
    path: string,
    done: string | ((data: T) => string),
    { method = 'POST', json, toMessage }: Request = {},
  ): Promise<{ data: T } | null> => {
    setPending(name);
    try {
      const data = await apiFetch<T>(path, { method, json });
      toast.success(typeof done === 'string' ? done : done(data));
      await readAgain();
      return { data };
    } catch (error) {
      const message = error instanceof ApiClientError ? toMessage?.(error) : null;
      if (message) {
        toast.error(message);
        return null;
      }
      if (error instanceof ApiClientError && error.code && staleCodes.includes(error.code)) {
        showActionError(error);
        await readAgain();
        return null;
      }
      switch (errorKind(error)) {
        case 'conflictModified':
          setConflict(error as ApiClientError);
          break;
        case 'alreadyProcessed': {
          const status = currentStatus(error as ApiClientError);
          toast.error(copy.processedTitle + (status ? ` 현재 상태: ${statusLabels[status] ?? status}` : ''));
          await readAgain();
          break;
        }
        case 'notFound':
          showActionError(error);
          await readAgain();
          break;
        default:
          showActionError(error);
      }
      return null;
    } finally {
      setPending(null);
    }
  };

  return {
    run,
    pending,
    conflict,
    /** 동시 수정 안내에서 최신 내용을 다시 읽는다 */
    reloadLatest: async () => {
      setPending('reload');
      await readAgain();
      setPending(null);
    },
  };
}

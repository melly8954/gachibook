import { ApiClientError, errorKind } from '@gachibook/shared';
import { useState } from 'react';

import { isConflict } from '@/components/feedback/ConflictNotice';
import { useToast } from '@/components/feedback/Toast';
import { useActionError } from '@/lib/api/useActionError';

export const NEW_ROW = 'new';

/** 고치기를 마친 뒤 초점을 돌려줄 버튼의 id */
export const editButtonId = (id: number) => `edit-${id}`;

/**
 * 목록 안 편집의 상태. 한 번에 한 행만 고치고, 고치는 동안 다른 행은 바꿀 수 없다 (003 research R8)
 *
 * @param reload 목록을 서버에서 다시 받는 일. 실패하면 오류를 던진다
 */
export function useInlineEdit(reload: () => Promise<unknown>) {
  const [editing, setEditing] = useState<number | typeof NEW_ROW | null>(null);
  const [pending, setPending] = useState(false);
  const [conflict, setConflict] = useState<ApiClientError | null>(null);
  const toast = useToast();
  const showActionError = useActionError();

  /**
   * 행의 양식을 거치지 않는 처리. 실패하면 이유를 알리고 false를 돌려준다
   *
   * @param staleMessages 목록이 옛 내용이라 거절된 오류의 코드와 안내. 알린 뒤 목록을 다시 받는다
   */
  const run = async (action: () => Promise<void>, staleMessages: Record<string, string> = {}): Promise<boolean> => {
    setPending(true);
    try {
      await action();
      setConflict(null);
      return true;
    } catch (error) {
      if (isConflict(error)) {
        setConflict(error);
      } else {
        const staleMessage = error instanceof ApiClientError && error.code ? staleMessages[error.code] : undefined;
        if (staleMessage) {
          toast.error(staleMessage);
        } else {
          showActionError(error);
        }
        if (staleMessage || errorKind(error) === 'notFound') {
          // 다른 운영자가 이미 지운 항목처럼 옛 내용이 목록에 남지 않게 함. 이것도 실패하면 목록이 스스로 알림
          await reload().catch(() => undefined);
        }
      }
      return false;
    } finally {
      setPending(false);
    }
  };

  return {
    editing,
    conflict,
    pending,
    /** 고치는 중이거나 처리 중. 다른 행의 버튼과 순서 바꾸기를 막는다 */
    busy: editing !== null || pending,
    run,
    reloadConflict: () => run(async () => void (await reload())),
    edit: (target: number | typeof NEW_ROW) => {
      setConflict(null);
      setEditing(target);
    },
    close: () => {
      const closed = editing;
      setEditing(null);
      if (typeof closed === 'number') {
        // 양식이 사라지며 초점을 잃지 않게 그 행의 수정 버튼으로 돌려줌
        requestAnimationFrame(() => document.getElementById(editButtonId(closed))?.focus());
      }
    },
  };
}

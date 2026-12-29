import { useState } from 'react';

import { isConflict } from '@/components/feedback/ConflictNotice';
import { useToast } from '@/components/feedback/Toast';
import { useActionError } from '@/lib/api/useActionError';

import type { ProfileSaver } from './useProfileSave';

/** 바꾸는 즉시 하는 사진의 저장. 저장했는지를 돌려주고, 실패하면 이유를 알린다 (005 H-09) */
export function useImageSave({ save, reload }: ProfileSaver) {
  const toast = useToast();
  const showActionError = useActionError();
  const [saving, setSaving] = useState(false);

  const saveImages = async (change: Parameters<ProfileSaver['save']>[0], done: string): Promise<boolean> => {
    setSaving(true);
    try {
      await save(change);
      toast.success(done);
      return true;
    } catch (error) {
      showActionError(error);
      if (isConflict(error)) {
        // 옛 version으로는 다시 해도 거절되므로 최신 사진을 보임
        await reload().catch(() => undefined);
      }
      return false;
    } finally {
      setSaving(false);
    }
  };
  return { saving, saveImages };
}

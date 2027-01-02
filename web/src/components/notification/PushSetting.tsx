'use client';

import { useQuery, useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';

import { useToast } from '@/components/feedback/Toast';
import { QueryView } from '@/components/list/QueryView';
import { apiFetch } from '@/lib/api/client';
import { useActionError } from '@/lib/api/useActionError';

import { SwitchRow } from './SwitchRow';

type PushSettingProps<Name extends string> = {
  api: string;
  /** 설정 값의 이름 */
  name: Name;
  /** '푸시'로 끝나는 이름 */
  label: string;
  description?: string;
};

/** 끌 수 있는 푸시 하나. 누르면 바로 저장한다 (009 FR-005) */
export function PushSetting<Name extends string>({
  api,
  name,
  label,
  description = '꺼도 알림함에는 쌓여요.',
}: PushSettingProps<Name>) {
  type Settings = Record<Name, boolean>;
  const queryClient = useQueryClient();
  const toast = useToast();
  const showActionError = useActionError();
  const query = useQuery({ queryKey: [api], queryFn: () => apiFetch<Settings>(api) });
  const [saving, setSaving] = useState(false);

  const save = async (on: boolean) => {
    setSaving(true);
    try {
      queryClient.setQueryData([api], await apiFetch<Settings>(api, { method: 'PUT', json: { [name]: on } }));
      toast.success(`${label}를 ${on ? '켰어요' : '껐어요'}.`);
    } catch (error) {
      showActionError(error);
    } finally {
      setSaving(false);
    }
  };

  return (
    <QueryView query={query} section loading={<div aria-busy className="h-14 rounded-control bg-surface" />}>
      {(settings) => (
        <SwitchRow
          label={label}
          description={description}
          checked={settings[name]}
          disabled={saving}
          onChange={(on) => void save(on)}
        />
      )}
    </QueryView>
  );
}

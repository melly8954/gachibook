'use client';

import { useQuery, useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';

import { Switch } from '@/components/form/Switch';
import { QueryView } from '@/components/list/QueryView';
import { apiFetch } from '@/lib/api/client';
import { useActionError } from '@/lib/api/useActionError';

type PushSettingProps<Name extends string> = {
  api: string;
  /** 설정 값의 이름 */
  name: Name;
  label: string;
};

/** 끌 수 있는 푸시 하나. 누르면 바로 저장한다 (009 FR-005) */
export function PushSetting<Name extends string>({ api, name, label }: PushSettingProps<Name>) {
  type Settings = Record<Name, boolean>;
  const queryClient = useQueryClient();
  const showActionError = useActionError();
  const query = useQuery({ queryKey: [api], queryFn: () => apiFetch<Settings>(api) });
  const [saving, setSaving] = useState(false);

  const save = async (on: boolean) => {
    setSaving(true);
    try {
      queryClient.setQueryData([api], await apiFetch<Settings>(api, { method: 'PUT', json: { [name]: on } }));
    } catch (error) {
      showActionError(error);
    } finally {
      setSaving(false);
    }
  };

  return (
    <QueryView query={query} section loading={<div aria-busy className="h-14 rounded-control bg-surface" />}>
      {(settings) => (
        <div className="flex min-h-14 items-center justify-between gap-3">
          <span>
            {label}
            <span className="block text-caption text-text-muted">꺼도 알림함에는 쌓여요.</span>
          </span>
          <Switch label={label} checked={settings[name]} disabled={saving} onChange={(on) => void save(on)} />
        </div>
      )}
    </QueryView>
  );
}

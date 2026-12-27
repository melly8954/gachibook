import type { components } from '@gachibook/api-types';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import { View } from 'react-native';

import { Switch } from '@/components/form/Switch';
import { QueryView } from '@/components/list/QueryView';
import { AppText } from '@/components/ui/AppText';
import { apiFetch } from '@/lib/api/client';
import { useActionError } from '@/lib/api/useActionError';

type Settings = components['schemas']['MyNotificationSettings'];

const API = '/api/me/notification-settings';
const LABEL = '회차 전날 안내 푸시';

/** 끌 수 있는 푸시. 누르면 바로 저장한다 (009 FR-005) */
export function NotificationSettings() {
  const queryClient = useQueryClient();
  const showActionError = useActionError();
  const query = useQuery({ queryKey: [API], queryFn: () => apiFetch<Settings>(API) });
  const [saving, setSaving] = useState(false);

  const save = async (sessionReminderPush: boolean) => {
    setSaving(true);
    try {
      queryClient.setQueryData([API], await apiFetch<Settings>(API, { method: 'PUT', json: { sessionReminderPush } }));
    } catch (error) {
      showActionError(error);
    } finally {
      setSaving(false);
    }
  };

  return (
    <QueryView query={query} section loading={<View className="h-14 rounded-control bg-surface" />}>
      {({ sessionReminderPush }) => (
        <View className="min-h-14 flex-row items-center justify-between gap-3">
          <View className="flex-1">
            <AppText>{LABEL}</AppText>
            <AppText variant="caption" tone="muted">
              꺼도 알림함에는 쌓여요.
            </AppText>
          </View>
          <Switch label={LABEL} checked={sessionReminderPush} disabled={saving} onChange={(on) => void save(on)} />
        </View>
      )}
    </QueryView>
  );
}

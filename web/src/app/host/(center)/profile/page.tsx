'use client';

import type { components } from '@gachibook/api-types';
import { useQuery, useQueryClient } from '@tanstack/react-query';

import { Panel } from '@/components/admin/Panel';
import { LeaveScope } from '@/components/form/LeaveScope';
import { PageHeader } from '@/components/layout/PageHeader';
import { QueryView } from '@/components/list/QueryView';
import { BrowserPushButton } from '@/components/notification/BrowserPushButton';
import { PushSetting } from '@/components/notification/PushSetting';
import { apiFetch } from '@/lib/api/client';

import { NameChangeForm } from './NameChangeForm';
import { ProfileForm } from './ProfileForm';
import { ResignSection } from './ResignSection';

export type HostProfile = components['schemas']['HostProfileView'];

const PROFILE_API = '/api/host/profile';

const readProfile = () => apiFetch<HostProfile>(PROFILE_API);

/** H-09 호스트 프로필 (005 FR-005, FR-006, FR-008, 009 FR-005) */
export default function Page() {
  const queryClient = useQueryClient();
  const query = useQuery({ queryKey: [PROFILE_API], queryFn: readProfile });
  const show = (profile: HostProfile) => {
    queryClient.setQueryData([PROFILE_API], profile);
    return profile;
  };
  return (
    <LeaveScope>
      <PageHeader title="호스트 프로필" crumb="호스트 센터" />
      <QueryView query={query} fresh>
        {(profile) => (
          <div className="flex flex-col gap-5">
            <Panel title="활동명">
              <NameChangeForm profile={profile} onRequested={show} />
            </Panel>
            <Panel title="프로필">
              <ProfileForm
                profile={profile}
                onSave={async (form) => show(await apiFetch<HostProfile>(PROFILE_API, { method: 'PUT', json: form }))}
                onReload={async () => show(await readProfile())}
              />
            </Panel>
            <Panel title="알림">
              <PushSetting api="/api/host/notification-settings" name="dueSoonPush" label="처리 기한 임박 푸시" />
              <BrowserPushButton showWhenOn>
                <span>브라우저 알림</span>
              </BrowserPushButton>
            </Panel>
            <Panel title="호스트 그만두기">
              <ResignSection />
            </Panel>
          </div>
        )}
      </QueryView>
    </LeaveScope>
  );
}

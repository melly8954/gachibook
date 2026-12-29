'use client';

import { useQuery, useQueryClient } from '@tanstack/react-query';

import { LeaveScope } from '@/components/form/LeaveScope';
import { PageHeader } from '@/components/layout/PageHeader';
import { SplitSection, SplitSections } from '@/components/layout/SplitSections';
import { QueryView } from '@/components/list/QueryView';
import { BrowserPushSwitch } from '@/components/notification/BrowserPushSwitch';
import { PushSetting } from '@/components/notification/PushSetting';
import { PROFILE_API, readProfile, type HostProfile } from '@/lib/host/profile';

import { ContactForm } from './ContactForm';
import { IntroForm } from './IntroForm';
import { NameChangeForm } from './NameChangeForm';
import { ProfilePhoto } from './ProfilePhoto';
import { ResignSection } from './ResignSection';
import { SpacePhotos } from './SpacePhotos';
import { useProfileSave } from './useProfileSave';

/** H-09 설정 (005 FR-005, FR-006, FR-008, 009 FR-005, FR-008) */
export default function Page() {
  const query = useQuery({ queryKey: [PROFILE_API], queryFn: readProfile });
  return (
    <LeaveScope>
      <PageHeader title="설정" crumb="호스트 센터" />
      <QueryView query={query} fresh>
        {(profile) => <Settings initial={profile} />}
      </QueryView>
    </LeaveScope>
  );
}

function Settings({ initial }: { initial: HostProfile }) {
  const queryClient = useQueryClient();
  // 왼쪽 메뉴의 계정 사진도 같은 값을 보므로 함께 바뀜
  const saver = useProfileSave(initial, (profile) => queryClient.setQueryData([PROFILE_API], profile));
  return (
    <SplitSections>
      <SplitSection title="활동명" description="손님에게 보이는 이름이에요.">
        <NameChangeForm profile={saver.profile} onRequested={saver.adopt} />
      </SplitSection>
      <SplitSection title="프로필" description="프로그램 상세의 호스트 영역에 보여요. 사진은 올리는 즉시 저장돼요.">
        <ProfilePhoto saver={saver} />
        <SpacePhotos saver={saver} />
        <IntroForm saver={saver} />
      </SplitSection>
      <SplitSection
        title="연락처와 사업자 정보"
        description="연락처는 예약이 확정된 손님에게만 보여요. 사업자 정보는 손님에게 보이지 않아요."
      >
        <ContactForm saver={saver} />
      </SplitSection>
      <SplitSection title="알림" description="켜고 끄는 즉시 저장돼요. 꺼도 알림함에는 쌓여요.">
        <PushSetting
          api="/api/host/notification-settings"
          name="dueSoonPush"
          label="처리 기한 임박 푸시"
          description="예약 신청의 처리 기한이 다가오면 앱과 알림을 켠 브라우저로 알려요."
        />
        <BrowserPushSwitch />
      </SplitSection>
      <SplitSection title="호스트 그만두기" description="다시 하려면 입점 신청을 새로 해야 해요.">
        <ResignSection />
      </SplitSection>
    </SplitSections>
  );
}

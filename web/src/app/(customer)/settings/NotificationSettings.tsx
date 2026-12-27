'use client';

import { BrowserPushButton } from '@/components/notification/BrowserPushButton';
import { PushSetting } from '@/components/notification/PushSetting';
import { useMember } from '@/lib/member/session';

/** 로그인했을 때만 보이는 푸시 설정 (009 FR-005, FR-008) */
export function NotificationSettings() {
  const { data: member } = useMember();
  if (!member) {
    return null;
  }
  return (
    <section className="flex flex-col gap-2">
      <h2 className="text-subtitle">알림</h2>
      <PushSetting api="/api/me/notification-settings" name="sessionReminderPush" label="회차 전날 안내 푸시" />
      <BrowserPushButton showWhenOn>
        <span>브라우저 알림</span>
      </BrowserPushButton>
    </section>
  );
}

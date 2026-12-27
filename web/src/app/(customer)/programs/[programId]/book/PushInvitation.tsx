'use client';

import { useEffect, useState } from 'react';

import { BrowserPushButton, useBrowserPush } from '@/components/notification/BrowserPushButton';

const SHOWN_KEY = 'gachibook.browserPush.invited';

function wasShown(): boolean {
  try {
    return localStorage.getItem(SHOWN_KEY) !== null;
  } catch {
    // 남길 수 없으면 신청할 때마다 권하게 되므로 보이지 않음
    return true;
  }
}

/** 신청 결과에서 브라우저 알림을 권한다. 브라우저마다 한 번만 보인다 (009 research R13) */
export function PushInvitation() {
  const { state } = useBrowserPush();
  const [shownBefore] = useState(wasShown);
  // 이미 차단한 사람에게는 권하지 않음
  const visible = !shownBefore && state !== null && !state.on && Notification.permission !== 'denied';
  useEffect(() => {
    if (visible) {
      localStorage.setItem(SHOWN_KEY, '1');
    }
  }, [visible]);
  return (
    visible && (
      <div className="rounded-control bg-surface px-4 py-3 text-left">
        <BrowserPushButton>
          <p className="min-w-0 flex-1 basis-48">예약이 확정되면 브라우저 알림으로 알려 드릴게요.</p>
        </BrowserPushButton>
      </div>
    )
  );
}

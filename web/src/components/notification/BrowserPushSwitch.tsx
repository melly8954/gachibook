'use client';

import { useBrowserPushChange } from './BrowserPushButton';
import { SwitchRow } from './SwitchRow';

/** 지금 쓰는 브라우저의 알림 켜고 끄기. 켤 수 없으면 아무것도 보이지 않는다 (009 FR-008, H-09) */
export function BrowserPushSwitch() {
  const { state, changing, change } = useBrowserPushChange();
  return (
    state && (
      <SwitchRow
        label="브라우저 알림"
        description="화면을 닫아도 알려요. 지금 쓰는 브라우저에만 적용돼요."
        checked={state.on}
        disabled={changing}
        onChange={change}
      />
    )
  );
}

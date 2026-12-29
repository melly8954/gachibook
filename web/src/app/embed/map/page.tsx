'use client';

import { useSearchParams } from 'next/navigation';
import { Suspense, useEffect } from 'react';

import { MapView } from '@/components/program/MapView';

const ADDRESS_MAX_LENGTH = 200;

/** 앱이 웹뷰로 보이는 지도. 결과는 앱에 알리기만 하고 글자로 보이지 않는다 (007 research R7) */
export default function Page() {
  return (
    <Suspense>
      <EmbeddedMap />
    </Suspense>
  );
}

function notifyApp(isDrawn: boolean) {
  const { ReactNativeWebView: app } = window as { ReactNativeWebView?: { postMessage(message: string): void } };
  app?.postMessage(JSON.stringify({ type: 'map', status: isDrawn ? 'drawn' : 'failed' }));
}

function EmbeddedMap() {
  const address = useSearchParams().get('address')?.trim() ?? '';
  const isValid = address !== '' && [...address].length <= ADDRESS_MAX_LENGTH;
  useEffect(() => {
    if (!isValid) {
      notifyApp(false);
    }
  }, [isValid]);
  return isValid && <MapView key={address} roadAddress={address} className="h-dvh w-full" onResult={(map) => notifyApp(map !== null)} />;
}

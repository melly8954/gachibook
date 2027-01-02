'use client';

import type { components } from '@gachibook/api-types';
import { useQuery } from '@tanstack/react-query';
import { useState } from 'react';

import { useToast } from '@/components/feedback/Toast';
import { Button } from '@/components/ui/Button';
import { apiFetch } from '@/lib/api/client';
import { useActionError } from '@/lib/api/useActionError';
import { useArea } from '@/lib/area/AreaProvider';
import { readMember } from '@/lib/member/session';
import { isPushOn, isPushSupported, turnOffPush, turnOnPush, type PushArea } from '@/lib/notification/browserPush';

type PushState = { memberId: number; publicKey: string; on: boolean };

/** 켤 수 없는 브라우저나 환경이면 null이다 */
async function readPushState(area: PushArea): Promise<PushState | null> {
  if (!isPushSupported()) {
    return null;
  }
  const [{ publicKey }, member] = await Promise.all([
    apiFetch<components['schemas']['WebPushKey']>('/api/web-push/public-key'),
    readMember(),
  ]);
  return publicKey && member ? { memberId: member.id, publicKey, on: await isPushOn(area, member.id) } : null;
}

/** 지금 영역의 브라우저 알림 상태. 모르거나 켤 수 없으면 null이다 */
export function useBrowserPush() {
  const area: PushArea = useArea().area === 'host' ? 'host' : 'customer';
  const { data, refetch } = useQuery({ queryKey: ['browser-push', area], queryFn: () => readPushState(area) });
  return { area, state: data ?? null, refetch };
}

/** 브라우저 알림을 켜고 끄는 처리와 그 결과의 안내 (009 FR-008, screens 3장) */
export function useBrowserPushChange() {
  const toast = useToast();
  const showActionError = useActionError();
  const { area, state, refetch } = useBrowserPush();
  const [changing, setChanging] = useState(false);

  const change = async (on: boolean) => {
    if (!state) {
      return;
    }
    setChanging(true);
    try {
      if (!on) {
        await turnOffPush(area);
        toast.success('이 브라우저의 알림을 껐어요.');
      } else {
        const permission = await turnOnPush(area, state.memberId, state.publicKey);
        if (permission === 'granted') {
          toast.success('브라우저 알림을 켰어요. 로그인이 끝나면 다시 로그인할 때까지 알림이 오지 않아요.');
        } else if (permission === 'denied') {
          toast.error('알림이 차단돼 있어요. 브라우저 설정에서 이 사이트의 알림을 허용한 뒤 다시 켜 주세요.');
        }
      }
      await refetch();
    } catch (error) {
      showActionError(error);
    } finally {
      setChanging(false);
    }
  };

  return { state, changing, change: (on: boolean) => void change(on) };
}

type BrowserPushButtonProps = {
  /** 켜져 있을 때 끄는 방법을 보인다. 손님 설정 화면(C-17)에 쓴다 */
  showWhenOn?: boolean;
  /** 버튼 앞에 보일 글 */
  children?: React.ReactNode;
};

/** 브라우저 알림 켜기. 누를 때만 허용을 묻고, 켤 수 없으면 아무것도 보이지 않는다 (009 FR-008, screens 3장) */
export function BrowserPushButton({ showWhenOn = false, children }: BrowserPushButtonProps) {
  const { state, changing, change } = useBrowserPushChange();
  if (!state || (state.on && !showWhenOn)) {
    return null;
  }

  return (
    <div className="flex flex-wrap items-center justify-between gap-3">
      {children}
      {state.on ? (
        <p className="text-caption text-text-muted">
          켜져 있어요. 끄려면 브라우저 설정에서 이 사이트의 알림을 차단해 주세요. 로그인이 끝나면 다시 로그인할 때까지
          오지 않으니, 계속 받으려면 로그인할 때 &lsquo;로그인 유지&rsquo;를 골라 주세요.
        </p>
      ) : (
        <Button loading={changing} onClick={() => change(true)}>
          브라우저 알림 켜기
        </Button>
      )}
    </div>
  );
}

'use client';

import type { components } from '@gachibook/api-types';
import { ApiClientError } from '@gachibook/shared';
import { useQuery } from '@tanstack/react-query';
import Link from 'next/link';
import { useRouter } from 'next/navigation';
import { useState } from 'react';

import { ConfirmDialog } from '@/components/feedback/ConfirmDialog';
import { QueryView } from '@/components/list/QueryView';
import { Button } from '@/components/ui/Button';
import { apiFetch } from '@/lib/api/client';
import { useActionError } from '@/lib/api/useActionError';
import { PROGRAMS_PATH } from '@/lib/host/programs';

type HostResignation = components['schemas']['HostResignation'];

const RESIGNATION_API = '/api/host/resignation';

/** 그만둘 수 없는 이유 (005 host-api 5장) */
const BLOCK_REASONS: Record<HostResignation['blockedReasons'][number], string> = {
  SUSPENDED: '활동 정지 중에는 그만둘 수 없어요.',
  PUBLIC_PROGRAM: '공개 중인 프로그램이 있으면 그만둘 수 없어요. 먼저 비공개로 바꿔 주세요.',
  HOST_ACTIVE_BOOKING: '받은 예약이 남아 있으면 그만둘 수 없어요. 예약이 모두 끝난 뒤에 다시 시도해 주세요.',
};

/** 호스트 그만두기 (005 FR-008) */
export function ResignSection() {
  const query = useQuery({
    queryKey: [RESIGNATION_API],
    queryFn: () => apiFetch<HostResignation>(RESIGNATION_API),
  });
  return (
    <QueryView query={query} fresh>
      {({ blockedReasons }) => <Resign blockedReasons={blockedReasons} onBlocked={() => void query.refetch()} />}
    </QueryView>
  );
}

function Resign({ blockedReasons, onBlocked }: HostResignation & { onBlocked: () => void }) {
  const router = useRouter();
  const showActionError = useActionError();
  const [asking, setAsking] = useState(false);
  const [sending, setSending] = useState(false);

  const resign = async () => {
    setSending(true);
    try {
      await apiFetch(RESIGNATION_API, { method: 'POST' });
      router.replace('/me/host-application');
    } catch (error) {
      // 짧은 안내는 열린 창 뒤에 가려지므로 창을 닫고 알림
      setAsking(false);
      setSending(false);
      showActionError(error);
      // 화면을 연 뒤에 그만둘 수 없게 됨
      if (error instanceof ApiClientError && error.code === 'HOST_RESIGN_BLOCKED') {
        onBlocked();
      }
    }
  };

  return (
    <>
      <div className="flex items-center justify-between gap-4">
        <div>
          <p>호스트 센터를 쓸 수 없게 돼요.</p>
          <p className="text-admin-caption text-text-muted">손님으로는 계속 쓸 수 있어요.</p>
          {blockedReasons.length > 0 && (
            <ul className="mt-2 font-bold">
              {blockedReasons.map((reason) => (
                <li key={reason}>
                  {BLOCK_REASONS[reason]}{' '}
                  {reason === 'PUBLIC_PROGRAM' && (
                    <Link href={PROGRAMS_PATH} className="text-primary underline">
                      프로그램 목록 보기
                    </Link>
                  )}
                </li>
              ))}
            </ul>
          )}
        </div>
        <Button variant="dangerOutline" disabled={blockedReasons.length > 0} onClick={() => setAsking(true)}>
          호스트 그만두기
        </Button>
      </div>
      <ConfirmDialog
        open={asking}
        title="호스트를 그만둘까요?"
        confirmLabel="호스트 그만두기"
        pending={sending}
        onConfirm={() => void resign()}
        onClose={() => setAsking(false)}
      >
        <p>그만두면 바로 호스트 센터를 쓸 수 없어요. 심사 중인 활동명 변경은 취소돼요.</p>
        <p className="mt-2">프로필과 활동명, 프로그램, 지난 예약은 회원 탈퇴 전까지 보관해요.</p>
        <p className="mt-2">
          다시 하려면 내 정보의 &ldquo;호스트 입점 신청&rdquo;에서 신청해 주세요. 승인되면 보관한 프로필을 이어서 써요.
        </p>
      </ConfirmDialog>
    </>
  );
}

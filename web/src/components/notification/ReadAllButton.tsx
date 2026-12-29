'use client';

import { useState } from 'react';

import { Button } from '@/components/ui/Button';
import { useActionError } from '@/lib/api/useActionError';
import { useArea } from '@/lib/area/AreaProvider';
import { useReadAll, useUnreadCount } from '@/lib/notification/notifications';

/** 화면이 받은 가장 최근 알림까지 읽음으로 바꾸는 버튼 (009 FR-004, research R13) */
export function ReadAllButton({ lastId }: { lastId: number | undefined }) {
  const { isManage } = useArea();
  const { count } = useUnreadCount();
  const readAll = useReadAll();
  const showActionError = useActionError();
  const [sending, setSending] = useState(false);

  const send = async (id: number) => {
    setSending(true);
    try {
      await readAll(id);
    } catch (error) {
      showActionError(error);
    } finally {
      setSending(false);
    }
  };

  return (
    <Button
      variant={isManage ? 'secondary' : 'text'}
      // 탭 줄(높이 40px)에 맞추고, 글자 버튼의 안쪽 여백만큼 밀어 글자를 목록의 오른쪽 끝에 맞춤. 휴대폰 폭은 화면 여백(16px)을 넘으면 가로로 스크롤됨
      className={isManage ? '' : '-mr-4 h-10! md:-mr-5'}
      disabled={count === 0 || lastId === undefined}
      loading={sending}
      onClick={() => lastId !== undefined && void send(lastId)}
    >
      모두 읽음
    </Button>
  );
}

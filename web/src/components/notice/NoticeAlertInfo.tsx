'use client';

import type { components } from '@gachibook/api-types';
import { formatAdminDateTime } from '@gachibook/shared';
import { useQuery } from '@tanstack/react-query';
import { useWatch } from 'react-hook-form';

import { apiFetch } from '@/lib/api/client';

import { NOTICES_API, type AdminNotice } from './adminNotice';
import type { NoticeValues } from './NoticeForm';

type RecipientCount = components['schemas']['NoticeRecipientCount'];

const RECIPIENTS = { ALL: '회원', HOST: '호스트' };
const WHEN = { DRAFT: '게시하면', NOW: '게시하면', SCHEDULED: '게시 시각이 되면' };

/**
 * 운영 안내를 켰을 때 알림이 가는지와 받을 인원 (010 A-19)
 *
 * @param published 한 번 게시한 공지. 게시 전이면 없다
 */
export function NoticeAlertInfo({ published }: { published?: AdminNotice }) {
  const operational = useWatch<NoticeValues, 'operational'>({ name: 'operational' });
  return (
    // 칸을 켤 때 바뀐 안내를 화면 읽기 도구가 읽게 늘 둠
    <div role="status" className="text-admin-caption text-text-muted">
      {operational && (published ? <PublishedInfo notice={published} /> : <Recipients />)}
    </div>
  );
}

function PublishedInfo({ notice: { notifyDue, notifiedAt } }: { notice: AdminNotice }) {
  if (notifiedAt) {
    return `${formatAdminDateTime(notifiedAt)}에 알림을 보냈습니다. 다시 보내지 않습니다.`;
  }
  // 010 FR-003: 게시한 뒤에 켠 운영 안내는 알림을 보내지 않음
  return notifyDue ? null : '이미 게시한 공지라 운영 안내를 켜도 알림이 가지 않습니다.';
}

function Recipients() {
  const audience = useWatch<NoticeValues, 'audience'>({ name: 'audience' });
  const mode = useWatch<NoticeValues, 'publish.mode'>({ name: 'publish.mode' });
  const api = `${NOTICES_API}/recipient-count?audience=${audience}`;
  const { data, isError } = useQuery({ queryKey: [api], queryFn: () => apiFetch<RecipientCount>(api) });
  if (!data && !isError) {
    return '알림을 받을 인원을 세는 중입니다.';
  }
  const people = data ? ` ${data.count.toLocaleString('ko-KR')}명` : '';
  const note = !data
    ? ' 인원은 불러오지 못했습니다.'
    : mode === 'NOW'
      ? ''
      : ' 인원은 보낼 때 달라질 수 있습니다.';
  return `${WHEN[mode]} ${RECIPIENTS[audience]}${people}에게 알림이 갑니다.${note}`;
}

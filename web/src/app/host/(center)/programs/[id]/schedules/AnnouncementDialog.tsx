'use client';

import { zodResolver } from '@hookform/resolvers/zod';
import type { components } from '@gachibook/api-types';
import { formatAdminDateTime, STATUS_LABELS } from '@gachibook/shared';
import { useQuery } from '@tanstack/react-query';
import { FormProvider, useForm, useWatch } from 'react-hook-form';
import { z } from 'zod';

import { Dialog } from '@/components/feedback/Dialog';
import { TextAreaField } from '@/components/form/fields';
import { LeaveWarning, useConfirmLeave } from '@/components/form/LeaveScope';
import { QueryView } from '@/components/list/QueryView';
import { Button } from '@/components/ui/Button';
import { apiFetch } from '@/lib/api/client';
import { useProcess } from '@/lib/api/useProcess';

type Announcements = components['schemas']['ScheduleAnnouncements'];

const MAX_LENGTH = 500;
// 서버와 같이 앞뒤 공백을 빼고 글자 단위로 셈
const lengthOf = (content: string) => [...content.trim()].length;
const schema = z.object({
  content: z
    .string()
    .trim()
    .refine((content) => content.length > 0 && lengthOf(content) <= MAX_LENGTH, `안내 글은 1~${MAX_LENGTH}자로 입력해 주세요.`),
});

type AnnouncementDialogProps = {
  open: boolean;
  /** 일정 목록 API의 주소. 보낸 뒤 목록도 다시 읽는다 */
  api: string;
  scheduleId: number;
  /** 어느 일정인지. 예: 2027-01-13 19:00 */
  scheduleName: string;
  /** 안내를 보낼 수 있는 일정인지. 아니면 지난 안내만 보인다 */
  announceable: boolean;
  onClose: () => void;
};

/**
 * 일정의 손님에게 안내를 보내고 지난 안내를 보는 창 (009 FR-007, contracts/screens.md 2장)
 *
 * LeaveScope 안에서 쓰고, 부르는 쪽이 일정마다 `key`를 바꾼다. 보내지 못해 창이 닫혀도 다시 열면 쓰던 글이 남아 있다.
 */
export function AnnouncementDialog({
  open,
  api,
  scheduleId,
  scheduleName,
  announceable,
  onClose,
}: AnnouncementDialogProps) {
  const path = `${api}/${scheduleId}/announcements`;
  const query = useQuery({ queryKey: [path], queryFn: () => apiFetch<Announcements>(path), enabled: open });
  const { run, pending } = useProcess<'send'>({
    reload: [path, api],
    statusLabels: STATUS_LABELS.schedule,
    staleCodes: ['ANNOUNCEMENT_SCHEDULE_CLOSED', 'ANNOUNCEMENT_LIMIT_EXCEEDED', 'ANNOUNCEMENT_NO_RECIPIENT'],
  });
  // 칸을 벗어날 때 검사하면 오류 문구가 생기며 버튼이 밀려 누르지 못하므로, 보내기를 누를 때 검사
  const form = useForm({ resolver: zodResolver(schema), defaultValues: { content: '' } });
  const { isDirty } = form.formState;
  const confirmLeave = useConfirmLeave();
  const sending = pending !== null;
  const close = () =>
    confirmLeave(() => {
      form.reset();
      onClose();
    });
  const send = form.handleSubmit(async (json) => {
    if (await run('send', path, '손님에게 안내를 보냈어요.', { json })) {
      form.reset();
    }
    // 짧은 안내는 열린 창 뒤에 가려지므로 실패해도 창을 닫음
    onClose();
  });

  return (
    <Dialog open={open} title={announceable ? '손님에게 안내 보내기' : '손님에게 보낸 안내'} onEscape={() => !sending && close()}>
      <LeaveWarning dirty={open && isDirty} />
      <FormProvider {...form}>
        <form noValidate onSubmit={(event) => void send(event)}>
          <p className="mt-2 font-bold">{scheduleName}</p>
          <QueryView query={query} section>
            {({ items, recipientCount, remainingToday }) => (
              <>
                {announceable && (
                  <div className="mt-1 flex flex-col gap-4">
                    <p className="text-text-muted">
                      예약한 손님 {recipientCount}명(확정 대기·예약 확정)에게 알림으로 보내요. 앞으로 예약하는 손님에게도 보여요.
                    </p>
                    <Content remainingToday={remainingToday} />
                  </div>
                )}
                <SentList items={items} />
              </>
            )}
          </QueryView>
          <div className="mt-5 flex justify-end gap-2">
            <Button onClick={close} disabled={sending}>
              닫기
            </Button>
            {announceable && (
              <Button type="submit" variant="primary" loading={sending} disabled={!query.data?.sendable}>
                안내 보내기
              </Button>
            )}
          </div>
        </form>
      </FormProvider>
    </Dialog>
  );
}

function Content({ remainingToday }: { remainingToday: number }) {
  const content = useWatch<{ content: string }, 'content'>({ name: 'content' });
  return (
    <div className="flex flex-col gap-1.5">
      <TextAreaField
        name="content"
        label="안내 글"
        required
        disabled={remainingToday === 0}
        hint={
          remainingToday === 0
            ? '오늘은 이 일정에 안내를 3번 보냈어요. 내일 다시 보낼 수 있어요.'
            : `오늘 ${remainingToday}번 더 보낼 수 있어요.`
        }
      />
      <p className="self-end text-admin-caption text-text-muted tabular-nums">
        {lengthOf(content)} / {MAX_LENGTH}자
      </p>
    </div>
  );
}

function SentList({ items }: { items: Announcements['items'] }) {
  return (
    <section className="mt-4 flex flex-col gap-2 border-t border-divider pt-4">
      <h3 className="font-bold">보낸 안내</h3>
      {items.length === 0 ? (
        <p className="text-text-muted">아직 보낸 안내가 없어요.</p>
      ) : (
        // 마우스 없이도 넘겨 볼 수 있게 초점을 받음
        <ul tabIndex={0} aria-label="보낸 안내" className="flex max-h-48 flex-col gap-3 overflow-y-auto">
          {items.map(({ id, content, recipientCount, sentAt }) => (
            <li key={id} className="flex flex-col gap-0.5">
              <p className="text-admin-caption text-text-muted tabular-nums">
                {`${formatAdminDateTime(sentAt)} · ${recipientCount.toLocaleString('ko-KR')}명`}
              </p>
              {/* 009 FR-007: 개인정보를 지우며 비운 글 */}
              <p className={`break-words whitespace-pre-line ${content === null ? 'text-text-muted' : ''}`}>
                {content ?? '탈퇴한 손님이 있어 내용을 지웠어요'}
              </p>
            </li>
          ))}
        </ul>
      )}
    </section>
  );
}

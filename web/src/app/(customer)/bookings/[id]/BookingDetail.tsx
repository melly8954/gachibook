'use client';

import type { components } from '@gachibook/api-types';
import {
  BOOKING_POLICY,
  BOOKING_STEPS,
  type BookingProgress,
  bookingProgress,
  formatDateTime,
  formatPhone,
  formatPrice,
  STATUS_LABELS,
} from '@gachibook/shared';
import { useQuery } from '@tanstack/react-query';
import { Check, ChevronDown, ChevronRight, Copy, Phone, UserRound } from 'lucide-react';
import Link from 'next/link';
import { useRef, useState } from 'react';

import { BookingBadge, DeletedProgramBadge } from '@/components/booking/BookingBadge';
import { BookingReason } from '@/components/booking/BookingReason';
import { BOOKING_TONES } from '@/components/display/bookingStatusTone';
import { Photo } from '@/components/display/Photo';
import { LeaveScope } from '@/components/form/LeaveScope';
import { DETAIL_PHOTO, DetailSection, DetailTop } from '@/components/layout/DetailSection';
import { ScreenHeader } from '@/components/layout/ScreenHeader';
import { QueryView } from '@/components/list/QueryView';
import { Notice } from '@/components/member/Notice';
import { HostSection } from '@/components/program/HostSection';
import { PlaceMap } from '@/components/program/PlaceMap';
import { SessionDates } from '@/components/program/SessionDates';
import { Button } from '@/components/ui/Button';
import { apiFetch } from '@/lib/api/client';
import { useProcess } from '@/lib/api/useProcess';
import { BOOKINGS_API, BOOKINGS_PATH } from '@/lib/booking/bookings';
import { goTo } from '@/lib/layout/goTo';
import { useCopy } from '@/lib/share/useCopy';

import { CancelDialog, type CancelReason } from './CancelDialog';
import { ReducePeopleDialog } from './ReducePeopleDialog';

type Booking = components['schemas']['MyBookingDetail'];

export function BookingDetail({ id }: { id: string }) {
  const api = `${BOOKINGS_API}/${id}`;
  const query = useQuery({ queryKey: [api], queryFn: () => apiFetch<Booking>(api) });
  return (
    <LeaveScope>
      <ScreenHeader title="예약 상세" parent={{ href: BOOKINGS_PATH, label: '내 예약' }} />
      <QueryView query={query}>{(booking) => <Content booking={booking} api={api} />}</QueryView>
    </LeaveScope>
  );
}

function Content({ booking, api }: { booking: Booking; api: string }) {
  const { announcements, availableActions, detailAddress, guestCancelDueAt, host, program, roadAddress } = booking;
  const [opened, setOpened] = useState<'cancel' | 'reduce' | null>(null);
  const hostBox = useRef<HTMLDivElement>(null);
  const { run, pending } = useProcess<'cancel' | 'reduce'>({
    reload: [api],
    statusLabels: STATUS_LABELS.guestBooking,
    staleCodes: ['BOOKING_DEADLINE_PASSED', 'CONFLICT_MODIFIED'],
  });

  // 짧은 안내는 열린 창 뒤에 가려지므로 실패해도 창을 닫음
  const cancel = async (json: CancelReason) => {
    await run('cancel', `${api}/cancellation`, '예약을 취소했어요.', { json });
    setOpened(null);
  };
  const reduce = async (people: number) => {
    const json = { people, version: booking.version };
    await run('reduce', `${api}/people`, `인원을 ${people}명으로 줄였어요.`, { method: 'PUT', json });
    setOpened(null);
  };

  const progress = bookingProgress(booking);
  const { sessionStartAts } = booking;
  return (
    <>
      <DetailTop photo={<Photo src={program.coverImageUrl} alt="대표 사진" className={DETAIL_PHOTO} />}>
        <div className="flex flex-col gap-2">
          <div className="flex flex-wrap items-center gap-2">
            <BookingBadge status={booking.status} />
            {program.deleted && <DeletedProgramBadge />}
            <span className="text-caption text-text-muted tabular-nums">예약 번호 {booking.bookingNumber}</span>
          </div>
          <h2 className="text-display break-words">
            {program.deleted ? (
              program.title
            ) : (
              <Link href={`/programs/${program.id}`}>
                {program.title}
                <ChevronRight aria-hidden className="ml-1 inline size-5" />
              </Link>
            )}
          </h2>
        </div>
        <StatusBox booking={booking} progress={progress} />
        {host && (
          <Host host={host} canCallLater={booking.status === 'REQUESTED'} onOpen={() => goTo(hostBox.current)} />
        )}
        <Actions booking={booking} onCancel={() => setOpened('cancel')} onReduce={() => setOpened('reduce')} />
      </DetailTop>

      <div className="mt-2">
        {announcements.length > 0 && (
          <DetailSection title="호스트 안내">
            <ul className="flex flex-col gap-4">
              {announcements.map(({ id, content, sentAt }) => (
                <li key={id} className="flex flex-col gap-1">
                  <p className="text-caption text-text-muted">{formatDateTime(sentAt)}</p>
                  <p className="break-words whitespace-pre-line">{content}</p>
                </li>
              ))}
            </ul>
          </DetailSection>
        )}
        <DetailSection title="일정">
          {sessionStartAts.length > 1 ? (
            <SessionDates
              startAts={sessionStartAts}
              pastCount={progress.pastCount}
              nextOrder={progress.nextOrder}
            />
          ) : (
            <p>{formatDateTime(sessionStartAts[0])}</p>
          )}
        </DetailSection>
        <DetailSection title="예약 정보">
          <dl className="grid grid-cols-[96px_minmax(0,1fr)] gap-x-3 gap-y-2.5 [&_dt]:text-text-muted">
            <dt>인원</dt>
            <dd>{booking.people}명</dd>
            <dt>1인당 가격</dt>
            <dd className="tabular-nums">{formatPrice(booking.unitPrice)}</dd>
            <dt>예상 금액</dt>
            <dd className="font-bold tabular-nums">{formatPrice(booking.estimatedAmount)}</dd>
            <dt>신청 시각</dt>
            <dd>{formatDateTime(booking.requestedAt)}</dd>
          </dl>
        </DetailSection>
        {program.materials && (
          <DetailSection title="준비물">
            <p className="break-words whitespace-pre-line">{program.materials}</p>
          </DetailSection>
        )}
        {roadAddress && (
          <DetailSection title="장소">
            <PlaceMap roadAddress={roadAddress} detailAddress={detailAddress} />
          </DetailSection>
        )}
        {host && (
          <DetailSection title="호스트">
            <div ref={hostBox} tabIndex={-1} className="scroll-mt-28 outline-none">
              <HostSection host={host} programId={program.id} />
            </div>
          </DetailSection>
        )}
      </div>

      {availableActions.includes('CANCEL') && (
        <CancelDialog
          open={opened === 'cancel'}
          pending={pending !== null}
          onConfirm={(json) => void cancel(json)}
          onClose={() => setOpened(null)}
        />
      )}
      {availableActions.includes('REDUCE_PEOPLE') && guestCancelDueAt && (
        <ReducePeopleDialog
          // 인원이 바뀌면 고르던 값을 새 인원에 맞춤
          key={booking.version}
          open={opened === 'reduce'}
          people={booking.people}
          unitPrice={booking.unitPrice}
          pending={pending !== null}
          onConfirm={(people) => void reduce(people)}
          onClose={() => setOpened(null)}
        />
      )}
    </>
  );
}

const BOX_LOOKS = {
  yellow: { box: 'bg-badge-yellow text-badge-yellow-text', done: 'bg-badge-yellow-text text-badge-yellow' },
  green: { box: 'bg-badge-green text-badge-green-text', done: 'bg-badge-green-text text-badge-green' },
  blue: { box: 'bg-badge-blue text-badge-blue-text', done: 'bg-badge-blue-text text-badge-blue' },
  gray: { box: 'bg-badge-gray text-badge-gray-text', done: '' },
};

/** 진행 단계, 상태 문장, 회차·인원·예상 금액을 모은 상자 (008 C-06, ui-design 8장) */
function StatusBox({ booking, progress }: { booking: Booking; progress: BookingProgress }) {
  const { reason, status } = booking;
  const { body, doneSteps, session, title } = progress;
  const look = BOX_LOOKS[BOOKING_TONES[status]];
  const facts = [
    [session.name, formatDateTime(session.startAt)],
    ['인원', `${booking.people}명`],
    ['예상 금액', formatPrice(booking.estimatedAmount)],
  ];
  return (
    <div className={`flex flex-col gap-4 rounded-card p-5 ${look.box}`}>
      {doneSteps !== null && (
        <ol aria-label="진행 단계" className="flex">
          {BOOKING_STEPS.map((name, index) => {
            const isDone = index < doneSteps;
            const isCurrent = index === doneSteps;
            return (
              <li
                key={name}
                aria-current={isCurrent ? 'step' : undefined}
                className={`relative flex flex-1 flex-col items-center gap-1 text-label ${isDone || isCurrent ? '' : 'font-normal!'}`}
              >
                {index > 0 && (
                  <span
                    aria-hidden
                    className={`absolute top-3.5 right-[calc(50%+14px)] left-[calc(-50%+14px)] h-0.5 bg-current ${index <= doneSteps ? '' : 'opacity-30'}`}
                  />
                )}
                <span
                  aria-hidden
                  className={`flex size-7 items-center justify-center rounded-pill border-2 ${isDone ? `border-transparent ${look.done}` : isCurrent ? 'border-current' : 'border-current/30'}`}
                >
                  {isDone ? <Check className="size-4" /> : index + 1}
                </span>
                {name}
                {isDone && <span className="sr-only">마침</span>}
              </li>
            );
          })}
        </ol>
      )}
      <div className="flex flex-col gap-1">
        <p className="text-subtitle">{title}</p>
        {body && <p>{body}</p>}
        {reason && (
          <div className="flex gap-2">
            <span className="shrink-0 font-bold">사유</span>
            <span className="flex min-w-0 flex-col">
              <BookingReason reason={reason} />
            </span>
          </div>
        )}
      </div>
      <dl className="flex flex-wrap gap-x-8 gap-y-2 border-t border-current/20 pt-4">
        {facts.map(([name, value]) => (
          <div key={name}>
            <dt className="text-caption">{name}</dt>
            <dd className="font-bold tabular-nums">{value}</dd>
          </div>
        ))}
      </dl>
    </div>
  );
}

type HostProps = {
  host: NonNullable<Booking['host']>;
  /** 확정을 기다리는 중이라 연락처가 나중에 보인다 */
  canCallLater: boolean;
  /** 아래의 호스트 구역으로 내려가기 */
  onOpen: () => void;
};

/** 호스트와 연락처. 누르면 아래의 호스트 구역으로 내려간다. 연락처는 확정된 예약에만 온다 (005 FR-005, 008 C-06) */
function Host({ host: { activityName, phone, profileImageUrl }, canCallLater, onOpen }: HostProps) {
  return (
    <div className="flex flex-wrap items-center justify-between gap-x-3 gap-y-1">
      <button type="button" onClick={onOpen} className="group flex min-w-0 items-center gap-3 text-left">
        <Photo src={profileImageUrl} alt="" icon={UserRound} className="size-11 shrink-0 rounded-pill" />
        <span className="min-w-0">
          <span className="flex items-center gap-0.5 font-bold group-hover:underline">
            <span className="min-w-0 break-words">{activityName}</span>
            <ChevronDown aria-hidden className="size-4 shrink-0" />
          </span>
          {canCallLater && (
            <span className="block text-caption text-text-muted">예약이 확정되면 연락처가 보여요</span>
          )}
        </span>
      </button>
      {phone && <HostPhone phone={phone} />}
    </div>
  );
}

/** 전화 아이콘, 번호, 복사 버튼. 휴대폰 폭에서는 번호를 눌러 전화한다 */
function HostPhone({ phone }: { phone: string }) {
  const copy = useCopy();
  const number = formatPhone(phone);
  return (
    <div className="flex items-center gap-1.5">
      <Phone aria-label="호스트 연락처" className="size-4 shrink-0" />
      <a href={`tel:${phone}`} className="font-bold text-primary tabular-nums md:hidden">
        {number}
      </a>
      <span className="tabular-nums max-md:hidden">{number}</span>
      <button
        type="button"
        aria-label="연락처 복사"
        onClick={() => void copy(number, '연락처를 복사했어요.', '연락처를 복사하지 못했어요. 번호를 끌어서 복사해 주세요.')}
        className="relative flex size-7 items-center justify-center after:absolute after:-inset-2"
      >
        <Copy aria-hidden className="size-4" />
      </button>
    </div>
  );
}

type ActionsProps = { booking: Booking; onCancel: () => void; onReduce: () => void };

/** 지금 할 수 있는 동작과 기한. 할 수 없으면 이유를 알린다 (008 contracts/screens.md 2장) */
function Actions({ booking, onCancel, onReduce }: ActionsProps) {
  const { availableActions, guestCancelDueAt, status } = booking;
  const canCancel = availableActions.includes('CANCEL');
  if (!canCancel) {
    // 기한이 지난 신청됨은 상태 상자가 곧 거절된다고 알림
    return status === 'CONFIRMED' ? (
      <Notice>취소할 수 있는 기한이 지났어요. 바꿀 일이 있으면 호스트에게 연락해 주세요.</Notice>
    ) : null;
  }
  return (
    <div className="flex flex-col gap-2 text-caption text-text-muted">
      {guestCancelDueAt && <p>{formatDateTime(guestCancelDueAt)}까지 취소할 수 있어요.</p>}
      <div className="flex gap-2 *:flex-1">
        {availableActions.includes('REDUCE_PEOPLE') && <Button onClick={onReduce}>인원 줄이기</Button>}
        <Button onClick={onCancel}>예약 취소</Button>
      </div>
      <p>{BOOKING_POLICY.addPeople}</p>
    </div>
  );
}

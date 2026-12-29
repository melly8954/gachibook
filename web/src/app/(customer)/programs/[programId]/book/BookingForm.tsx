'use client';

import type { components } from '@gachibook/api-types';
import {
  ApiClientError,
  BOOKING_POLICY,
  errorKind,
  estimatedAmount,
  formatDateTime,
  formatMoney,
  formatPhone,
  formatPrice,
} from '@gachibook/shared';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { CalendarX2 } from 'lucide-react';
import { useSearchParams } from 'next/navigation';
import { useEffect, useRef, useState } from 'react';

import { Photo } from '@/components/display/Photo';
import { LeaveScope, LeaveWarning, useReplaceAfterSave } from '@/components/form/LeaveScope';
import { PeopleStepper } from '@/components/form/PeopleStepper';
import { ScreenHeader } from '@/components/layout/ScreenHeader';
import { EmptyState } from '@/components/list/EmptyState';
import { QueryView } from '@/components/list/QueryView';
import { BottomAction } from '@/components/member/BottomAction';
import { Notice } from '@/components/member/Notice';
import { SessionDates } from '@/components/program/SessionDates';
import { Button, ButtonLink } from '@/components/ui/Button';
import { apiFetch } from '@/lib/api/client';
import { useActionError } from '@/lib/api/useActionError';
import { loginUrl } from '@/lib/auth/nextPath';
import { bookingPath, BOOKINGS_API, BOOKINGS_PATH, bookPath } from '@/lib/booking/bookings';
import type { MyInfo } from '@/lib/member/session';

import { BookingResult } from './BookingResult';

type Form = components['schemas']['BookingFormView'];
type Booking = components['schemas']['MyBookingDetail'];
type Details = { bookingId?: number; remainingSeats?: number; unitPrice?: number; maxPartySize?: number };

type BookingFormProps = { programId: string; member: MyInfo };

/** C-04의 양식과 결과. 결과도 같은 자리에서 보인다 (008 C-04) */
export function BookingForm(props: BookingFormProps) {
  return (
    <LeaveScope>
      <Booking {...props} />
    </LeaveScope>
  );
}

const detailsOf = (error: ApiClientError) => (error.details ?? {}) as Details;

/** 양식을 더 보일 필요가 없는 신청 오류 */
function isBlocking(error: unknown): error is ApiClientError {
  if (!(error instanceof ApiClientError)) {
    return false;
  }
  switch (error.code) {
    case 'BOOKING_OWN_PROGRAM':
    case 'BOOKING_DUPLICATED':
    case 'BOOKING_UNAVAILABLE':
      return true;
    case 'BOOKING_CAPACITY_EXCEEDED':
      return !detailsOf(error).remainingSeats;
    default:
      return false;
  }
}

function Booking({ programId, member }: BookingFormProps) {
  const scheduleId = useSearchParams().get('scheduleId');
  const api = `/api/booking-form?scheduleId=${scheduleId}`;
  const query = useQuery({ queryKey: [api], queryFn: () => apiFetch<Form>(api), gcTime: 0 });
  const [rejection, setRejection] = useState<ApiClientError | null>(null);
  const [booked, setBooked] = useState<Booking | null>(null);

  const title = query.data?.programTitle;
  const blocked = rejection ?? (isBlocking(query.error) ? query.error : null);
  return (
    <>
      <ScreenHeader title="예약 신청" parent={title ? { href: `/programs/${programId}`, label: title } : undefined} />
      {booked ? (
        <BookingResult booking={booked} />
      ) : blocked ? (
        <Blocked error={blocked} programId={programId} />
      ) : (
        <QueryView query={query} fresh>
          {(form) => (
            <Fields
              form={form}
              programId={programId}
              member={member}
              formKey={api}
              reload={query.refetch}
              onBlocked={setRejection}
              onBooked={setBooked}
            />
          )}
        </QueryView>
      )}
    </>
  );
}

function Blocked({ error, programId }: { error: ApiClientError; programId: string }) {
  const { bookingId } = detailsOf(error);
  const isSoldOut = error.code === 'BOOKING_CAPACITY_EXCEEDED';
  return (
    <EmptyState
      icon={CalendarX2}
      message={isSoldOut ? '남은 자리가 없어요. 다른 일정을 골라 주세요.' : error.message}
      action={
        bookingId ? (
          <ButtonLink href={bookingPath(bookingId)} variant="primary">
            예약 보기
          </ButtonLink>
        ) : (
          <ButtonLink href={`/programs/${programId}`} variant="primary">
            프로그램 보기
          </ButtonLink>
        )
      }
    />
  );
}

/** 주소의 인원. 숫자가 아니거나 1보다 작으면 1명이다 (008 contracts/screens.md 1장) */
function peopleInAddress(value: string | null): number {
  const people = /^\d{1,9}$/.test(value ?? '') ? Number(value) : 1;
  return Math.max(people, 1);
}

type FieldsProps = BookingFormProps & {
  form: Form;
  formKey: string;
  reload: () => Promise<unknown>;
  onBlocked: (error: ApiClientError) => void;
  onBooked: (booking: Booking) => void;
};

function Fields({ form, programId, member, formKey, reload, onBlocked, onBooked }: FieldsProps) {
  const { scheduleId, unitPrice, selectableMaxPeople: max } = form;
  const queryClient = useQueryClient();
  const showActionError = useActionError();
  const replaceWith = useReplaceAfterSave();
  const inAddress = peopleInAddress(useSearchParams().get('people'));
  // 고른 인원이 기준이고 주소가 따라감. 주소는 처음 열 때만 읽음 (008 research R13)
  const [chosen, setChosen] = useState(() => Math.min(inAddress, max));
  const [initial] = useState(chosen);
  const [sending, setSending] = useState(false);
  const [notice, setNotice] = useState<React.ReactNode>(null);
  const people = Math.min(chosen, max);

  const address = bookPath(programId, scheduleId, people);
  const latest = useRef(address);
  useEffect(() => {
    latest.current = address;
    if (window.location.pathname + window.location.search !== address) {
      window.history.replaceState(null, '', address);
    }
  }, [address]);
  useEffect(() => {
    // 뒤로 가기를 막고 머무르면 주소가 옛 인원으로 돌아가 있음
    const fixAddress = () => {
      if (window.location.pathname === latest.current.split('?')[0]) {
        window.history.replaceState(null, '', latest.current);
      }
    };
    window.addEventListener('popstate', fixAddress);
    return () => window.removeEventListener('popstate', fixAddress);
  }, []);

  const notify = (content: React.ReactNode) => {
    setNotice(content);
    window.scrollTo(0, 0);
  };

  const showFailure = async (error: unknown) => {
    if (isBlocking(error)) {
      onBlocked(error);
      return;
    }
    if (errorKind(error) === 'login') {
      // 고른 인원이 주소에 있어 잃는 것이 없으므로 묻지 않고 보냄
      replaceWith(loginUrl(address));
      return;
    }
    if (!(error instanceof ApiClientError) || error.code === null) {
      notify(
        <>
          <p>신청 결과를 받지 못했어요. 예약이 됐는지 내 예약에서 확인해 주세요.</p>
          <ButtonLink href={BOOKINGS_PATH} className="mt-3">
            내 예약 보기
          </ButtonLink>
        </>,
      );
      return;
    }
    const { remainingSeats = 0, unitPrice: newPrice, maxPartySize } = detailsOf(error);
    switch (error.code) {
      case 'BOOKING_CAPACITY_EXCEEDED':
        queryClient.setQueryData<Form>([formKey], {
          ...form,
          remainingSeats,
          selectableMaxPeople: Math.min(form.maxPartySize, remainingSeats),
        });
        notify(`남은 자리가 ${remainingSeats}석이에요. 인원을 확인하고 다시 신청해 주세요.`);
        break;
      case 'BOOKING_PRICE_CHANGED':
        await reload();
        notify(
          newPrice === undefined
            ? error.message
            : `1인당 가격이 ${formatPrice(newPrice)}${newPrice === 0 ? '로' : '으로'} 바뀌었어요. 예상 금액을 확인하고 다시 신청해 주세요.`,
        );
        break;
      case 'BOOKING_PEOPLE_LIMIT_EXCEEDED':
        await reload();
        notify(
          maxPartySize === undefined
            ? error.message
            : `한 번에 ${maxPartySize}명까지 예약할 수 있어요. 인원을 확인하고 다시 신청해 주세요.`,
        );
        break;
      default:
        showActionError(error);
    }
  };

  const book = async () => {
    setSending(true);
    setNotice(null);
    try {
      const json = { scheduleId, people, unitPrice };
      onBooked(await apiFetch<Booking>(BOOKINGS_API, { method: 'POST', json }));
    } catch (error) {
      await showFailure(error);
    } finally {
      setSending(false);
    }
  };

  const place = form.detailAddress ? `${form.roadAddress}, ${form.detailAddress}` : form.roadAddress;
  return (
    <>
      <LeaveWarning dirty={people !== initial} />
      {notice && (
        <div className="mb-6">
          <Notice>{notice}</Notice>
        </div>
      )}
      <div className="flex flex-col gap-8 max-md:pb-20 lg:grid lg:grid-cols-[minmax(0,1fr)_360px] lg:grid-rows-[auto_1fr] lg:gap-x-10">
        <div className="flex min-w-0 flex-col gap-8">
          <div className="flex items-center gap-3">
            <Photo src={form.coverImageUrl} alt="대표 사진" className="size-16 shrink-0 rounded-control" />
            <div className="min-w-0">
              <h2 className="text-subtitle break-words">{form.programTitle}</h2>
              <p className="text-caption break-words text-text-muted">{form.hostActivityName}</p>
            </div>
          </div>
          <Section title="일정과 장소">
            {form.sessionStartAts.length > 1 ? (
              <SessionDates startAts={form.sessionStartAts} />
            ) : (
              <p>{formatDateTime(form.sessionStartAts[0])}</p>
            )}
            <p className="break-words text-text-muted">{place}</p>
          </Section>
          <PeopleStepper
            value={people}
            max={max}
            hint={`1회 최대 ${form.maxPartySize}명 · 잔여 ${form.remainingSeats}석`}
            disabled={sending}
            onChange={setChosen}
          />
        </div>

        <div className="min-w-0 lg:row-span-2">
          <div className="flex flex-col gap-4 lg:rounded-card lg:border lg:border-divider lg:bg-card lg:p-6 lg:shadow-card">
            <h2 className="text-title">예상 금액</h2>
            <div className="flex flex-wrap items-baseline justify-between gap-2 tabular-nums">
              <span className="text-text-muted">
                {unitPrice === 0 ? `1인 · ${people}명` : `${formatMoney(unitPrice)} × ${people}명`}
              </span>
              <strong className="text-title" aria-live="polite">
                {formatPrice(estimatedAmount(unitPrice, people))}
              </strong>
            </div>
            <p className="text-caption text-text-muted">{BOOKING_POLICY.payment}</p>
            <BottomAction ownSpace>
              <Button variant="primary" loading={sending} onClick={() => void book()}>
                {`${people}명 예약 신청`}
              </Button>
            </BottomAction>
          </div>
        </div>

        <div className="flex min-w-0 flex-col gap-8">
          <Section title="예약 확정">
            <p>{BOOKING_POLICY.confirm[form.confirmMode]}</p>
            {/* 008 FR-005 */}
            {form.confirmMode === 'APPROVAL' && (
              <p className="text-text-muted">
                신청 후 48시간 안에 확정되지 않으면 자동으로 거절돼요. 첫 회차가 그보다 먼저 시작하면 그때까지예요.
              </p>
            )}
          </Section>
          <Section title="취소 규정">
            <ul className="flex list-disc flex-col gap-1 pl-5">
              {form.confirmMode === 'APPROVAL' && <li>{BOOKING_POLICY.cancel[0]}</li>}
              {form.cancellableAfterConfirm ? (
                <li>
                  {BOOKING_POLICY.cancel[1]} 이 일정은 {formatDateTime(form.guestCancelDueAt)}까지예요.
                </li>
              ) : (
                <li className="font-bold">첫 회차 시작까지 24시간이 남지 않아 확정되면 취소할 수 없어요.</li>
              )}
            </ul>
          </Section>
          <Section title="예약자">
            <p className="break-words">{member.name}</p>
            <p className="tabular-nums">{formatPhone(member.phone)}</p>
            <p className="text-caption text-text-muted">
              호스트에게는 이름과 연락처만 보여요. 바꾸려면 회원 정보를 수정해 주세요.
            </p>
            <ButtonLink href="/me/edit" className="self-start">
              회원 정보 수정
            </ButtonLink>
          </Section>
        </div>
      </div>
    </>
  );
}

function Section({ title, children }: { title: string; children: React.ReactNode }) {
  return (
    <section className="flex flex-col gap-2">
      <h2 className="text-title">{title}</h2>
      {children}
    </section>
  );
}

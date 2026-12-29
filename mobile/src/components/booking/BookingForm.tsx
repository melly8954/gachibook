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
import { useRouter } from 'expo-router';
import CalendarX2 from 'lucide-react-native/icons/calendar-x-2';
import { useRef, useState } from 'react';
import { ScrollView, View, type ScrollViewInstance } from 'react-native';

import { Photo } from '@/components/display/Photo';
import { useLeaveWarning } from '@/components/form/LeaveWarning';
import { PeopleStepper } from '@/components/form/PeopleStepper';
import { BottomBar } from '@/components/layout/BottomBar';
import { Section } from '@/components/layout/Section';
import { EmptyState } from '@/components/list/EmptyState';
import { QueryView } from '@/components/list/QueryView';
import { Notice } from '@/components/member/Notice';
import { SessionDates } from '@/components/program/SessionDates';
import { AppText } from '@/components/ui/AppText';
import { Button } from '@/components/ui/Button';
import { apiFetch } from '@/lib/api/client';
import { useActionError } from '@/lib/api/useActionError';
import { bookingPath, BOOKINGS_API, BOOKINGS_PATH } from '@/lib/booking/bookings';
import type { MyInfo } from '@/lib/member/session';

import { BookingResult } from './BookingResult';

type Form = components['schemas']['BookingFormView'];
type Booking = components['schemas']['MyBookingDetail'];
type Details = { bookingId?: number; remainingSeats?: number; unitPrice?: number; maxPartySize?: number };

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

type BookingFormProps = {
  programId: string;
  scheduleId: string;
  /** 경로의 인원. 처음 열 때만 읽는다 */
  people: string | undefined;
  member: MyInfo;
};

/** C-04의 양식과 결과. 결과도 같은 자리에서 보인다. `scroll={false}`인 Screen 안에 둔다 (008 C-04) */
export function BookingForm({ programId, scheduleId, people, member }: BookingFormProps) {
  const api = `/api/booking-form?scheduleId=${scheduleId}`;
  const query = useQuery({ queryKey: [api], queryFn: () => apiFetch<Form>(api), gcTime: 0 });
  const [rejection, setRejection] = useState<ApiClientError | null>(null);
  const [booked, setBooked] = useState<Booking | null>(null);

  if (booked) {
    return <BookingResult booking={booked} />;
  }
  const blocked = rejection ?? (isBlocking(query.error) ? query.error : null);
  if (blocked) {
    return <Blocked error={blocked} programId={programId} />;
  }
  return (
    <QueryView query={query} fresh padded>
      {(form) => (
        <Fields
          form={form}
          initialPeople={people}
          member={member}
          formKey={api}
          reload={query.refetch}
          onBlocked={setRejection}
          onBooked={setBooked}
        />
      )}
    </QueryView>
  );
}

function Blocked({ error, programId }: { error: ApiClientError; programId: string }) {
  const router = useRouter();
  const { bookingId } = detailsOf(error);
  const isSoldOut = error.code === 'BOOKING_CAPACITY_EXCEEDED';
  return (
    <View className="flex-1 p-4">
      <EmptyState
        icon={CalendarX2}
        message={isSoldOut ? '남은 자리가 없어요. 다른 일정을 골라 주세요.' : error.message}
        action={
          bookingId ? (
            <Button variant="primary" onPress={() => router.push(bookingPath(bookingId))}>
              예약 보기
            </Button>
          ) : (
            <Button
              variant="primary"
              onPress={() => router.dismissTo({ pathname: '/programs/[programId]', params: { programId } })}
            >
              프로그램 보기
            </Button>
          )
        }
      />
    </View>
  );
}

/** 경로의 인원. 숫자가 아니거나 1보다 작으면 1명이다 (008 contracts/screens.md 1장) */
const peopleInPath = (value: string | undefined) => Math.max(/^\d{1,9}$/.test(value ?? '') ? Number(value) : 1, 1);

type FieldsProps = {
  form: Form;
  initialPeople: string | undefined;
  member: MyInfo;
  formKey: string;
  reload: () => Promise<unknown>;
  onBlocked: (error: ApiClientError) => void;
  onBooked: (booking: Booking) => void;
};

function Fields({ form, initialPeople, member, formKey, reload, onBlocked, onBooked }: FieldsProps) {
  const { scheduleId, unitPrice, selectableMaxPeople: max } = form;
  const router = useRouter();
  const queryClient = useQueryClient();
  const showActionError = useActionError();
  const scroll = useRef<ScrollViewInstance>(null);
  const [chosen, setChosen] = useState(() => Math.min(peopleInPath(initialPeople), max));
  const [initial] = useState(chosen);
  const [sending, setSending] = useState(false);
  const [notice, setNotice] = useState<{ text: string; toBookings?: boolean } | null>(null);
  const people = Math.min(chosen, max);
  // 응답만 받지 못한 신청은 이미 보낸 것이라, 내 예약에서 확인하러 갈 때 묻지 않음
  const { leaveDialog } = useLeaveWarning(people !== initial && !notice?.toBookings);

  const choose = (value: number) => {
    setChosen(value);
    // 로그인 화면에 다녀와도 고른 인원이 남게 경로에도 적음 (008 research R13)
    router.setParams({ people: String(value) });
  };
  const notify = (text: string, toBookings = false) => {
    setNotice({ text, toBookings });
    scroll.current?.scrollTo({ y: 0 });
  };

  const showFailure = async (error: unknown) => {
    if (isBlocking(error)) {
      onBlocked(error);
      return;
    }
    if (errorKind(error) === 'login') {
      showActionError(error);
      return;
    }
    if (!(error instanceof ApiClientError) || error.code === null) {
      notify('신청 결과를 받지 못했어요. 예약이 됐는지 내 예약에서 확인해 주세요.', true);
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

  return (
    <>
      <ScrollView ref={scroll} className="flex-1" contentContainerClassName="gap-8 p-4">
        {notice && (
          <View className="gap-3">
            <Notice>{notice.text}</Notice>
            {notice.toBookings && <Button onPress={() => router.dismissTo(BOOKINGS_PATH)}>내 예약 보기</Button>}
          </View>
        )}
        <View className="flex-row items-center gap-3">
          <Photo src={form.coverImageUrl} alt="대표 사진" className="size-16 rounded-control" />
          <View className="flex-1">
            <AppText variant="subtitle">{form.programTitle}</AppText>
            <AppText variant="caption" tone="muted">
              {form.hostActivityName}
            </AppText>
          </View>
        </View>
        <Section title="일정과 장소">
          {form.sessionStartAts.length > 1 ? (
            <SessionDates startAts={form.sessionStartAts} />
          ) : (
            <AppText>{formatDateTime(form.sessionStartAts[0]!)}</AppText>
          )}
          <AppText tone="muted">
            {form.detailAddress ? `${form.roadAddress}, ${form.detailAddress}` : form.roadAddress}
          </AppText>
        </Section>
        <PeopleStepper
          value={people}
          max={max}
          hint={`1회 최대 ${form.maxPartySize}명 · 잔여 ${form.remainingSeats}석`}
          disabled={sending}
          onChange={choose}
        />
        <Section title="예상 금액">
          <View className="flex-row flex-wrap items-baseline justify-between gap-2">
            <AppText tone="muted">
              {unitPrice === 0 ? `1인 · ${people}명` : `${formatMoney(unitPrice)} × ${people}명`}
            </AppText>
            <AppText accessibilityLiveRegion="polite" variant="title">
              {formatPrice(estimatedAmount(unitPrice, people))}
            </AppText>
          </View>
          <AppText variant="caption" tone="muted">
            {BOOKING_POLICY.payment}
          </AppText>
        </Section>
        <Section title="예약 확정">
          <AppText>{BOOKING_POLICY.confirm[form.confirmMode]}</AppText>
          {/* 008 FR-005 */}
          {form.confirmMode === 'APPROVAL' && (
            <AppText tone="muted">
              신청 후 48시간 안에 확정되지 않으면 자동으로 거절돼요. 첫 회차가 그보다 먼저 시작하면 그때까지예요.
            </AppText>
          )}
        </Section>
        <Section title="취소 규정">
          {form.confirmMode === 'APPROVAL' && <Rule>{BOOKING_POLICY.cancel[0]}</Rule>}
          {form.cancellableAfterConfirm ? (
            <Rule>{`${BOOKING_POLICY.cancel[1]} 이 일정은 ${formatDateTime(form.guestCancelDueAt)}까지예요.`}</Rule>
          ) : (
            <Rule bold>첫 회차 시작까지 24시간이 남지 않아 확정되면 취소할 수 없어요.</Rule>
          )}
        </Section>
        <Section title="예약자">
          <View>
            <AppText>{member.name}</AppText>
            <AppText>{formatPhone(member.phone)}</AppText>
          </View>
          <AppText variant="caption" tone="muted">
            호스트에게는 이름과 연락처만 보여요. 바꾸려면 회원 정보를 수정해 주세요.
          </AppText>
          <Button className="self-start" onPress={() => router.push('/me/edit')}>
            회원 정보 수정
          </Button>
        </Section>
      </ScrollView>
      <BottomBar>
        <Button variant="primary" loading={sending} onPress={() => void book()}>
          {`${people}명 예약 신청`}
        </Button>
      </BottomBar>
      {leaveDialog}
    </>
  );
}

const Rule = ({ bold, children }: { bold?: boolean; children: string }) => (
  <View className="flex-row gap-2">
    <AppText>•</AppText>
    <AppText bold={bold} className="flex-1">
      {children}
    </AppText>
  </View>
);

import type { components } from '@gachibook/api-types';
import {
  ApiClientError,
  BOOKING_POLICY,
  BOOKING_REASON_LABELS,
  errorKind,
  formatDateTime,
  formatPhone,
  formatPrice,
  formatSessions,
  POLITE_COPY,
  STATUS_LABELS,
} from '@gachibook/shared';
import { useQuery } from '@tanstack/react-query';
import { useRouter } from 'expo-router';
import { useState } from 'react';
import { Linking, Pressable, View, type ViewProps } from 'react-native';

import { Photo } from '@/components/display/Photo';
import { currentStatus } from '@/components/feedback/ConflictNotice';
import { useToast } from '@/components/feedback/Toast';
import { Section } from '@/components/layout/Section';
import { QueryView } from '@/components/list/QueryView';
import { Notice } from '@/components/member/Notice';
import { PlaceMap } from '@/components/program/PlaceMap';
import { AppText } from '@/components/ui/AppText';
import { Button } from '@/components/ui/Button';
import { apiFetch } from '@/lib/api/client';
import { useActionError } from '@/lib/api/useActionError';
import { BOOKINGS_API } from '@/lib/booking/bookings';

import { BookingBadge, DeletedProgramBadge } from './BookingBadge';
import { CancelDialog, type CancelReason } from './CancelDialog';
import { ReducePeopleDialog } from './ReducePeopleDialog';

type Booking = components['schemas']['MyBookingDetail'];

const STATUS_NAMES: Record<string, string> = STATUS_LABELS.guestBooking;
const REASON_NAMES: Record<string, string> = { ...BOOKING_REASON_LABELS.guest, ...BOOKING_REASON_LABELS.system };

type MapProps = { mapSeen: boolean; onMapLayout: ViewProps['onLayout'] };

/** C-06의 내용. 지도를 화면에 들어올 때 불러오도록 스크롤 내용의 바로 아래에 둔다 */
export function BookingDetail({ id, ...map }: MapProps & { id: string }) {
  const api = `${BOOKINGS_API}/${id}`;
  const query = useQuery({ queryKey: [api], queryFn: () => apiFetch<Booking>(api) });
  return (
    <QueryView query={query}>
      {(booking) => <Content booking={booking} api={api} reload={query.refetch} {...map} />}
    </QueryView>
  );
}

type ContentProps = MapProps & { booking: Booking; api: string; reload: () => Promise<unknown> };

function Content({ booking, api, reload, mapSeen, onMapLayout }: ContentProps) {
  const { announcements, availableActions, guestCancelDueAt, host, program, reason, roadAddress } = booking;
  const [opened, setOpened] = useState<'cancel' | 'reduce' | null>(null);
  const [pending, setPending] = useState(false);
  const toast = useToast();
  const showActionError = useActionError();

  const showFailure = (error: unknown) => {
    if (errorKind(error) !== 'alreadyProcessed') {
      showActionError(error);
      return;
    }
    const status = currentStatus(error as ApiClientError);
    toast.error(POLITE_COPY.processedTitle + (status ? ` 현재 상태: ${STATUS_NAMES[status] ?? status}` : ''));
  };
  const process = async (path: string, method: 'POST' | 'PUT', json: unknown, done: string) => {
    setPending(true);
    try {
      await apiFetch(`${api}/${path}`, { method, json });
      toast.success(done);
      await reload();
    } catch (error) {
      showFailure(error);
      // 기한이 지났거나 다른 곳에서 바뀌어 거절됐으면 화면이 옛 내용임 (008 contracts/screens.md 2장)
      if (error instanceof ApiClientError && error.code !== null && errorKind(error) !== 'login') {
        await reload();
      }
    } finally {
      setPending(false);
      // 짧은 안내는 열린 창 뒤에 가려지므로 실패해도 창을 닫음
      setOpened(null);
    }
  };
  const cancel = (json: CancelReason) => process('cancellation', 'POST', json, '예약을 취소했어요.');
  const reduce = (people: number) =>
    process('people', 'PUT', { people, version: booking.version }, `인원을 ${people}명으로 줄였어요.`);

  return (
    <View className="gap-8">
      <View className="gap-4">
        <View className="flex-row flex-wrap items-center gap-2">
          <BookingBadge status={booking.status} />
          {program.deleted && <DeletedProgramBadge />}
          <AppText variant="caption" tone="muted">{`예약 번호 ${booking.bookingNumber}`}</AppText>
        </View>
        <ProgramSummary program={program} />
      </View>

      <View className="gap-2.5">
        {reason && (
          <Info name="사유">{[reason.code && REASON_NAMES[reason.code], reason.text].filter(Boolean).join('\n')}</Info>
        )}
        <Info name="일시">{formatSessions(booking.sessionStartAts)}</Info>
        <Info name="인원">{`${booking.people}명`}</Info>
        <Info name="1인당 가격">{formatPrice(booking.unitPrice)}</Info>
        <Info name="예상 금액" bold>
          {formatPrice(booking.estimatedAmount)}
        </Info>
        <Info name="신청 시각">{formatDateTime(booking.requestedAt)}</Info>
      </View>

      {/* 009 FR-007: 최신순. 취소·거절된 예약에는 그 전에 보낸 것만 서버가 넘김 */}
      {announcements.length > 0 && (
        <Section title="호스트 안내">
          <View className="gap-4">
            {announcements.map(({ id, content, sentAt }) => (
              <View key={id} className="gap-1">
                <AppText variant="caption" tone="muted">
                  {formatDateTime(sentAt)}
                </AppText>
                <AppText>{content}</AppText>
              </View>
            ))}
          </View>
        </Section>
      )}
      {host && <Host host={host} />}
      {roadAddress && (
        <Section title="장소" onLayout={onMapLayout}>
          <PlaceMap roadAddress={roadAddress} detailAddress={booking.detailAddress} seen={mapSeen} />
        </Section>
      )}
      {program.materials && (
        <Section title="준비물">
          <AppText>{program.materials}</AppText>
        </Section>
      )}

      <Actions booking={booking} onCancel={() => setOpened('cancel')} onReduce={() => setOpened('reduce')} />
      {availableActions.includes('CANCEL') && (
        <CancelDialog
          open={opened === 'cancel'}
          pending={pending}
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
          pending={pending}
          onConfirm={(people) => void reduce(people)}
          onClose={() => setOpened(null)}
        />
      )}
    </View>
  );
}

/** 누르면 C-03으로 가는 프로그램 요약. 삭제된 프로그램은 갈 곳이 없다 (006 FR-010) */
function ProgramSummary({ program }: { program: Booking['program'] }) {
  const router = useRouter();
  const content = (
    <>
      <Photo src={program.coverImageUrl} alt="대표 사진" className="size-16 rounded-control" />
      <AppText variant="subtitle" className="flex-1">
        {program.title}
      </AppText>
    </>
  );
  if (program.deleted) {
    return <View className="flex-row items-center gap-3">{content}</View>;
  }
  return (
    <Pressable
      accessibilityRole="link"
      onPress={() => router.push({ pathname: '/programs/[programId]', params: { programId: program.id } })}
      className="flex-row items-center gap-3"
    >
      {content}
    </Pressable>
  );
}

function Host({ host: { activityName, phone } }: { host: NonNullable<Booking['host']> }) {
  const toast = useToast();
  const call = () => Linking.openURL(`tel:${phone}`).catch(() => toast.error('전화 앱을 열지 못했어요.'));
  return (
    <Section title="호스트">
      <AppText bold>{activityName}</AppText>
      <Pressable
        accessibilityRole="link"
        accessibilityLabel={`전화 걸기, ${formatPhone(phone)}`}
        onPress={() => void call()}
        className="min-h-12 justify-center self-start"
      >
        <AppText tone="primary">{formatPhone(phone)}</AppText>
      </Pressable>
    </Section>
  );
}

function Info({ name, bold, children }: { name: string; bold?: boolean; children: string }) {
  return (
    <View className="flex-row gap-3">
      <AppText tone="muted" className="w-24">
        {name}
      </AppText>
      <AppText bold={bold} className="flex-1">
        {children}
      </AppText>
    </View>
  );
}

type ActionsProps = { booking: Booking; onCancel: () => void; onReduce: () => void };

/** 지금 할 수 있는 동작과 기한. 할 수 없으면 이유를 알린다 (008 contracts/screens.md 2장) */
function Actions({ booking, onCancel, onReduce }: ActionsProps) {
  const { availableActions, guestCancelDueAt, rejectDueAt, status } = booking;
  if (status !== 'REQUESTED' && status !== 'CONFIRMED') {
    return null;
  }
  if (!availableActions.includes('CANCEL')) {
    return (
      <Notice>
        {status === 'REQUESTED'
          ? '처리 기한이 지나 곧 거절로 바뀌어요.'
          : '취소할 수 있는 기한이 지났어요. 바꿀 일이 있으면 호스트에게 연락해 주세요.'}
      </Notice>
    );
  }
  return (
    <View className="gap-3">
      {status === 'REQUESTED' && rejectDueAt && (
        <AppText>{`${formatDateTime(rejectDueAt)}까지 확정되지 않으면 자동으로 거절돼요.`}</AppText>
      )}
      {guestCancelDueAt && (
        <AppText tone="muted">{`${formatDateTime(guestCancelDueAt)}까지 취소할 수 있어요.`}</AppText>
      )}
      <AppText tone="muted">{BOOKING_POLICY.addPeople}</AppText>
      <View className="flex-row gap-2">
        {availableActions.includes('REDUCE_PEOPLE') && (
          <Button className="flex-1" onPress={onReduce}>
            인원 줄이기
          </Button>
        )}
        <Button className="flex-1" onPress={onCancel}>
          예약 취소
        </Button>
      </View>
    </View>
  );
}

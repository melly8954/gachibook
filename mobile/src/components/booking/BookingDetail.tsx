import type { components } from '@gachibook/api-types';
import { badgeColors } from '@gachibook/design-tokens';
import {
  ApiClientError,
  BOOKING_POLICY,
  BOOKING_REASON_LABELS,
  BOOKING_STEPS,
  type BookingProgress,
  bookingProgress,
  errorKind,
  formatDateTime,
  formatPhone,
  formatPrice,
  POLITE_COPY,
  STATUS_LABELS,
} from '@gachibook/shared';
import { useQuery } from '@tanstack/react-query';
import { useRouter } from 'expo-router';
import Check from 'lucide-react-native/icons/check';
import ChevronDown from 'lucide-react-native/icons/chevron-down';
import Phone from 'lucide-react-native/icons/phone';
import UserRound from 'lucide-react-native/icons/user-round';
import { useColorScheme } from 'nativewind';
import { useState } from 'react';
import { Linking, Pressable, Text, View, type ViewProps } from 'react-native';

import { BOOKING_TONES } from '@/components/display/bookingStatusTone';
import { Photo } from '@/components/display/Photo';
import { currentStatus } from '@/components/feedback/ConflictNotice';
import { useToast } from '@/components/feedback/Toast';
import { Section } from '@/components/layout/Section';
import { QueryView } from '@/components/list/QueryView';
import { Notice } from '@/components/member/Notice';
import { HostSection } from '@/components/program/HostSection';
import { PlaceMap } from '@/components/program/PlaceMap';
import { SessionDates } from '@/components/program/SessionDates';
import { AppText } from '@/components/ui/AppText';
import { Button } from '@/components/ui/Button';
import { apiFetch } from '@/lib/api/client';
import { useActionError } from '@/lib/api/useActionError';
import { BOOKINGS_API } from '@/lib/booking/bookings';
import { useColors } from '@/lib/theme/useColors';

import { BookingBadge, DeletedProgramBadge } from './BookingBadge';
import { CancelDialog, type CancelReason } from './CancelDialog';
import { ReducePeopleDialog } from './ReducePeopleDialog';

type Booking = components['schemas']['MyBookingDetail'];

const STATUS_NAMES: Record<string, string> = STATUS_LABELS.guestBooking;
const REASON_NAMES: Record<string, string> = { ...BOOKING_REASON_LABELS.guest, ...BOOKING_REASON_LABELS.system };

type PlaceProps = {
  mapSeen: boolean;
  onMapLayout: ViewProps['onLayout'];
  /** 위의 호스트를 누름. 아래의 호스트 구역으로 내려간다 */
  onHostPress: () => void;
  onHostLayout: ViewProps['onLayout'];
};

/** C-06의 내용. 지도를 화면에 들어올 때 불러오고 호스트 구역으로 내려갈 수 있도록 스크롤 내용의 바로 아래에 둔다 */
export function BookingDetail({ id, ...places }: PlaceProps & { id: string }) {
  const api = `${BOOKINGS_API}/${id}`;
  const query = useQuery({ queryKey: [api], queryFn: () => apiFetch<Booking>(api) });
  return (
    <QueryView query={query}>
      {(booking) => <Content booking={booking} api={api} reload={query.refetch} {...places} />}
    </QueryView>
  );
}

type ContentProps = PlaceProps & { booking: Booking; api: string; reload: () => Promise<unknown> };

function Content({ booking, api, reload, mapSeen, onMapLayout, onHostPress, onHostLayout }: ContentProps) {
  const { announcements, availableActions, guestCancelDueAt, host, program, roadAddress, sessionStartAts } = booking;
  const progress = bookingProgress(booking);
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
        <StatusBox booking={booking} progress={progress} />
        {host && <Host host={host} canCallLater={booking.status === 'REQUESTED'} onPress={onHostPress} />}
        <Actions booking={booking} onCancel={() => setOpened('cancel')} onReduce={() => setOpened('reduce')} />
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
      <Section title="일정">
        {sessionStartAts.length > 1 ? (
          <SessionDates startAts={sessionStartAts} pastCount={progress.pastCount} nextOrder={progress.nextOrder} />
        ) : (
          <AppText>{formatDateTime(sessionStartAts[0]!)}</AppText>
        )}
      </Section>
      <Section title="예약 정보">
        <View className="gap-2.5">
          <Info name="인원">{`${booking.people}명`}</Info>
          <Info name="1인당 가격">{formatPrice(booking.unitPrice)}</Info>
          <Info name="예상 금액" bold>
            {formatPrice(booking.estimatedAmount)}
          </Info>
          <Info name="신청 시각">{formatDateTime(booking.requestedAt)}</Info>
        </View>
      </Section>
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
      {host && (
        <Section title="호스트" onLayout={onHostLayout}>
          <HostSection host={host} programId={program.id} />
        </Section>
      )}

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

const BOX_LOOKS = {
  yellow: {
    box: 'bg-badge-yellow',
    text: 'text-badge-yellow-text',
    line: 'bg-badge-yellow-text',
    ring: 'border-badge-yellow-text',
  },
  green: {
    box: 'bg-badge-green',
    text: 'text-badge-green-text',
    line: 'bg-badge-green-text',
    ring: 'border-badge-green-text',
  },
  blue: {
    box: 'bg-badge-blue',
    text: 'text-badge-blue-text',
    line: 'bg-badge-blue-text',
    ring: 'border-badge-blue-text',
  },
  gray: {
    box: 'bg-badge-gray',
    text: 'text-badge-gray-text',
    line: 'bg-badge-gray-text',
    ring: 'border-badge-gray-text',
  },
};

/** 진행 단계, 상태 문장, 회차·인원·예상 금액을 모은 상자 (008 C-06, ui-design 8장) */
function StatusBox({ booking, progress }: { booking: Booking; progress: BookingProgress }) {
  const { reason, status } = booking;
  const { body, doneSteps, session, title } = progress;
  const tone = BOOKING_TONES[status];
  const { box, text, line, ring } = BOX_LOOKS[tone];
  const mark = badgeColors[useColorScheme().colorScheme === 'dark' ? 'dark' : 'light'][tone].background;
  const facts = [
    [session.name, formatDateTime(session.startAt)],
    ['인원', `${booking.people}명`],
    ['예상 금액', formatPrice(booking.estimatedAmount)],
  ];
  return (
    <View className={`gap-4 rounded-card p-4 ${box}`}>
      {doneSteps !== null && (
        <View className="flex-row">
          {BOOKING_STEPS.map((name, index) => {
            const isDone = index < doneSteps;
            const isCurrent = index === doneSteps;
            const state = isDone ? '마침' : isCurrent ? '지금 단계' : '남음';
            return (
              <View
                key={name}
                accessible
                accessibilityLabel={`${name}, ${state}`}
                className="flex-1 items-center gap-1"
              >
                {index > 0 && (
                  <View
                    className={`absolute top-3.5 right-1/2 left-[-50%] mx-3.5 h-0.5 ${line} ${index <= doneSteps ? '' : 'opacity-30'}`}
                  />
                )}
                <View
                  className={`size-7 items-center justify-center rounded-pill border-2 ${ring} ${isDone ? line : ''} ${isDone || isCurrent ? '' : 'opacity-50'}`}
                >
                  {isDone ? (
                    <Check color={mark} size={16} />
                  ) : (
                    <Text className={`text-label ${text}`}>{index + 1}</Text>
                  )}
                </View>
                <Text className={`text-label ${text}`}>{name}</Text>
              </View>
            );
          })}
        </View>
      )}
      <View className="gap-1">
        <Text className={`text-subtitle ${text}`}>{title}</Text>
        {body && <Text className={`text-body ${text}`}>{body}</Text>}
        {reason && (
          <View className="flex-row gap-2">
            <Text className={`text-body font-bold ${text}`}>사유</Text>
            <Text className={`flex-1 text-body ${text}`}>
              {[reason.code && REASON_NAMES[reason.code], reason.text].filter(Boolean).join('\n')}
            </Text>
          </View>
        )}
      </View>
      <View className={`h-px opacity-20 ${line}`} />
      <View className="flex-row flex-wrap gap-x-6 gap-y-2">
        {facts.map(([name, value]) => (
          <View key={name}>
            <Text className={`text-caption ${text}`}>{name}</Text>
            <Text className={`text-body font-bold ${text}`}>{value}</Text>
          </View>
        ))}
      </View>
    </View>
  );
}

type HostProps = {
  host: NonNullable<Booking['host']>;
  /** 확정을 기다리는 중이라 연락처가 나중에 보인다 */
  canCallLater: boolean;
  onPress: () => void;
};

/** 호스트와 연락처. 누르면 아래의 호스트 구역으로 내려간다. 연락처는 확정된 예약에만 온다 (005 FR-005, 008 C-06) */
function Host({ host: { activityName, phone, profileImageUrl }, canCallLater, onPress }: HostProps) {
  const colors = useColors();
  const toast = useToast();
  const call = () => Linking.openURL(`tel:${phone}`).catch(() => toast.error('전화 앱을 열지 못했어요.'));
  return (
    <View className="flex-row flex-wrap items-center justify-between gap-x-3">
      <Pressable
        accessibilityRole="button"
        accessibilityLabel={`호스트 ${activityName}`}
        onPress={onPress}
        className="min-h-12 shrink flex-row items-center gap-3"
      >
        <Photo src={profileImageUrl} alt="" icon={UserRound} className="size-11 rounded-pill" />
        <View className="shrink">
          <View className="flex-row items-center gap-0.5">
            <AppText bold className="shrink">
              {activityName}
            </AppText>
            <ChevronDown color={colors.text} size={16} />
          </View>
          {canCallLater && (
            <AppText variant="caption" tone="muted">
              예약이 확정되면 연락처가 보여요
            </AppText>
          )}
        </View>
      </Pressable>
      {phone && (
        <Pressable
          accessibilityRole="link"
          accessibilityLabel={`전화 걸기, ${formatPhone(phone)}`}
          onPress={() => void call()}
          className="min-h-12 flex-row items-center gap-1.5"
        >
          <Phone color={colors.text} size={16} />
          <AppText bold tone="primary">
            {formatPhone(phone)}
          </AppText>
        </Pressable>
      )}
    </View>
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
  const { availableActions, guestCancelDueAt, status } = booking;
  if (!availableActions.includes('CANCEL')) {
    // 기한이 지난 신청됨은 상태 상자가 곧 거절된다고 알림
    return status === 'CONFIRMED' ? (
      <Notice>취소할 수 있는 기한이 지났어요. 바꿀 일이 있으면 호스트에게 연락해 주세요.</Notice>
    ) : null;
  }
  return (
    <View className="gap-3">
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

import { formatDateTime } from '@gachibook/shared';
import { useInfiniteQuery } from '@tanstack/react-query';
import { useRouter } from 'expo-router';
import BellOff from 'lucide-react-native/icons/bell-off';
import { useState } from 'react';
import { View } from 'react-native';

import { ConfirmDialog } from '@/components/feedback/ConfirmDialog';
import { Screen } from '@/components/layout/Screen';
import { CursorList, type CursorPage } from '@/components/list/CursorList';
import { EmptyState } from '@/components/list/EmptyState';
import { MemberOnly } from '@/components/member/MemberOnly';
import { NotificationRow } from '@/components/notification/NotificationRow';
import { AppText } from '@/components/ui/AppText';
import { Button } from '@/components/ui/Button';
import { apiFetch } from '@/lib/api/client';
import { useActionError } from '@/lib/api/useActionError';
import {
  NOTIFICATIONS_API,
  useOpenTarget,
  useReadAll,
  useReadNotification,
  useUnreadCount,
  type NotificationItem,
} from '@/lib/notification/notifications';

/** C-16 알림함 (009 FR-004) */
export default function NotificationsScreen() {
  return (
    <Screen title="알림함" scroll={false}>
      <MemberOnly padded>{() => <Notifications />}</MemberOnly>
    </Screen>
  );
}

function Notifications() {
  const router = useRouter();
  const read = useReadNotification();
  const goTo = useOpenTarget();
  const [opened, setOpened] = useState<NotificationItem | null>(null);
  const open = (item: NotificationItem) => {
    setOpened(item);
    if (!item.read) {
      void read(item.id);
    }
  };
  const close = () => setOpened(null);
  const query = useInfiniteQuery({
    queryKey: [NOTIFICATIONS_API],
    queryFn: ({ pageParam }) =>
      apiFetch<CursorPage<NotificationItem>>(
        NOTIFICATIONS_API + (pageParam ? `?cursor=${encodeURIComponent(pageParam)}` : ''),
      ),
    initialPageParam: '',
    getNextPageParam: (page) => page.nextCursor,
  });
  const lastId = query.data?.pages[0].items[0]?.id;
  return (
    <>
      <CursorList
        query={query}
        itemKey={({ id }) => String(id)}
        divided
        header={() => (lastId === undefined ? <></> : <ListHeader lastId={lastId} />)}
        renderItem={(item) => <NotificationRow notification={item} onOpen={() => open(item)} />}
        footer={
          lastId !== undefined && !query.hasNextPage ? (
            <AppText variant="caption" tone="muted">
              90일이 지난 알림은 사라져요.
            </AppText>
          ) : undefined
        }
        empty={
          <EmptyState
            icon={BellOff}
            message="아직 받은 알림이 없어요."
            action={<Button onPress={() => router.navigate('/programs')}>프로그램 둘러보기</Button>}
          />
        }
      />
      {opened && (
        <ConfirmDialog
          open
          dismissible
          caption={formatDateTime(opened.createdAt)}
          title={opened.message}
          confirmLabel="자세히 보기"
          confirmVariant="primary"
          onConfirm={() => {
            // 뒤로 오면 창이 닫힌 알림함이 보이게 함
            close();
            goTo(opened.id, opened.targetPath);
          }}
          onClose={close}
        >
          {opened.detail && <AppText>{opened.detail}</AppText>}
        </ConfirmDialog>
      )}
    </>
  );
}

/** 안 읽은 수와, 화면이 받은 가장 최근 알림까지 읽음으로 바꾸는 버튼 (009 research R13) */
function ListHeader({ lastId }: { lastId: number }) {
  const { count } = useUnreadCount();
  const readAll = useReadAll();
  const showActionError = useActionError();
  const [sending, setSending] = useState(false);
  const send = async () => {
    setSending(true);
    try {
      await readAll(lastId);
    } catch (error) {
      showActionError(error);
    } finally {
      setSending(false);
    }
  };
  return (
    <View className="flex-row items-center justify-between gap-3 border-b border-divider">
      <AppText variant="caption" tone="muted">{`안 읽은 알림 ${count.toLocaleString('ko-KR')}개`}</AppText>
      {/* 글자 버튼의 안쪽 여백만큼 밀어 글자를 목록의 오른쪽 끝에 맞춤 */}
      <Button variant="text" className="-mr-5" disabled={count === 0} loading={sending} onPress={() => void send()}>
        모두 읽음
      </Button>
    </View>
  );
}

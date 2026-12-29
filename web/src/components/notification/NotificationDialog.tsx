'use client';

import { formatAdminDateTime, formatDateTime } from '@gachibook/shared';

import { Dialog } from '@/components/feedback/Dialog';
import { Button, ButtonLink } from '@/components/ui/Button';
import { useArea } from '@/lib/area/AreaProvider';
import type { NotificationItem } from '@/lib/notification/notifications';

type NotificationDialogProps = {
  /** 없으면 닫혀 있다 */
  notification: NotificationItem | null;
  onClose: () => void;
};

/** 알림의 전체 글과 관련 화면으로 가는 버튼 (009 C-16, H-11) */
export function NotificationDialog({ notification, onClose }: NotificationDialogProps) {
  const { isManage } = useArea();
  const formatTime = isManage ? formatAdminDateTime : formatDateTime;
  return (
    <Dialog
      content
      open={notification !== null}
      title={notification?.message ?? ''}
      caption={notification ? formatTime(notification.createdAt) : undefined}
      onEscape={onClose}
    >
      {notification && (
        <>
          {notification.detail && <p className="mt-3 whitespace-pre-line wrap-anywhere">{notification.detail}</p>}
          <div className="mt-6 flex justify-end gap-2">
            <Button onClick={onClose}>닫기</Button>
            {/* 뒤로 오면 창이 닫힌 알림함이 보이게 함 */}
            <ButtonLink href={notification.targetPath} variant="primary" onClick={onClose}>
              자세히 보기
            </ButtonLink>
          </div>
        </>
      )}
    </Dialog>
  );
}

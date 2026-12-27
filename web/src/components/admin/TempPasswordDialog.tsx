'use client';

import type { components } from '@gachibook/api-types';
import { formatAdminDateTime } from '@gachibook/shared';

import { Dialog } from '@/components/feedback/Dialog';

import { OneTimePassword } from './OneTimePassword';

export type TempPassword = components['schemas']['TempPassword'];

type TempPasswordDialogProps = {
  /** 만들기나 초기화의 응답. 주소, 브라우저 저장소, 서버 데이터 캐시에 두지 않고 화면의 상태로만 넘긴다 */
  issued: TempPassword | null;
  onClose: () => void;
};

/**
 * 임시 비밀번호를 한 번만 보이는 창 (002 FR-002, admin-screens 4장)
 *
 * 실수로 닫으면 다시 볼 수 없으므로 닫기 버튼으로만 닫는다.
 */
export function TempPasswordDialog({ issued, onClose }: TempPasswordDialogProps) {
  return (
    <Dialog open={issued !== null} title="임시 비밀번호">
      {issued && (
        <OneTimePassword
          password={issued.tempPassword}
          detail={<p className="mt-2">사용 기한: {formatAdminDateTime(issued.tempPasswordExpiresAt)}</p>}
          onClose={onClose}
        >
          운영자에게 전달하십시오. 이 창을 닫으면 다시 볼 수 없습니다. 잃어버리면 비밀번호를 다시 초기화해야 합니다.
        </OneTimePassword>
      )}
    </Dialog>
  );
}

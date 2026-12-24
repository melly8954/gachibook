'use client';

import type { components } from '@gachibook/api-types';
import { formatAdminDateTime } from '@gachibook/shared';
import { useState } from 'react';

import { Dialog } from '@/components/feedback/Dialog';
import { Button } from '@/components/ui/Button';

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
      {issued && <Content issued={issued} onClose={onClose} />}
    </Dialog>
  );
}

function Content({ issued, onClose }: { issued: TempPassword; onClose: () => void }) {
  const [copyResult, setCopyResult] = useState('');
  const copy = () =>
    navigator.clipboard.writeText(issued.tempPassword).then(
      () => setCopyResult('복사했습니다.'),
      () => setCopyResult('복사하지 못했습니다. 비밀번호를 직접 선택해 복사하십시오.'),
    );
  return (
    <>
      <p className="mt-2 text-text-muted">
        운영자에게 전달하십시오. 이 창을 닫으면 다시 볼 수 없습니다. 잃어버리면 비밀번호를 다시 초기화해야 합니다.
      </p>
      <p
        data-testid="temp-password"
        className="mt-4 rounded-admin-control bg-surface px-4 py-3 font-mono text-admin-title break-all select-all"
      >
        {issued.tempPassword}
      </p>
      <p className="mt-2">사용 기한: {formatAdminDateTime(issued.tempPasswordExpiresAt)}</p>
      <p role="status" className="mt-2 min-h-5 text-admin-caption text-text-muted">
        {copyResult}
      </p>
      <div className="mt-3 flex justify-end gap-2">
        <Button onClick={() => void copy()}>복사</Button>
        <Button variant="primary" onClick={onClose}>
          닫기
        </Button>
      </div>
    </>
  );
}

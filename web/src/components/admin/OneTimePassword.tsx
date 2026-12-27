'use client';

import { useState } from 'react';

import { Button } from '@/components/ui/Button';

type OneTimePasswordProps = {
  password: string;
  /** 비밀번호를 쓰는 곳과 잃어버렸을 때 할 일 */
  children: React.ReactNode;
  /** 비밀번호 아래에 덧붙일 내용 */
  detail?: React.ReactNode;
  onClose: () => void;
};

/** 다시 볼 수 없는 비밀번호와 복사, 닫기 버튼. 창 안에 둔다 */
export function OneTimePassword({ password, children, detail, onClose }: OneTimePasswordProps) {
  const [copyResult, setCopyResult] = useState('');
  const copy = () =>
    navigator.clipboard.writeText(password).then(
      () => setCopyResult('복사했습니다.'),
      () => setCopyResult('복사하지 못했습니다. 비밀번호를 직접 선택해 복사하십시오.'),
    );
  return (
    <>
      <p className="mt-2 text-text-muted">{children}</p>
      <p
        data-testid="one-time-password"
        className="mt-4 rounded-admin-control bg-surface px-4 py-3 font-mono text-admin-title break-all select-all"
      >
        {password}
      </p>
      {detail}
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

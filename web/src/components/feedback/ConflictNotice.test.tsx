import { ApiClientError } from '@gachibook/shared';
import { render, screen } from '@testing-library/react';
import { expect, it, vi } from 'vitest';

import { AreaProvider } from '@/lib/area/AreaProvider';

import { ConflictNotice } from './ConflictNotice';

it('이미 처리된 건은 현재 상태를 화면 이름으로 보이고 다시 불러올 수 있다', () => {
  const error = new ApiClientError(409, {
    code: 'ALREADY_PROCESSED',
    message: '',
    fieldErrors: null,
    details: { currentStatus: 'APPROVED' },
    traceId: '',
  });
  const onReload = vi.fn();
  render(
    <AreaProvider area="host">
      <ConflictNotice error={error} statusLabel={(status) => ({ APPROVED: '승인됨' })[status] ?? status} onReload={onReload} />
    </AreaProvider>,
  );

  expect(screen.getByText('이미 처리됐어요.')).toBeTruthy();
  expect(screen.getByText('현재 상태: 승인됨')).toBeTruthy();
  screen.getByRole('button', { name: '최신 내용 불러오기' }).click();
  expect(onReload).toHaveBeenCalledOnce();
});

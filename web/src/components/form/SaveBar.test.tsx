import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, expect, it, vi } from 'vitest';
import { z } from 'zod';

import { AreaProviders } from '@/components/layout/AreaProviders';

import { AppForm } from './AppForm';
import { TextField } from './fields';
import { SaveBar, SaveBarArea } from './SaveBar';
import { SubmitButton } from './SubmitButton';

vi.mock('next/navigation', () => ({ useRouter: () => ({ replace: vi.fn() }) }));

afterEach(cleanup);

it('양식 밖의 막대에 그린 버튼으로도 양식을 저장한다', async () => {
  const onSubmit = vi.fn(async () => undefined);
  const { container } = render(
    <AreaProviders area="admin">
      <SaveBarArea>
        <AppForm schema={z.object({ name: z.string() })} defaultValues={{ name: '홍길동' }} onSubmit={onSubmit}>
          <TextField name="name" label="이름" />
          <SaveBar>
            <SubmitButton>저장</SubmitButton>
          </SaveBar>
        </AppForm>
      </SaveBarArea>
    </AreaProviders>,
  );
  const save = screen.getByRole('button', { name: '저장' });
  expect(container.querySelector('form')?.contains(save)).toBe(false);
  expect(container.querySelector('[data-save-bar]')?.contains(save)).toBe(true);

  fireEvent.click(save);
  await waitFor(() => expect(onSubmit).toHaveBeenCalledWith({ name: '홍길동' }, expect.anything()));
});

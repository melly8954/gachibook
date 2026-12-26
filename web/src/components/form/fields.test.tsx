import { cleanup, createEvent, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, expect, it, vi } from 'vitest';
import { z } from 'zod';

import { AreaProviders } from '@/components/layout/AreaProviders';

import { AppForm } from './AppForm';
import { TextField } from './fields';
import { SubmitButton } from './SubmitButton';

vi.mock('next/navigation', () => ({ useRouter: () => ({ replace: vi.fn() }) }));

const schema = z.object({ phone: z.string(), price: z.string(), password: z.string(), confirm: z.string() });
const onSubmit = vi.fn(async () => undefined);

function renderForm() {
  render(
    <AreaProviders area="customer">
      <AppForm schema={schema} defaultValues={{ phone: '', price: '', password: '', confirm: '' }} onSubmit={onSubmit}>
        <TextField name="phone" label="연락처" type="tel" format="phone" />
        <TextField name="price" label="가격" format="amount" />
        <TextField name="password" label="비밀번호" type="password" />
        <TextField name="confirm" label="비밀번호 확인" type="password" />
        <SubmitButton>저장</SubmitButton>
      </AppForm>
    </AreaProviders>,
  );
}

const field = (label: string) => screen.getByLabelText<HTMLInputElement>(label);

afterEach(() => {
  cleanup();
  onSubmit.mockClear();
});

it('넣은 값의 모양을 맞추고 맞춘 값을 저장한다', async () => {
  renderForm();
  fireEvent.change(field('연락처'), { target: { value: '01012345678' } });
  fireEvent.change(field('가격'), { target: { value: '45000' } });
  expect(field('연락처').value).toBe('010-1234-5678');
  expect(field('가격').value).toBe('45,000');

  fireEvent.click(screen.getByRole('button', { name: '저장' }));
  await waitFor(() =>
    expect(onSubmit).toHaveBeenCalledWith(
      expect.objectContaining({ phone: '010-1234-5678', price: '45,000' }),
      expect.anything(),
    ),
  );
});

it('한글을 조합하는 동안에는 두었다가 조합이 끝나면 숫자만 남긴다', () => {
  renderForm();
  const phone = field('연락처');
  fireEvent.change(phone, { target: { value: '010' } });
  const composing = createEvent.input(phone, { target: { value: '010ㅎ' } });
  Object.defineProperty(composing, 'isComposing', { value: true });
  fireEvent(phone, composing);
  expect(phone.value).toBe('010ㅎ');

  fireEvent.compositionEnd(phone);
  expect(phone.value).toBe('010');
});

it('비밀번호는 칸마다 따로 보이고 다시 가려진다', () => {
  renderForm();
  expect(field('비밀번호').type).toBe('password');

  fireEvent.click(screen.getAllByRole('button', { name: '입력한 내용 보기' })[0]!);
  expect(field('비밀번호').type).toBe('text');
  expect(field('비밀번호 확인').type).toBe('password');
  expect(onSubmit).not.toHaveBeenCalled();

  fireEvent.click(screen.getByRole('button', { name: '입력한 내용 가리기' }));
  expect(field('비밀번호').type).toBe('password');
});

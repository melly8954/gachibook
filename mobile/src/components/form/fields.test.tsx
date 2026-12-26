import { act, fireEvent, renderRouter, screen } from 'expo-router/testing-library';
import { FormProvider, useForm } from 'react-hook-form';

import { TextField } from './fields';

function Fields() {
  const form = useForm({ defaultValues: { phone: '', password: '', confirm: '' } });
  return (
    <FormProvider {...form}>
      <TextField name="phone" label="연락처" format="phone" />
      <TextField name="password" label="비밀번호" secureTextEntry />
      <TextField name="confirm" label="비밀번호 확인" secureTextEntry />
    </FormProvider>
  );
}

beforeEach(async () => {
  await renderRouter({ index: Fields }, { initialUrl: '/' });
});

const phone = () => screen.getByLabelText('연락처');

it('넣은 번호에 하이픈을 붙이고 숫자 자판을 연다', async () => {
  await fireEvent.changeText(phone(), '01012345678');
  expect(phone().props.value).toBe('010-1234-5678');
  expect(phone().props.keyboardType).toBe('phone-pad');
  expect(phone().props.selection).toBeUndefined();
});

it('중간을 고치면 커서가 고친 자리에 남았다가 풀린다', async () => {
  await fireEvent.changeText(phone(), '01012345678');
  await fireEvent.changeText(phone(), '010-134-5678');
  expect(phone().props.value).toBe('010-1345-678');
  expect(phone().props.selection).toEqual({ start: 5, end: 5 });

  // renderRouter가 가짜 시계를 켜 둠
  await act(async () => jest.advanceTimersByTime(100));
  expect(phone().props.selection).toBeUndefined();
});

it('비밀번호는 칸마다 따로 보이고 다시 가려진다', async () => {
  const hidden = (label: string) => screen.getByLabelText(label).props.secureTextEntry;
  expect(hidden('비밀번호')).toBe(true);

  await fireEvent.press(screen.getAllByRole('button', { name: '입력한 내용 보기' })[0]!);
  expect(hidden('비밀번호')).toBe(false);
  expect(hidden('비밀번호 확인')).toBe(true);

  await fireEvent.press(screen.getByRole('button', { name: '입력한 내용 가리기' }));
  expect(hidden('비밀번호')).toBe(true);
});

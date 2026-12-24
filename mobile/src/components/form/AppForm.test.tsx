import { ApiClientError } from '@gachibook/shared';
import { Stack, useRouter } from 'expo-router';
import { fireEvent, renderRouter, screen, waitFor } from 'expo-router/testing-library';
import { z } from 'zod';

import { ToastProvider } from '@/components/feedback/Toast';
import { Screen } from '@/components/layout/Screen';
import { AppText } from '@/components/ui/AppText';

import { AppForm } from './AppForm';
import { TextField } from './fields';

const schema = z.object({ name: z.string().min(1, '이름을 입력해 주세요.'), phone: z.string() });
const onSubmit = jest.fn();

function FormScreen() {
  const router = useRouter();
  return (
    <Screen title="양식" scroll={false}>
      <AppForm
        schema={schema}
        defaultValues={{ name: '', phone: '' }}
        submitLabel="저장"
        onSubmit={onSubmit}
        onSaved={() => router.back()}
        onReload={async () => ({ name: '최신 이름', phone: '' })}
      >
        <TextField name="name" label="이름" />
        <TextField name="phone" label="휴대폰 번호" />
      </AppForm>
    </Screen>
  );
}

function HomeScreen() {
  const router = useRouter();
  return <AppText onPress={() => router.push('/form' as '/')}>홈 내용</AppText>;
}

async function openForm() {
  const app = await renderRouter(
    {
      _layout: () => (
        <ToastProvider>
          <Stack screenOptions={{ headerShown: false }} />
        </ToastProvider>
      ),
      index: HomeScreen,
      form: FormScreen,
    },
    { initialUrl: '/' },
  );
  await fireEvent.press(screen.getByText('홈 내용'));
  await screen.findByLabelText('이름');
  return app;
}

const save = () => fireEvent.press(screen.getByRole('button', { name: '저장' }));

const apiError = (code: 'VALIDATION_FAILED' | 'CONFLICT_MODIFIED', status: number, field?: string) =>
  new ApiClientError(status, {
    code,
    message: '확인해 주세요.',
    fieldErrors: field ? [{ field, message: '이미 쓰는 번호예요.' }] : null,
    details: null,
    traceId: 'test',
  });

beforeEach(() => onSubmit.mockReset());

it('001 FR-011: 칸을 벗어나면 오류를 보이고, 오류가 있으면 저장하지 않는다', async () => {
  await openForm();
  await fireEvent(screen.getByLabelText('이름'), 'blur');
  expect(await screen.findByText('이름을 입력해 주세요.')).toBeTruthy();
  await save();
  expect(onSubmit).not.toHaveBeenCalled();
});

it('서버의 칸 오류를 그 칸에 보이고 입력을 남긴다', async () => {
  onSubmit.mockRejectedValue(apiError('VALIDATION_FAILED', 400, 'phone'));
  await openForm();
  await fireEvent.changeText(screen.getByLabelText('이름'), '홍길동');
  await save();
  expect(await screen.findByText('이미 쓰는 번호예요.')).toBeTruthy();
  expect(screen.getByDisplayValue('홍길동')).toBeTruthy();
});

it('001 FR-022: 먼저 수정됐으면 입력을 남기고, 다시 불러오면 최신 값을 보인다', async () => {
  onSubmit.mockRejectedValue(apiError('CONFLICT_MODIFIED', 409));
  await openForm();
  await fireEvent.changeText(screen.getByLabelText('이름'), '홍길동');
  await save();
  expect(await screen.findByText('다른 사용자가 먼저 수정했어요.')).toBeTruthy();
  expect(screen.getByDisplayValue('홍길동')).toBeTruthy();
  await fireEvent.press(screen.getByRole('button', { name: '최신 내용 불러오기' }));
  expect(await screen.findByDisplayValue('최신 이름')).toBeTruthy();
});

it('001 FR-012: 저장하지 않고 뒤로 가면 묻고, 고른 대로 머무르거나 나간다', async () => {
  const app = await openForm();
  await fireEvent.changeText(screen.getByLabelText('이름'), '홍길동');
  await fireEvent.press(screen.getByRole('button', { name: '뒤로 가기' }));
  expect(await screen.findByText('이 화면에서 나갈까요?')).toBeTruthy();
  await fireEvent.press(screen.getByRole('button', { name: '머무르기' }));
  expect(app.getPathname()).toBe('/form');
  expect(screen.getByDisplayValue('홍길동')).toBeTruthy();

  await fireEvent.press(screen.getByRole('button', { name: '뒤로 가기' }));
  await fireEvent.press(await screen.findByRole('button', { name: '나가기' }));
  await waitFor(() => expect(app.getPathname()).toBe('/'));
});

it('저장한 뒤에는 묻지 않고 이동한다', async () => {
  onSubmit.mockResolvedValue(undefined);
  const app = await openForm();
  await fireEvent.changeText(screen.getByLabelText('이름'), '홍길동');
  await save();
  await waitFor(() => expect(app.getPathname()).toBe('/'));
  expect(screen.queryByText('이 화면에서 나갈까요?')).toBeNull();
});

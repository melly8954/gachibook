import { type ApiError } from '@gachibook/api-types';
import { ApiClientError } from '@gachibook/shared';
import { useRouter } from 'expo-router';
import { z } from 'zod';

import { useToast } from '@/components/feedback/Toast';
import { AppForm } from '@/components/form/AppForm';
import { TextField } from '@/components/form/fields';
import { Screen } from '@/components/layout/Screen';

const schema = z.object({
  name: z.string().min(1, '이름을 입력해 주세요.'),
  phone: z.string().regex(/^\d{10,11}$/, '휴대폰 번호를 숫자만 입력해 주세요.'),
  message: z.string().max(200, '200자까지 쓸 수 있어요.'),
});

const failure = (status: number, code: ApiError['code'], message: string, field?: string) =>
  new ApiClientError(status, {
    code,
    message,
    fieldErrors: field ? [{ field, message }] : null,
    details: null,
    traceId: 'dev',
  });

/** 이름에 "충돌", "거절", "실패"를 넣으면 저장이 그렇게 실패한다 */
export default function DevFormScreen() {
  const router = useRouter();
  const toast = useToast();
  return (
    <Screen title="양식" scroll={false}>
      <AppForm
        schema={schema}
        defaultValues={{ name: '', phone: '', message: '' }}
        submitLabel="저장"
        onSubmit={async ({ name }) => {
          await new Promise((resolve) => setTimeout(resolve, 1000));
          if (name === '충돌') {
            throw failure(409, 'CONFLICT_MODIFIED', '다른 사용자가 먼저 수정했어요.');
          }
          if (name === '거절') {
            throw failure(400, 'VALIDATION_FAILED', '이미 쓰는 번호예요.', 'phone');
          }
          if (name === '실패') {
            throw new Error('dev');
          }
          toast.success('저장했어요.');
        }}
        onSaved={() => router.back()}
        onReload={async () => ({ name: '최신 이름', phone: '01012345678', message: '' })}
      >
        <TextField
          name="name"
          label="이름"
          required
          hint="충돌, 거절, 실패를 입력하고 저장하면 그 오류를 볼 수 있어요."
          placeholder="이름"
        />
        <TextField name="phone" label="휴대폰 번호" required placeholder="01012345678" keyboardType="number-pad" />
        <TextField name="message" label="남길 말" multiline />
      </AppForm>
    </Screen>
  );
}

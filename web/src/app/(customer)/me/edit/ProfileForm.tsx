'use client';

import { formatPhone } from '@gachibook/shared';
import { name, phone, PHONE_PLACEHOLDER } from '@gachibook/shared/member';
import { z } from 'zod';

import { useToast } from '@/components/feedback/Toast';
import { AppForm } from '@/components/form/AppForm';
import { TextField } from '@/components/form/fields';
import { apiFetch } from '@/lib/api/client';
import { useSetMember, type MyInfo } from '@/lib/member/session';

import { FormButtons } from './FormButtons';

// 화면이 새로 읽은 version이 고치던 옛 값에 붙지 않게 양식의 값으로 함께 듦 (001 FR-022)
const schema = z.object({ name, phone, version: z.number() });
type Values = z.infer<typeof schema>;

const toValues = (member: MyInfo): Values => ({
  name: member.name,
  phone: formatPhone(member.phone),
  version: member.version,
});

type ProfileFormProps = {
  member: MyInfo;
  onSaved: () => void;
  /** 창 안에 둘 때만 넘긴다 */
  onClose?: () => void;
};

/** 이름과 연락처 수정 (004 FR-003) */
export function ProfileForm({ member, onSaved, onClose }: ProfileFormProps) {
  const toast = useToast();
  const setMember = useSetMember();
  return (
    <AppForm
      inDialog={onClose !== undefined}
      schema={schema}
      defaultValues={toValues(member)}
      onSubmit={async (values) => {
        setMember(await apiFetch<MyInfo>('/api/me', { method: 'PUT', json: values }));
        toast.success('내 정보를 저장했어요.');
        onSaved();
      }}
      onReload={async () => {
        const latest = await apiFetch<MyInfo>('/api/me');
        setMember(latest);
        return toValues(latest);
      }}
    >
      <TextField name="name" label="이름" autoComplete="name" required />
      <TextField name="phone" label="연락처" type="tel" format="phone" autoComplete="tel" placeholder={PHONE_PLACEHOLDER} required />
      <FormButtons onClose={onClose}>저장</FormButtons>
    </AppForm>
  );
}

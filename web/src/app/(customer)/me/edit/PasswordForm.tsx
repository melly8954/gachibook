'use client';

import {
  newPassword,
  PASSWORD_HINT,
  PASSWORD_MISMATCH,
  passwordConfirm,
  withRetryTime,
} from '@gachibook/shared/member';
import { z } from 'zod';

import { useToast } from '@/components/feedback/Toast';
import { AppForm } from '@/components/form/AppForm';
import { TextField } from '@/components/form/fields';
import { apiFetch } from '@/lib/api/client';
import { useSetMember, type MyInfo } from '@/lib/member/session';

import { FormButtons } from './FormButtons';

const schema = z
  .object({
    currentPassword: z.string().min(1, '현재 비밀번호를 입력해 주세요.'),
    newPassword,
    newPasswordConfirm: passwordConfirm,
  })
  .refine((values) => values.newPassword === values.newPasswordConfirm, {
    path: ['newPasswordConfirm'],
    message: PASSWORD_MISMATCH,
  });

type PasswordFormProps = {
  onSaved: () => void;
  /** 창 안에 둘 때만 넘긴다 */
  onClose?: () => void;
};

/** 비밀번호 변경. 지금 쓰는 기기만 로그인을 유지한다 (004 FR-003) */
export function PasswordForm({ onSaved, onClose }: PasswordFormProps) {
  const toast = useToast();
  const setMember = useSetMember();
  return (
    <AppForm
      inDialog={onClose !== undefined}
      schema={schema}
      defaultValues={{ currentPassword: '', newPassword: '', newPasswordConfirm: '' }}
      onSubmit={async (values) => {
        const json = { currentPassword: values.currentPassword, newPassword: values.newPassword };
        try {
          setMember(await apiFetch<MyInfo>('/api/me/password', { method: 'PUT', json }));
        } catch (error) {
          throw withRetryTime(error);
        }
        toast.success('비밀번호를 바꾸고 다른 기기에서 로그아웃했어요.');
        onSaved();
      }}
    >
      <TextField
        name="currentPassword"
        label="현재 비밀번호"
        type="password"
        autoComplete="current-password"
        required
      />
      <TextField
        name="newPassword"
        label="새 비밀번호"
        type="password"
        autoComplete="new-password"
        required
        hint={PASSWORD_HINT}
      />
      <TextField
        name="newPasswordConfirm"
        label="새 비밀번호 확인"
        type="password"
        autoComplete="new-password"
        required
      />
      <FormButtons onClose={onClose}>비밀번호 바꾸기</FormButtons>
    </AppForm>
  );
}

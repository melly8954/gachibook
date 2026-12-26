'use client';

import { asFieldError } from '@gachibook/shared';
import { z } from 'zod';

import { Facts, LongText } from '@/components/admin/Panel';
import { StatusBadge } from '@/components/display/StatusBadge';
import { useToast } from '@/components/feedback/Toast';
import { AppForm } from '@/components/form/AppForm';
import { TextField } from '@/components/form/fields';
import { SubmitButton } from '@/components/form/SubmitButton';
import { apiFetch } from '@/lib/api/client';
import { activityName } from '@/lib/host/schema';

import type { HostProfile } from './page';

const schema = z.object({ activityName });

type NameChangeFormProps = { profile: HostProfile; onRequested: (profile: HostProfile) => void };

/** 활동명 변경 요청과 심사 상태 (005 FR-006) */
export function NameChangeForm({ profile, onRequested }: NameChangeFormProps) {
  const toast = useToast();
  const request = profile.nameRequest;
  const pending = request?.status === 'PENDING';
  return (
    <>
      <Facts
        items={[
          ['지금 활동명', <LongText key="name">{profile.activityName}</LongText>],
          ...(request
            ? [
                [
                  '요청한 활동명',
                  <span key="request" className="flex flex-wrap items-center gap-2">
                    <LongText>{request.activityName}</LongText>
                    <StatusBadge tone={pending ? 'yellow' : 'gray'} label={pending ? '변경 심사 중' : '반려'} />
                  </span>,
                ] as [string, React.ReactNode],
              ]
            : []),
          ...(request?.rejectReason
            ? [['반려 사유', <LongText key="reason">{request.rejectReason}</LongText>] as [string, React.ReactNode]]
            : []),
        ]}
      />
      <AppForm
        schema={schema}
        defaultValues={{ activityName: '' }}
        className="flex max-w-[560px] flex-col gap-5"
        onSubmit={async (values) => {
          try {
            onRequested(
              await apiFetch<HostProfile>('/api/host/activity-name-request', { method: 'PUT', json: values }),
            );
          } catch (error) {
            throw asFieldError(error, 'HOST_NAME_TAKEN', 'activityName');
          }
          toast.success('활동명 변경을 요청했어요.');
          return { activityName: '' };
        }}
      >
        <TextField
          name="activityName"
          label="새 활동명"
          required
          hint={
            pending
              ? '다시 요청하면 심사 중인 활동명이 새 활동명으로 바뀌어요.'
              : '운영자가 승인하면 바뀌어요. 그 전에는 지금 활동명이 보여요.'
          }
          action={<SubmitButton variant="secondary">변경 요청</SubmitButton>}
        />
      </AppForm>
    </>
  );
}

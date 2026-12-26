'use client';

import type { components } from '@gachibook/api-types';
import { asFieldError, errorKind } from '@gachibook/shared';
import { useQueryClient } from '@tanstack/react-query';
import { z } from 'zod';

import { useToast } from '@/components/feedback/Toast';
import { AppForm, NOT_SAVED } from '@/components/form/AppForm';
import { TextField } from '@/components/form/fields';
import { SubmitButton } from '@/components/form/SubmitButton';
import { HostInfoFields } from '@/components/host/HostInfoFields';
import { BottomAction } from '@/components/member/BottomAction';
import { apiFetch } from '@/lib/api/client';
import { activityName, checkBusiness, hostInfoShape, toHostInfoForm, toHostInfoValues } from '@/lib/host/schema';

export type HostApplication = components['schemas']['HostApplicationView'];

export const APPLICATION_API = '/api/me/host-application';

const schema = z.object({ ...hostInfoShape, activityName }).superRefine(checkBusiness);

type HostApplicationFormProps = {
  /** 다시 신청할 때 채워 둘 이전 내용 */
  content: HostApplication['content'];
  submitLabel: string;
};

/** 입점 신청 양식 (005 FR-001) */
export function HostApplicationForm({ content, submitLabel }: HostApplicationFormProps) {
  const toast = useToast();
  const queryClient = useQueryClient();
  return (
    <AppForm
      schema={schema}
      defaultValues={{ ...toHostInfoValues(content), activityName: content?.activityName ?? '' }}
      onSubmit={async (values) => {
        try {
          const applied = await apiFetch<HostApplication>(APPLICATION_API, {
            method: 'POST',
            json: { ...toHostInfoForm(values), activityName: values.activityName },
          });
          queryClient.setQueryData([APPLICATION_API], applied);
          toast.success('입점을 신청했어요.');
        } catch (error) {
          // 다른 창에서 이미 신청했거나 승인됨. 상태를 다시 읽어 그 모습으로 바꿈 (005 screens 2장)
          if (errorKind(error) === 'alreadyProcessed') {
            toast.error('이미 처리된 신청이 있어 지금 상태를 다시 불러왔어요.');
            await queryClient.invalidateQueries({ queryKey: [APPLICATION_API] });
            return NOT_SAVED;
          }
          throw asFieldError(error, 'HOST_NAME_TAKEN', 'activityName');
        }
      }}
    >
      <HostInfoFields>
        <TextField name="activityName" label="활동명" required hint="손님에게 보이는 이름이에요." />
      </HostInfoFields>
      <BottomAction>
        <SubmitButton>{submitLabel}</SubmitButton>
      </BottomAction>
    </AppForm>
  );
}

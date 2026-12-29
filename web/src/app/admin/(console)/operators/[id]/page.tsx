'use client';

import type { components } from '@gachibook/api-types';
import { formatAdminDateTime, STATUS_LABELS, type ApiClientError } from '@gachibook/shared';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { useParams } from 'next/navigation';
import { useState } from 'react';
import type { z } from 'zod';

import { ActiveBadge, OtpBadge } from '@/components/admin/OperatorBadges';
import { operatorSchema, RolesField } from '@/components/admin/OperatorFields';
import { Facts, Panel } from '@/components/admin/Panel';
import { TempPasswordDialog, type TempPassword } from '@/components/admin/TempPasswordDialog';
import { ConfirmDialog } from '@/components/feedback/ConfirmDialog';
import { ConflictNotice, isConflict } from '@/components/feedback/ConflictNotice';
import { useToast } from '@/components/feedback/Toast';
import { AppForm } from '@/components/form/AppForm';
import { TextField } from '@/components/form/fields';
import { SaveBar } from '@/components/form/SaveBar';
import { SubmitButton } from '@/components/form/SubmitButton';
import { PageHeader } from '@/components/layout/PageHeader';
import { QueryView } from '@/components/list/QueryView';
import { Button } from '@/components/ui/Button';
import { operatorRoles } from '@/lib/admin/roles';
import { LOGIN_QUERY_KEY } from '@/lib/api/ApiProvider';
import { apiFetch } from '@/lib/api/client';
import { useActionError } from '@/lib/api/useActionError';

type OperatorDetail = components['schemas']['OperatorDetail'];
type Values = z.infer<typeof operatorSchema>;

type Action = {
  key: 'password-reset' | 'otp-reset' | 'deactivate' | 'activate';
  name: string;
  /** 처리의 결과. 확인 창에도 보인다 */
  result: string;
  button: string;
  done: string;
};

const PASSWORD_RESET: Action = {
  key: 'password-reset',
  name: '비밀번호 초기화',
  result: '로그인이 바로 끝나고, 새로 만든 임시 비밀번호로만 로그인할 수 있습니다. 임시 비밀번호는 24시간 동안 쓸 수 있습니다.',
  button: '초기화',
  done: '비밀번호를 초기화했습니다.',
};
const INACTIVE_PASSWORD_RESET: Action = {
  ...PASSWORD_RESET,
  result: '새 임시 비밀번호를 만듭니다. 계정을 재활성화해야 로그인할 수 있으며, 임시 비밀번호는 24시간 동안 쓸 수 있습니다.',
};
const OTP_RESET: Action = {
  key: 'otp-reset',
  name: 'OTP 등록 초기화',
  result: '로그인이 바로 끝나고, 다음 로그인 때 인증 앱을 다시 등록해야 합니다.',
  button: '초기화',
  done: 'OTP 등록을 초기화했습니다.',
};
const DEACTIVATE: Action = {
  key: 'deactivate',
  name: '계정 비활성화',
  result: '로그인이 바로 끝나고, 재활성화할 때까지 로그인할 수 없습니다.',
  button: '비활성화',
  done: '계정을 비활성화했습니다.',
};
const ACTIVATE: Action = {
  key: 'activate',
  name: '계정 재활성화',
  result: '다시 로그인할 수 있습니다.',
  button: '재활성화',
  done: '계정을 재활성화했습니다.',
};

const STATUS_NAMES: Record<string, string> = { ...STATUS_LABELS.operator, ...STATUS_LABELS.operatorOtp };

const toValues = ({ name, roles }: OperatorDetail): Values => ({ name, roles: operatorRoles(roles) });
const sameValues = (a: OperatorDetail, b: OperatorDetail) =>
  JSON.stringify(toValues(a)) === JSON.stringify(toValues(b));

/** A-24 운영자 계정 상세·수정 (002 FR-002, FR-004~FR-006) */
export default function Page() {
  const { id } = useParams<{ id: string }>();
  const api = `/api/admin/operators/${encodeURIComponent(id)}`;
  const query = useQuery({ queryKey: [api], queryFn: () => apiFetch<OperatorDetail>(api) });
  const reload = async () => (await query.refetch({ throwOnError: true })).data as OperatorDetail;
  return (
    <QueryView query={query} fresh>
      {(detail) => <Operator key={api} api={api} detail={detail} reload={reload} />}
    </QueryView>
  );
}

type OperatorProps = { api: string; detail: OperatorDetail; reload: () => Promise<OperatorDetail> };

function Operator({ api, detail, reload }: OperatorProps) {
  const toast = useToast();
  const queryClient = useQueryClient();
  const showActionError = useActionError();
  // 양식에 채운 내용의 원본. 저장할 때 이 버전을 보내 그 사이의 수정을 알아챔 (001 FR-022)
  const [base, setBase] = useState(detail);
  const [asking, setAsking] = useState<Action | null>(null);
  const [pending, setPending] = useState<Action['key'] | 'reload' | null>(null);
  const [conflict, setConflict] = useState<ApiClientError | null>(null);
  const [issued, setIssued] = useState<TempPassword | null>(null);

  // 초기화나 비활성화로 버전만 올랐으면 고치던 내용을 이어서 저장할 수 있게 함.
  // 다른 사용자가 이름이나 역할을 바꿨으면 그대로 두어 저장할 때 409로 알게 함
  const keepUp = (latest: OperatorDetail) =>
    setBase((current) => (sameValues(current, latest) ? latest : current));

  const save = async (values: Values) => {
    const saved = await apiFetch<OperatorDetail>(api, { method: 'PUT', json: { ...values, version: base.version } });
    queryClient.setQueryData([api], saved);
    setBase(saved);
    if (saved.self) {
      // 상단 바의 이름을 바꾼 이름으로 맞춤
      void queryClient.invalidateQueries({ queryKey: LOGIN_QUERY_KEY });
    }
    toast.success('계정을 저장했습니다.');
    return toValues(saved);
  };

  const reloadForm = async () => {
    const latest = await reload();
    setBase(latest);
    return toValues(latest);
  };

  const attempt = async (key: NonNullable<typeof pending>, work: () => Promise<void>) => {
    setPending(key);
    try {
      await work();
      setConflict(null);
    } catch (error) {
      if (isConflict(error)) {
        setConflict(error);
      } else {
        showActionError(error);
      }
    } finally {
      setPending(null);
      setAsking(null);
    }
  };

  const run = (action: Action) =>
    attempt(action.key, async () => {
      const result = await apiFetch<OperatorDetail | TempPassword>(`${api}/${action.key}`, { method: 'POST' });
      if ('tempPassword' in result) {
        // 다시 볼 수 없는 값이므로 상세를 새로 읽는 데 실패해도 보이게 먼저 띄움
        setIssued(result);
        keepUp(await reload());
      } else {
        queryClient.setQueryData([api], result);
        keepUp(result);
      }
      toast.success(action.done);
    });

  const { self, active, otpEnrolled, tempPasswordExpiresAt, lastLoginAt, createdAt } = detail;
  const actions: { action: Action; unavailable?: boolean }[] = [
    { action: active ? PASSWORD_RESET : INACTIVE_PASSWORD_RESET },
    { action: OTP_RESET, unavailable: !otpEnrolled },
    { action: active ? DEACTIVATE : ACTIVATE },
  ];

  return (
    <>
      <PageHeader title={detail.name} crumb="시스템" back={{ href: '/admin/operators', label: '운영자 계정' }} />
      <div className="flex flex-col gap-5">
        <Panel title="계정">
          <Facts
            items={[
              ['이메일', detail.email],
              ['상태', <ActiveBadge key="active" active={active} />],
              ['2단계 인증', <OtpBadge key="otp" enrolled={otpEnrolled} />],
              ...(tempPasswordExpiresAt
                ? [['임시 비밀번호 사용 기한', formatAdminDateTime(tempPasswordExpiresAt)] as [string, string]]
                : []),
              ['마지막 로그인', lastLoginAt ? formatAdminDateTime(lastLoginAt) : '-'],
              ['만든 날', formatAdminDateTime(createdAt).split(' ')[0]],
            ]}
          />
          <AppForm
            schema={operatorSchema}
            defaultValues={toValues(detail)}
            onSubmit={save}
            onReload={reloadForm}
            className="flex max-w-[480px] flex-col gap-5 border-t border-divider pt-5"
          >
            <TextField name="name" label="이름" required />
            <RolesField disabledReason={self ? '본인의 역할은 바꿀 수 없습니다.' : undefined} />
            <SaveBar>
              <SubmitButton>저장</SubmitButton>
            </SaveBar>
          </AppForm>
        </Panel>
        <Panel title="보안 조치">
          {self && (
            <p className="text-text-muted">본인 계정에는 쓸 수 없습니다. 비밀번호는 내 계정에서 바꾸십시오.</p>
          )}
          {conflict && (
            <ConflictNotice
              error={conflict}
              statusLabel={(status) => STATUS_NAMES[status] ?? status}
              loading={pending === 'reload'}
              onReload={() => void attempt('reload', async () => keepUp(await reload()))}
            />
          )}
          <ul className="divide-y divide-divider">
            {actions.map(({ action, unavailable }) => (
              <li key={action.key} className="flex items-center justify-between gap-4 py-3">
                <div>
                  <p>{action.name}</p>
                  <p className="text-admin-caption text-text-muted">
                    {unavailable ? '등록한 인증 앱이 없습니다.' : action.result}
                  </p>
                </div>
                <Button
                  aria-label={action.name}
                  disabled={self || unavailable || pending !== null}
                  loading={pending === action.key && !asking}
                  // 001 FR-010: 재활성화 말고는 실행 전에 확인 창을 띄움
                  onClick={() => (action === ACTIVATE ? void run(action) : setAsking(action))}
                >
                  {action.button}
                </Button>
              </li>
            ))}
          </ul>
        </Panel>
      </div>
      <ConfirmDialog
        open={asking !== null}
        title={asking?.name ?? ''}
        confirmLabel={asking?.name ?? ''}
        pending={pending !== null}
        onConfirm={() => asking && void run(asking)}
        onClose={() => setAsking(null)}
      >
        <p className="font-bold text-text">
          {detail.name} ({detail.email})
        </p>
        <p>{asking?.result}</p>
      </ConfirmDialog>
      <TempPasswordDialog issued={issued} onClose={() => setIssued(null)} />
    </>
  );
}

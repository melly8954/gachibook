'use client';

import type { components } from '@gachibook/api-types';
import { asFieldError, formatAdminDateTime, STATUS_LABELS } from '@gachibook/shared';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { Plus } from 'lucide-react';
import { useId } from 'react';
import { useFormContext, useWatch } from 'react-hook-form';
import { z } from 'zod';

import { homeStatusTone } from '@/components/display/homeStatusTone';
import { StatusBadge } from '@/components/display/StatusBadge';
import { ConflictNotice } from '@/components/feedback/ConflictNotice';
import { useToast } from '@/components/feedback/Toast';
import { AppForm } from '@/components/form/AppForm';
import { FieldError } from '@/components/form/fields';
import { LeaveScope } from '@/components/form/LeaveScope';
import { SubmitButton } from '@/components/form/SubmitButton';
import { periodSchema, toPeriodRequest, toPeriodValues } from '@/components/home/adminHome';
import { PeriodFields } from '@/components/home/PeriodFields';
import { searchPrograms } from '@/components/home/searchPrograms';
import { PickedTarget, TargetSearch, type Target } from '@/components/home/TargetSearch';
import { PageHeader } from '@/components/layout/PageHeader';
import { EmptyState } from '@/components/list/EmptyState';
import { QueryView } from '@/components/list/QueryView';
import { ReorderableTable } from '@/components/list/ReorderableTable';
import { RowActions } from '@/components/list/RowActions';
import { Button } from '@/components/ui/Button';
import { apiFetch } from '@/lib/api/client';
import { NEW_ROW, useInlineEdit } from '@/lib/list/useInlineEdit';

type Recommendation = components['schemas']['Recommendation'];
type RecommendationList = components['schemas']['RecommendationList'];

const API = '/api/admin/recommended-programs';

const createSchema = z.object({
  // 서버의 칸 이름에 맞춰 오류를 그 칸에 보임
  programId: z.custom<Target | null>().refine((program): boolean => program !== null, '프로그램을 고르십시오.'),
  ...periodSchema,
});
type CreateValues = z.infer<typeof createSchema>;
const updateSchema = z.object(periodSchema);
type UpdateValues = z.infer<typeof updateSchema>;

/** A-17 추천 프로그램 관리 (010 FR-002) */
export default function Page() {
  return (
    <LeaveScope>
      <RecommendationManager />
    </LeaveScope>
  );
}

function RecommendationManager() {
  const toast = useToast();
  const queryClient = useQueryClient();
  const query = useQuery({ queryKey: [API], queryFn: () => apiFetch<RecommendationList>(API) });
  // 한 줄이 바뀌면 다른 줄이 홈에 보이는지도 바뀌므로 늘 전체를 받음 (010 home-api 3장)
  const reload = async () => (await query.refetch({ throwOnError: true })).data as RecommendationList;
  const inline = useInlineEdit(reload);
  const setList = (list: RecommendationList) => queryClient.setQueryData([API], list);

  const create = async ({ programId: program, ...period }: CreateValues) => {
    try {
      await apiFetch(API, { method: 'POST', json: { programId: program?.id, ...toPeriodRequest(period) } });
    } catch (error) {
      throw asFieldError(error, 'RECOMMENDATION_DUPLICATED', 'programId');
    }
    toast.success('추천 프로그램에 추가했습니다.');
    inline.close();
    // 추가는 끝났으므로, 다시 받지 못한 것은 목록이 스스로 알림
    await reload().catch(() => undefined);
  };

  const update = async (values: UpdateValues, { id, version }: Recommendation) => {
    const json = { ...toPeriodRequest(values), version };
    setList(await apiFetch<RecommendationList>(`${API}/${id}`, { method: 'PUT', json }));
    toast.success('노출 기간을 저장했습니다.');
    inline.close();
  };

  const reloadItem = async (item: Recommendation) => {
    const latest = (await reload()).items.find(({ id }) => id === item.id);
    if (!latest) {
      toast.error('고치던 프로그램이 추천에서 빠졌습니다.');
      inline.close();
    }
    return toPeriodValues(latest ?? item);
  };

  const remove = ({ id, version }: Recommendation) =>
    inline.run(async () => {
      await apiFetch(`${API}/${id}?version=${version}`, { method: 'DELETE' });
      toast.success('추천에서 뺐습니다.');
      await reload().catch(() => undefined);
    });

  const reorder = (items: Recommendation[]) =>
    inline.run(async () => {
      const json = { items: items.map(({ id, version }) => ({ id, version })) };
      setList(await apiFetch<RecommendationList>(`${API}/order`, { method: 'PUT', json }));
      toast.success('순서를 저장했습니다.');
    });

  const buttons = (
    <div className="flex gap-1.5">
      <SubmitButton>저장</SubmitButton>
      <Button onClick={inline.close}>취소</Button>
    </div>
  );
  const editor = (item?: Recommendation) =>
    item ? (
      <AppForm
        schema={updateSchema}
        defaultValues={toPeriodValues(item)}
        onSubmit={(values) => update(values, item)}
        onReload={() => reloadItem(item)}
      >
        <p className="font-bold wrap-anywhere">{item.program.title}</p>
        <PeriodFields />
        {buttons}
      </AppForm>
    ) : (
      <AppForm schema={createSchema} defaultValues={{ programId: null, startsAt: '', endsAt: '' }} onSubmit={create}>
        <ProgramField />
        <PeriodFields />
        {buttons}
      </AppForm>
    );

  const addButton = (
    <Button variant="primary" disabled={!query.data || inline.busy} onClick={() => inline.edit(NEW_ROW)}>
      <Plus aria-hidden className="size-5" />
      프로그램 추가
    </Button>
  );

  return (
    <>
      <PageHeader title="추천 프로그램" crumb="CMS" actions={addButton} />
      {/* 전에 받아 둔 목록의 version으로 고치면 충돌하므로 새로 받은 뒤에 보임 */}
      <QueryView query={query} fresh>
        {({ items }) => {
          const editingItem = items.find(({ id }) => id === inline.editing);
          return (
            <div className="flex flex-col gap-3">
              <p className="text-admin-caption text-text-muted">
                노출 기간 안이고 예약 가능한 일정이 있는 공개 프로그램만 보입니다. 홈에는 보이는 것 중 앞의 6개가 나옵니다. 넓은
                화면의 웹에는 앞의 4개만 나옵니다.
              </p>
              {inline.conflict && (
                <ConflictNotice error={inline.conflict} loading={inline.pending} onReload={inline.reloadConflict} />
              )}
              <div className="overflow-hidden rounded-admin-card border border-divider bg-card">
                {items.length === 0 && inline.editing === null ? (
                  <EmptyState message="추천한 프로그램이 없습니다." action={addButton} />
                ) : (
                  <ReorderableTable
                    caption="추천 프로그램"
                    rows={items}
                    rowKey={({ id }) => id}
                    rowName={({ program }) => program.title}
                    locked={inline.busy}
                    onReorder={reorder}
                    editingKey={editingItem?.id}
                    editor={editingItem ? editor(editingItem) : inline.editing === NEW_ROW && editor()}
                    columns={[
                      { key: 'program', header: '프로그램', text: ({ program }) => program.title },
                      { key: 'host', header: '호스트', text: ({ program }) => program.hostActivityName ?? '-' },
                      {
                        key: 'period',
                        header: '노출 기간',
                        // 한 줄로 두면 최소 폭(1280px)에서 관리 버튼이 잘림
                        render: ({ startsAt, endsAt }) => (
                          <>
                            <span className="block">{`${formatAdminDateTime(startsAt)} ~`}</span>
                            <span className="block">{formatAdminDateTime(endsAt)}</span>
                          </>
                        ),
                      },
                      {
                        key: 'status',
                        header: '홈에 보이는지',
                        render: ({ status }) => (
                          <StatusBadge tone={homeStatusTone(status)} label={STATUS_LABELS.recommendation[status]} />
                        ),
                      },
                      {
                        key: 'actions',
                        header: '관리',
                        render: (item) => (
                          <RowActions
                            id={item.id}
                            disabled={inline.busy}
                            deleteLabel="빼기"
                            onEdit={() => inline.edit(item.id)}
                            onDelete={() => void remove(item)}
                          />
                        ),
                      },
                    ]}
                  />
                )}
              </div>
            </div>
          );
        }}
      </QueryView>
    </>
  );
}

function ProgramField() {
  const { setValue, getFieldState, formState } = useFormContext<CreateValues>();
  const program = useWatch<CreateValues, 'programId'>({ name: 'programId' });
  const errorId = useId();
  const error = getFieldState('programId', formState).error?.message;
  const pick = (picked: Target | null) =>
    setValue('programId', picked, { shouldDirty: true, shouldValidate: picked !== null });
  return (
    <div className="flex flex-col gap-1.5">
      <p aria-hidden className="font-bold">
        프로그램<span className="ml-1 text-primary">*</span>
      </p>
      {program ? (
        <PickedTarget target={program} onReset={() => pick(null)} />
      ) : (
        <TargetSearch
          label="프로그램"
          name="programId"
          errorId={error && errorId}
          search={searchPrograms}
          onPick={pick}
        />
      )}
      {error && <FieldError id={errorId}>{error}</FieldError>}
    </div>
  );
}

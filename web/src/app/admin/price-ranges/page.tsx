'use client';

import type { components } from '@gachibook/api-types';
import { formatMoney, formatPriceRange } from '@gachibook/shared';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { Plus, TriangleAlert } from 'lucide-react';
import { z } from 'zod';

import { ConflictNotice } from '@/components/feedback/ConflictNotice';
import { useToast } from '@/components/feedback/Toast';
import { AppForm } from '@/components/form/AppForm';
import { TextField } from '@/components/form/fields';
import { LeaveScope } from '@/components/form/LeaveScope';
import { SubmitButton } from '@/components/form/SubmitButton';
import { PageHeader } from '@/components/layout/PageHeader';
import { EmptyState } from '@/components/list/EmptyState';
import { QueryView } from '@/components/list/QueryView';
import { ReorderableTable } from '@/components/list/ReorderableTable';
import { RowActions } from '@/components/list/RowActions';
import { Button } from '@/components/ui/Button';
import { apiFetch } from '@/lib/api/client';
import { asFieldError } from '@/lib/form/asFieldError';
import { NEW_ROW, useInlineEdit } from '@/lib/list/useInlineEdit';

type PriceRange = components['schemas']['AdminPriceRange'];
type PriceRangeList = components['schemas']['AdminPriceRangeList'];
type Gap = PriceRangeList['gaps'][number];

const API = '/api/admin/price-ranges';
// 서버의 금액은 32비트 정수
const MAX_AMOUNT = 2_147_483_647;

const isNumber = (text: string) => /^\d[\d,]*$/.test(text);
const toNumber = (text: string) => Number(text.replaceAll(',', ''));
const amount = z
  .string()
  .trim()
  .refine((text) => text === '' || isNumber(text), '숫자로 입력하십시오.')
  .refine((text) => !isNumber(text) || toNumber(text) <= MAX_AMOUNT, `${formatMoney(MAX_AMOUNT)}까지 입력할 수 있습니다.`);
const schema = z
  .object({ lowerBound: amount.refine((text) => text !== '', '하한을 입력하십시오.'), upperBound: amount })
  .refine(({ lowerBound, upperBound }) => upperBound === '' || toNumber(upperBound) > toNumber(lowerBound), {
    path: ['upperBound'],
    message: '상한은 하한보다 커야 합니다.',
  });
type Values = z.infer<typeof schema>;

const toValues = ({ lowerBound, upperBound }: PriceRange): Values => ({
  lowerBound: lowerBound.toLocaleString('ko-KR'),
  upperBound: upperBound?.toLocaleString('ko-KR') ?? '',
});
const labelOf = ({ lowerBound, upperBound }: PriceRange) => formatPriceRange(lowerBound, upperBound);
const gapText = ({ from, to }: Gap) => `${formatMoney(from)} 이상${to === null ? '' : ` ${formatMoney(to)} 미만`}`;

/** A-25 가격 구간 관리 (003 FR-003) */
export default function Page() {
  return (
    <LeaveScope>
      <PriceRangeManager />
    </LeaveScope>
  );
}

function PriceRangeManager() {
  const toast = useToast();
  const queryClient = useQueryClient();
  const query = useQuery({ queryKey: [API], queryFn: () => apiFetch<PriceRangeList>(API) });
  const reload = async () => (await query.refetch({ throwOnError: true })).data as PriceRangeList;
  const inline = useInlineEdit(reload);

  // 바꾼 뒤의 빈틈을 바로 보이도록 서버가 늘 전체 목록을 돌려줌
  const change = async (method: 'POST' | 'PUT' | 'DELETE', path: string, json?: unknown) =>
    queryClient.setQueryData([API], await apiFetch<PriceRangeList>(API + path, { method, json }));

  const save = async (values: Values, item?: PriceRange) => {
    const json = {
      lowerBound: toNumber(values.lowerBound),
      upperBound: values.upperBound === '' ? null : toNumber(values.upperBound),
    };
    try {
      if (item) {
        await change('PUT', `/${item.id}`, { ...json, version: item.version });
      } else {
        await change('POST', '', json);
      }
    } catch (error) {
      // 하한과 상한 중 하나의 잘못이 아니라서 칸이 아닌 행에 보임
      throw asFieldError(error, 'PRICE_RANGE_OVERLAPPED', 'range');
    }
    toast.success('가격 구간을 저장했습니다.');
    inline.close();
  };

  const reloadItem = async (item: PriceRange) => {
    const latest = (await reload()).items.find(({ id }) => id === item.id);
    if (!latest) {
      toast.error('고치던 가격 구간이 삭제되었습니다.');
      inline.close();
    }
    return toValues(latest ?? item);
  };

  const remove = ({ id, version }: PriceRange) =>
    inline.run(async () => {
      await change('DELETE', `/${id}?version=${version}`);
      toast.success('가격 구간을 삭제했습니다.');
    });

  const reorder = (items: PriceRange[]) =>
    inline.run(async () => {
      await change('PUT', '/order', { items: items.map(({ id, version }) => ({ id, version })) });
      toast.success('순서를 저장했습니다.');
    });

  const form = (item?: PriceRange) => (
    <AppForm
      schema={schema}
      defaultValues={item ? toValues(item) : { lowerBound: '', upperBound: '' }}
      onSubmit={(values) => save(values, item)}
      onReload={item && (() => reloadItem(item))}
    >
      <div className="flex gap-4">
        <div className="w-60">
          <TextField name="lowerBound" label="하한" required inputMode="numeric" hint="이 금액부터" autoFocus />
        </div>
        <div className="w-60">
          <TextField name="upperBound" label="상한" inputMode="numeric" hint="이 금액 미만. 비우면 상한이 없습니다." />
        </div>
      </div>
      <div className="flex gap-1.5">
        <SubmitButton>저장</SubmitButton>
        <Button onClick={inline.close}>취소</Button>
      </div>
    </AppForm>
  );

  const addButton = (
    <Button variant="primary" disabled={!query.data || inline.busy} onClick={() => inline.edit(NEW_ROW)}>
      <Plus aria-hidden className="size-5" />
      구간 추가
    </Button>
  );

  return (
    <>
      <PageHeader title="가격 구간" crumb="CMS" actions={addButton} />
      {/* 전에 받아 둔 목록의 version으로 고치면 충돌하므로 새로 받은 뒤에 보임 */}
      <QueryView query={query} fresh>
        {({ items, gaps }) => {
          const editingItem = items.find(({ id }) => id === inline.editing);
          return (
            <div className="flex flex-col gap-3">
              {inline.conflict && (
                <ConflictNotice error={inline.conflict} loading={inline.pending} onReload={inline.reloadConflict} />
              )}
              {items.length > 0 && gaps.length > 0 && <GapNotice gaps={gaps} />}
              <div className="overflow-hidden rounded-admin-card border border-divider bg-card">
                {items.length === 0 && inline.editing === null ? (
                  <EmptyState message="등록한 가격 구간이 없습니다." action={addButton} />
                ) : (
                  <ReorderableTable
                    caption="가격 구간"
                    rows={items}
                    rowKey={({ id }) => id}
                    rowName={labelOf}
                    locked={inline.busy}
                    onReorder={reorder}
                    editingKey={editingItem?.id}
                    editor={editingItem ? form(editingItem) : inline.editing === NEW_ROW && form()}
                    columns={[
                      {
                        key: 'label',
                        header: '표시 문구',
                        render: (item) => <span data-testid="row-name">{labelOf(item)}</span>,
                      },
                      {
                        key: 'lower',
                        header: '하한 (이상)',
                        align: 'right',
                        render: ({ lowerBound }) => formatMoney(lowerBound),
                      },
                      {
                        key: 'upper',
                        header: '상한 (미만)',
                        align: 'right',
                        render: ({ upperBound }) => (upperBound === null ? '-' : formatMoney(upperBound)),
                      },
                      {
                        key: 'actions',
                        header: '관리',
                        render: (item) => (
                          <RowActions
                            id={item.id}
                            disabled={inline.busy}
                            onEdit={() => inline.edit(item.id)}
                            onDelete={() => void remove(item)}
                          />
                        ),
                      },
                    ]}
                  />
                )}
              </div>
              <p className="text-admin-caption text-text-muted">
                손님 검색의 가격대 조건에 이 순서대로 보입니다. 구간은 하한 이상 상한 미만입니다.
              </p>
            </div>
          );
        }}
      </QueryView>
    </>
  );
}

// 003 FR-003: 빈틈은 막지 않고 알리기만 함
function GapNotice({ gaps }: { gaps: Gap[] }) {
  return (
    <div role="status" className="flex items-start gap-2 rounded-admin-card border border-warning bg-card px-4 py-3">
      <TriangleAlert aria-hidden className="size-5 shrink-0 text-warning" />
      <div>
        <p className="font-bold text-warning">어느 구간에도 들지 않는 금액이 있습니다.</p>
        <ul>
          {gaps.map((gap) => (
            <li key={gap.from}>{gapText(gap)}</li>
          ))}
        </ul>
      </div>
    </div>
  );
}

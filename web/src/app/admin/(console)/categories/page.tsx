'use client';

import type { components } from '@gachibook/api-types';
import { asFieldError } from '@gachibook/shared';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { Plus } from 'lucide-react';
import { useId } from 'react';
import { z } from 'zod';

import { CATEGORY_ICONS, CategoryIcon, categoryBackground } from '@/components/category/CategoryIcon';
import { CategoryIconField } from '@/components/category/CategoryIconField';
import { ConflictNotice } from '@/components/feedback/ConflictNotice';
import { useToast } from '@/components/feedback/Toast';
import { AppForm } from '@/components/form/AppForm';
import { TextField } from '@/components/form/fields';
import { LeaveScope } from '@/components/form/LeaveScope';
import { SubmitButton } from '@/components/form/SubmitButton';
import { Switch } from '@/components/form/Switch';
import { PageHeader } from '@/components/layout/PageHeader';
import { EmptyState } from '@/components/list/EmptyState';
import { QueryView } from '@/components/list/QueryView';
import { ReorderableTable } from '@/components/list/ReorderableTable';
import { RowActions } from '@/components/list/RowActions';
import { Button } from '@/components/ui/Button';
import { apiFetch } from '@/lib/api/client';
import { NEW_ROW, useInlineEdit } from '@/lib/list/useInlineEdit';

type Category = components['schemas']['AdminCategory'];
type CategoryList = components['schemas']['AdminCategoryList'];

const API = '/api/admin/categories';
const NAME_MAX_LENGTH = 20;

const schema = z.object({
  name: z
    .string()
    .trim()
    .min(1, '이름을 입력하십시오.')
    .max(NAME_MAX_LENGTH, `이름은 ${NAME_MAX_LENGTH}자까지 쓸 수 있습니다.`),
  icon: z.string().refine((icon) => CATEGORY_ICONS.some(({ name }) => name === icon), '아이콘을 고르십시오.'),
});
type Values = z.infer<typeof schema>;

const toValues = ({ name, icon }: Category): Values => ({ name, icon });

/** A-14 카테고리 관리 (003 FR-001) */
export default function Page() {
  return (
    <LeaveScope>
      <CategoryManager />
    </LeaveScope>
  );
}

function CategoryManager() {
  const toast = useToast();
  const deleteRuleId = useId();
  const queryClient = useQueryClient();
  const query = useQuery({ queryKey: [API], queryFn: () => apiFetch<CategoryList>(API) });
  const reload = async () => (await query.refetch({ throwOnError: true })).data as CategoryList;
  const inline = useInlineEdit(reload);

  const setItems = (change: (items: Category[]) => Category[]) =>
    queryClient.setQueryData<CategoryList>([API], (list) => list && { items: change(list.items) });
  const replace = (saved: Category) =>
    setItems((items) => items.map((item) => (item.id === saved.id ? saved : item)));

  const save = async (values: Values, item?: Category) => {
    try {
      if (item) {
        const json = { ...values, hidden: item.hidden, version: item.version };
        replace(await apiFetch<Category>(`${API}/${item.id}`, { method: 'PUT', json }));
      } else {
        const created = await apiFetch<Category>(API, { method: 'POST', json: values });
        setItems((items) => [...items, created]);
      }
    } catch (error) {
      throw asFieldError(error, 'CATEGORY_NAME_DUPLICATED', 'name');
    }
    toast.success('카테고리를 저장했습니다.');
    inline.close();
  };

  const reloadItem = async (item: Category) => {
    const latest = (await reload()).items.find(({ id }) => id === item.id);
    if (!latest) {
      toast.error('고치던 카테고리가 삭제되었습니다.');
      inline.close();
    }
    return toValues(latest ?? item);
  };

  const toggleHidden = ({ id, name, icon, version }: Category, hidden: boolean) =>
    inline.run(async () => {
      const json = { name, icon, hidden, version };
      replace(await apiFetch<Category>(`${API}/${id}`, { method: 'PUT', json }));
      toast.success(hidden ? '카테고리를 숨겼습니다.' : '카테고리 숨김을 풀었습니다.');
    });

  const remove = ({ id, version }: Category) =>
    inline.run(async () => {
      await apiFetch(`${API}/${id}?version=${version}`, { method: 'DELETE' });
      setItems((items) => items.filter((item) => item.id !== id));
      toast.success('카테고리를 삭제했습니다.');
    }, { CATEGORY_IN_USE: '프로그램이 쓰고 있는 카테고리라 삭제할 수 없습니다. 숨김만 할 수 있습니다.' });

  const reorder = (items: Category[]) =>
    inline.run(async () => {
      const json = { items: items.map(({ id, version }) => ({ id, version })) };
      queryClient.setQueryData([API], await apiFetch<CategoryList>(`${API}/order`, { method: 'PUT', json }));
      toast.success('순서를 저장했습니다.');
    });

  const form = (item?: Category) => (
    <AppForm
      schema={schema}
      defaultValues={item ? toValues(item) : { name: '', icon: '' }}
      onSubmit={(values) => save(values, item)}
      onReload={item && (() => reloadItem(item))}
    >
      <div className="w-60">
        <TextField name="name" label="이름" required autoFocus />
      </div>
      <CategoryIconField name="icon" label="아이콘" />
      <div className="flex gap-1.5">
        <SubmitButton>저장</SubmitButton>
        <Button onClick={inline.close}>취소</Button>
      </div>
    </AppForm>
  );

  const addButton = (
    <Button variant="primary" disabled={!query.data || inline.busy} onClick={() => inline.edit(NEW_ROW)}>
      <Plus aria-hidden className="size-5" />
      카테고리 추가
    </Button>
  );

  return (
    <>
      <PageHeader title="카테고리" crumb="CMS" actions={addButton} />
      {/* 전에 받아 둔 목록의 version으로 고치면 충돌하므로 새로 받은 뒤에 보임 */}
      <QueryView query={query} fresh>
        {({ items }) => {
          const editingItem = items.find(({ id }) => id === inline.editing);
          return (
            <div className="flex flex-col gap-3">
              {inline.conflict && (
                <ConflictNotice error={inline.conflict} loading={inline.pending} onReload={inline.reloadConflict} />
              )}
              <div className="overflow-hidden rounded-admin-card border border-divider bg-card">
                {items.length === 0 && inline.editing === null ? (
                  <EmptyState message="등록한 카테고리가 없습니다." action={addButton} />
                ) : (
                  <ReorderableTable
                    caption="카테고리"
                    rows={items}
                    rowKey={({ id }) => id}
                    rowName={({ name }) => name}
                    locked={inline.busy}
                    onReorder={reorder}
                    editingKey={editingItem?.id}
                    editor={editingItem ? form(editingItem) : inline.editing === NEW_ROW && form()}
                    columns={[
                      {
                        key: 'icon',
                        header: '아이콘',
                        render: ({ icon }, index) => (
                          <span
                            className={`flex size-9 items-center justify-center rounded-admin-control ${categoryBackground(index)}`}
                          >
                            <CategoryIcon name={icon} />
                          </span>
                        ),
                      },
                      { key: 'name', header: '이름', render: ({ name }) => <span data-testid="row-name">{name}</span> },
                      {
                        key: 'hidden',
                        header: '숨김',
                        render: (item) => (
                          <span className="flex items-center gap-2">
                            <Switch
                              checked={item.hidden}
                              label={`${item.name} 숨김`}
                              disabled={inline.busy}
                              onChange={(hidden) => void toggleHidden(item, hidden)}
                            />
                            {item.hidden && item.publicProgramCount > 0 && (
                              <span className="text-admin-caption text-warning">
                                {`공개 프로그램 ${item.publicProgramCount.toLocaleString('ko-KR')}개가 손님에게 안 보이게 됩니다.`}
                              </span>
                            )}
                          </span>
                        ),
                      },
                      {
                        key: 'programs',
                        header: '사용 프로그램',
                        align: 'right',
                        render: ({ programCount }) => `${programCount.toLocaleString('ko-KR')}개`,
                      },
                      {
                        key: 'actions',
                        header: '관리',
                        render: (item) => (
                          <RowActions
                            id={item.id}
                            disabled={inline.busy}
                            // 003 FR-001: 쓰는 프로그램이 있으면 숨김만 할 수 있음
                            deleteBlockedBy={item.programCount > 0 ? deleteRuleId : undefined}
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
                손님 화면의 카테고리 색은 표시 순서에 따라 정해집니다. 숨긴 카테고리는 손님에게 보이지 않습니다.{' '}
                <span id={deleteRuleId}>프로그램이 쓰고 있는 카테고리는 숨길 수 있지만 삭제할 수 없습니다.</span>
              </p>
            </div>
          );
        }}
      </QueryView>
    </>
  );
}

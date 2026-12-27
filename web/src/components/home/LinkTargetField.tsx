'use client';

import type { components } from '@gachibook/api-types';
import { BANNER_LINK_LABELS, NOTICE_AUDIENCE_LABELS, STATUS_LABELS } from '@gachibook/shared';
import { useQuery } from '@tanstack/react-query';
import { useId } from 'react';
import { useFormContext, useWatch } from 'react-hook-form';

import { FieldError, SelectField } from '@/components/form/fields';
import { Select } from '@/components/form/Select';
import type { PagedResult } from '@/components/list/PagedList';
import { QueryView } from '@/components/list/QueryView';
import { Skeleton } from '@/components/list/Skeleton';
import { NOTICES_API, type AdminNoticeSummary } from '@/components/notice/adminNotice';
import { apiFetch } from '@/lib/api/client';

import type { AdminBanner } from './adminHome';
import { searchPrograms } from './searchPrograms';
import { PickedTarget, TargetSearch, type Target } from './TargetSearch';

export type LinkValues = { linkType: AdminBanner['link']['type']; linkId: Target | null };

const CATEGORIES_API = '/api/admin/categories';

async function searchNotices(keyword: string): Promise<Target[]> {
  // 손님에게 보이는 공지만 연결할 수 있으므로 호스트 대상은 찾지 않음 (010 research R10)
  const search = new URLSearchParams({ audience: 'ALL', ...(keyword && { keyword }), page: '1', size: '20' });
  const { items } = await apiFetch<PagedResult<AdminNoticeSummary>>(`${NOTICES_API}?${search}`);
  return items.map(({ id, title, status }) => ({
    id,
    name: title,
    detail: status === 'PUBLISHED' ? null : STATUS_LABELS.notice[status],
    visible: status === 'PUBLISHED',
  }));
}

/** 배너가 연결할 대상 고르기 (010 A-16) */
export function LinkTargetField() {
  const { setValue, clearErrors, getFieldState, formState } = useFormContext<LinkValues>();
  const linkType = useWatch<LinkValues, 'linkType'>({ name: 'linkType' });
  const target = useWatch<LinkValues, 'linkId'>({ name: 'linkId' });
  const errorId = useId();
  const error = getFieldState('linkId', formState).error?.message;
  const pick = (picked: Target | null) =>
    setValue('linkId', picked, { shouldDirty: true, shouldValidate: picked !== null });
  const field = { errorId: error && errorId, target, onPick: pick };

  return (
    <div className="flex flex-col gap-2">
      <div className="max-w-[180px]">
        <SelectField
          name="linkType"
          label="연결 대상"
          required
          onChange={() => {
            pick(null);
            clearErrors('linkId');
          }}
        >
          {Object.entries(BANNER_LINK_LABELS).map(([value, label]) => (
            <option key={value} value={value}>
              {label}
            </option>
          ))}
        </SelectField>
      </div>
      {linkType === 'CATEGORY' && <CategorySelect {...field} />}
      {linkType === 'PROGRAM' && <SearchTarget key="program" label="프로그램" search={searchPrograms} {...field} />}
      {linkType === 'NOTICE' && (
        <SearchTarget key="notice" label="공지" search={searchNotices} {...field} />
      )}
      {error && <FieldError id={errorId}>{error}</FieldError>}
      {linkType !== 'NONE' && target && !target.visible && (
        <p role="status" className="text-admin-caption text-warning">
          지금은 손님에게 보이지 않는 대상이라 배너도 숨겨집니다.
        </p>
      )}
      {linkType === 'NOTICE' && !target && (
        <p className="text-admin-caption text-text-muted">{`대상이 "${NOTICE_AUDIENCE_LABELS.ALL}"인 공지만 연결할 수 있습니다.`}</p>
      )}
    </div>
  );
}

type TargetFieldProps = {
  errorId?: string;
  target: Target | null;
  onPick: (target: Target | null) => void;
};

function SearchTarget({
  target,
  onPick,
  ...props
}: TargetFieldProps & { label: string; search: (keyword: string) => Promise<Target[]> }) {
  return target ? (
    <PickedTarget target={target} onReset={() => onPick(null)} />
  ) : (
    <TargetSearch name="linkId" onPick={onPick} {...props} />
  );
}

function CategorySelect({ errorId, target, onPick }: TargetFieldProps) {
  const query = useQuery({
    queryKey: [CATEGORIES_API],
    queryFn: () => apiFetch<components['schemas']['AdminCategoryList']>(CATEGORIES_API),
  });
  return (
    <QueryView query={query} section loading={<Skeleton count={1} />}>
      {({ items }) => (
        <div className="max-w-[280px]">
          <Select
            name="linkId"
            aria-label="카테고리"
            aria-invalid={errorId ? true : undefined}
            aria-describedby={errorId}
            value={target?.id ?? ''}
            onChange={(event) => {
              const picked = items.find(({ id }) => id === Number(event.target.value));
              onPick(picked ? { id: picked.id, name: picked.name, visible: !picked.hidden } : null);
            }}
          >
            <option value="">{target && target.id === null ? '삭제된 대상' : '카테고리 선택'}</option>
            {items.map(({ id, name, hidden }) => (
              <option key={id} value={id}>
                {hidden ? `${name} (숨김)` : name}
              </option>
            ))}
          </Select>
        </div>
      )}
    </QueryView>
  );
}

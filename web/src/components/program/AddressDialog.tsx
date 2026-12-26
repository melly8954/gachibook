'use client';

import type { components } from '@gachibook/api-types';
import { keepPreviousData, useQuery } from '@tanstack/react-query';
import { useState } from 'react';

import { Dialog } from '@/components/feedback/Dialog';
import { controlClass } from '@/components/form/fieldStyle';
import type { PagedResult } from '@/components/list/PagedList';
import { Pagination } from '@/components/list/Pagination';
import { Button } from '@/components/ui/Button';
import { apiFetch } from '@/lib/api/client';

type AddressItem = components['schemas']['AddressItem'];

const API = '/api/host/addresses';
const QUERY_MIN_LENGTH = 2;
const QUERY_MAX_LENGTH = 80;

type AddressDialogProps = { open: boolean; onSelect: (roadAddress: string) => void; onClose: () => void };

/** 도로명주소를 검색해 고르는 창 (006 FR-001, research R7) */
export function AddressDialog({ open, onSelect, onClose }: AddressDialogProps) {
  const [term, setTerm] = useState('');
  const [search, setSearch] = useState({ query: '', page: 1 });
  const [tooShort, setTooShort] = useState(false);
  const { data, error, isFetching, isPlaceholderData, refetch } = useQuery({
    queryKey: [API, search],
    queryFn: () =>
      apiFetch<PagedResult<AddressItem>>(
        `${API}?${new URLSearchParams({ query: search.query, page: String(search.page) })}`,
      ),
    enabled: open && search.query !== '',
    placeholderData: keepPreviousData,
  });

  const submit = () => {
    const query = term.trim();
    setTooShort(query.length < QUERY_MIN_LENGTH);
    if (query.length < QUERY_MIN_LENGTH) {
      return;
    }
    if (query === search.query && search.page === 1) {
      void refetch();
    } else {
      setSearch({ query, page: 1 });
    }
  };

  return (
    <Dialog open={open} title="주소 검색" onEscape={onClose}>
      {/* 프로그램 양식 안에 뜨는 창이라 form을 겹쳐 두지 않음 */}
      <div role="search" className="mt-4 flex gap-2">
        <input
          type="text"
          aria-label="도로명, 건물 번호"
          placeholder="예: 세종대로 110"
          maxLength={QUERY_MAX_LENGTH}
          value={term}
          onChange={(event) => setTerm(event.target.value)}
          onKeyDown={(event) => {
            // 한글을 조합하는 중의 엔터는 글자를 확정하는 키
            if (event.key === 'Enter' && !event.nativeEvent.isComposing) {
              event.preventDefault();
              submit();
            }
          }}
          className={`min-w-0 ${controlClass(true)}`}
        />
        <Button variant="primary" loading={isFetching} onClick={submit}>
          검색
        </Button>
      </div>
      <div aria-live="polite" className="mt-3 min-h-10">
        {tooShort ? (
          <p className="text-error">검색어를 {QUERY_MIN_LENGTH}자 이상 입력해 주세요.</p>
        ) : error ? (
          <p className="text-error">주소를 찾지 못했어요. 잠시 뒤 다시 검색해 주세요.</p>
        ) : data?.items.length === 0 ? (
          <p className="text-text-muted">검색 결과가 없어요. 도로명과 건물 번호를 확인해 주세요.</p>
        ) : null}
        {!error && data && data.items.length > 0 && (
          <>
            <ul aria-busy={isPlaceholderData} className="max-h-80 overflow-y-auto aria-busy:opacity-60">
              {data.items.map(({ roadAddress, jibunAddress, zipCode }) => (
                <li key={`${roadAddress} ${jibunAddress}`} className="border-t border-divider first:border-t-0">
                  <button
                    type="button"
                    onClick={() => onSelect(roadAddress)}
                    className="w-full rounded-admin-control px-2 py-2.5 text-left hover:bg-surface"
                  >
                    <span className="block font-bold">{roadAddress}</span>
                    <span className="block text-admin-caption text-text-muted">{`${zipCode} · ${jibunAddress}`}</span>
                  </button>
                </li>
              ))}
            </ul>
            {data.totalPages > 1 && (
              <div className="mt-3 flex justify-center">
                <Pagination
                  page={search.page}
                  totalPages={data.totalPages}
                  onChange={(page) => setSearch({ ...search, page })}
                />
              </div>
            )}
          </>
        )}
      </div>
      <div className="mt-5 flex justify-end">
        <Button onClick={onClose}>닫기</Button>
      </div>
    </Dialog>
  );
}

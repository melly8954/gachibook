'use client';

import { KEYWORD_MAX_LENGTH, normalizeSearch } from '@gachibook/shared';
import { keepPreviousData, useQuery } from '@tanstack/react-query';
import { useRef, useState } from 'react';

import { controlClass } from '@/components/form/fieldStyle';
import { QueryView } from '@/components/list/QueryView';
import { Skeleton } from '@/components/list/Skeleton';
import { Button } from '@/components/ui/Button';

export type Target = {
  /** 대상이 지워졌으면 null */
  id: number | null;
  name: string | null;
  /** 이름 옆에 보일 설명 */
  detail?: string | null;
  /** 지금 손님에게 보이는지 */
  visible: boolean;
};

type TargetSearchProps = {
  /** 찾는 것의 이름. 예: 프로그램 */
  label: string;
  /** 양식의 칸 이름. 이 칸에 오류가 있으면 초점이 온다 */
  name: string;
  errorId?: string;
  search: (keyword: string) => Promise<Target[]>;
  onPick: (target: Target) => void;
};

/** 프로그램이나 공지를 찾아 하나를 고르는 칸. 검색하기 전에는 최근 것을 보인다 (010 A-16, A-17) */
export function TargetSearch({ label, name, errorId, search, onPick }: TargetSearchProps) {
  const input = useRef<HTMLInputElement>(null);
  const [keyword, setKeyword] = useState('');
  const query = useQuery({
    queryKey: ['target-search', label, keyword],
    queryFn: () => search(keyword),
    placeholderData: keepPreviousData,
  });
  const submit = () => setKeyword(normalizeSearch(input.current?.value ?? ''));
  return (
    <div className="flex max-w-[520px] flex-col gap-2">
      <div className="flex gap-2">
        <input
          ref={input}
          type="search"
          name={name}
          aria-label={`${label} 검색`}
          aria-invalid={errorId ? true : undefined}
          aria-describedby={errorId}
          placeholder={`${label} 검색`}
          maxLength={KEYWORD_MAX_LENGTH}
          autoComplete="off"
          onKeyDown={(event) => {
            if (event.key === 'Enter' && !event.nativeEvent.isComposing) {
              // 양식 안에 있어 그대로 두면 양식이 저장됨
              event.preventDefault();
              submit();
            }
          }}
          className={controlClass(true)}
        />
        <Button onClick={submit}>검색</Button>
      </div>
      <QueryView query={query} section loading={<Skeleton count={2} />}>
        {(targets) =>
          targets.length === 0 ? (
            <p className="py-3 text-text-muted">{`찾은 ${label}${label === '공지' ? '가' : '이'} 없습니다.`}</p>
          ) : (
            <ul
              aria-label={`찾은 ${label}`}
              className="max-h-60 divide-y divide-divider overflow-y-auto rounded-admin-control border border-divider bg-card"
            >
              {targets.map((target) => (
                <li key={target.id}>
                  <button
                    type="button"
                    onClick={() => onPick(target)}
                    className="flex min-h-9 w-full items-center gap-2 px-3 py-1.5 text-left -outline-offset-2! hover:bg-surface"
                  >
                    <span className="min-w-0 wrap-anywhere">{target.name}</span>
                    {target.detail && <span className="text-admin-caption text-text-muted">{target.detail}</span>}
                    {!target.visible && (
                      <span className="ml-auto shrink-0 text-admin-caption text-text-muted">손님에게 안 보임</span>
                    )}
                  </button>
                </li>
              ))}
            </ul>
          )
        }
      </QueryView>
    </div>
  );
}

type PickedTargetProps = { target: Target; onReset: () => void };

/** 고른 대상과 다시 고르는 버튼 */
export function PickedTarget({ target, onReset }: PickedTargetProps) {
  return (
    <div className="flex min-h-9 items-center gap-3">
      <span className="min-w-0 wrap-anywhere">
        {target.id === null ? <span className="text-text-muted">삭제된 대상</span> : target.name}
        {target.detail && <span className="ml-2 text-admin-caption text-text-muted">{target.detail}</span>}
      </span>
      <Button onClick={onReset}>다시 고르기</Button>
    </div>
  );
}

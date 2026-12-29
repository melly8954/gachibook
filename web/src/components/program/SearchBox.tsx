'use client';

import type { components } from '@gachibook/api-types';
import { addRecentSearch, KEYWORD_MAX_LENGTH, normalizeSearch, removeRecentSearch } from '@gachibook/shared';
import { useQuery } from '@tanstack/react-query';
import { Search, X } from 'lucide-react';
import Link from 'next/link';
import { useEffect, useRef, useState } from 'react';

import type { CursorPage } from '@/components/list/CursorList';
import { Button } from '@/components/ui/Button';
import { apiFetch } from '@/lib/api/client';
import { useIsReady } from '@/lib/layout/useIsReady';
import { splitMatches } from '@/lib/program/highlight';
import { useHostsByName, type ProgramHost } from '@/lib/program/programHosts';
import { readRecentSearches, saveRecentSearches } from '@/lib/program/recentSearchStore';

const TYPING_PAUSE_MS = 300;
const PROGRAM_COUNT = 5;

type SearchBoxProps = {
  keyword: string;
  /** 엔터, 최근 검색어, 모두 보기로 검색함 */
  onSearch: (keyword: string) => void;
  /** 호스트 조건을 걺 */
  onHost: (host: ProgramHost) => void;
  /** C-02의 검색창. 입력을 멈추면 `onType`으로 목록을 바꾸므로 아래에는 호스트만 보인다 */
  list?: {
    host: ProgramHost | undefined;
    onType: (keyword: string) => void;
    onClearHost: () => void;
  };
};

/** 프로그램 검색창. 누르면 최근 검색어를, 입력하면 맞는 것을 아래에 보인다 (007 FR-004, C-02) */
export function SearchBox({ keyword, onSearch, onHost, list }: SearchBoxProps) {
  const input = useRef<HTMLInputElement>(null);
  const isReady = useIsReady();
  const [text, setText] = useState(keyword);
  const [applied, setApplied] = useState(keyword);
  const [hasFocus, setFocus] = useState(false);
  const [isOpen, setOpen] = useState(false);
  const [recent, setRecent] = useState<string[]>([]);
  /** 입력을 멈춘 검색어 */
  const [typed, setTyped] = useState(keyword);
  // 조건을 해제하거나 뒤로 가면 칸의 값도 주소에 맞춤. 입력하는 동안에는 한 박자 늦게 온 주소가 새 글자를 지우지 않게 둠
  if (applied !== keyword) {
    setApplied(keyword);
    if (!hasFocus) {
      setText(keyword);
      setTyped(keyword);
    }
  }
  const current = normalizeSearch(text);
  const onType = list?.onType;

  const latest = useRef({ keyword, onType });
  useEffect(() => {
    latest.current = { keyword, onType };
  });
  useEffect(() => {
    const timer = setTimeout(() => {
      setTyped(current);
      if (current !== latest.current.keyword) {
        latest.current.onType?.(current);
      }
    }, TYPING_PAUSE_MS);
    return () => clearTimeout(timer);
  }, [current]);

  const open = () => {
    setRecent(readRecentSearches());
    setOpen(true);
  };
  /** 고른 뒤 칸을 정리하고 닫는다 */
  const finish = (next: string) => {
    setText(next);
    setOpen(false);
    input.current?.blur();
  };
  const search = (searched: string) => {
    const next = normalizeSearch(searched);
    saveRecentSearches(addRecentSearch(readRecentSearches(), next));
    finish(next);
    onSearch(next);
  };
  const keep = (searches: string[]) => {
    saveRecentSearches(searches);
    setRecent(searches);
  };

  const host = list?.host;
  return (
    <form
      role="search"
      className="relative"
      onSubmit={(event) => {
        event.preventDefault();
        search(text);
      }}
      onKeyDown={(event) => event.key === 'Escape' && setOpen(false)}
      onBlur={(event) => !event.currentTarget.contains(event.relatedTarget) && setOpen(false)}
    >
      <div className="flex h-12 items-center gap-2 rounded-control border border-input-border bg-background px-4 focus-within:border-primary focus-within:ring-1 focus-within:ring-primary focus-within:ring-inset">
        <Search aria-hidden className="size-5 shrink-0 text-text-muted" />
        {host && (
          <button
            type="button"
            aria-label={`호스트 ${host.activityName} 해제`}
            onClick={() => {
              list.onClearHost();
              input.current?.focus();
            }}
            className="relative inline-flex h-7 max-w-[55%] min-w-0 shrink-0 items-center gap-1 rounded-pill border border-primary-fill bg-selected px-2.5 text-label text-selected-text after:absolute after:inset-x-0 after:-inset-y-2.5"
          >
            <span className="truncate">{`호스트 ${host.activityName}`}</span>
            <X aria-hidden className="size-4 shrink-0" />
          </button>
        )}
        <input
          ref={input}
          type="search"
          // 느린 기기에서 먼저 친 검색어가 사라지지 않게 함
          disabled={!isReady}
          aria-label="프로그램 검색"
          placeholder={host ? '이 호스트 안에서 검색' : '프로그램, 호스트 검색'}
          value={text}
          maxLength={KEYWORD_MAX_LENGTH}
          autoComplete="off"
          enterKeyHint="search"
          onChange={(event) => {
            setText(event.target.value);
            open();
          }}
          onFocus={() => {
            setFocus(true);
            open();
          }}
          onBlur={() => setFocus(false)}
          onClick={open}
          onKeyDown={(event) => host && event.key === 'Backspace' && text === '' && list.onClearHost()}
          className="h-full min-w-0 flex-1 bg-transparent text-text outline-none placeholder:text-text-muted"
        />
      </div>
      {isOpen && (
        <div
          // 버튼을 눌러도 입력 칸이 초점을 잃지 않아야 누르기 전에 목록이 닫히지 않음
          onMouseDown={(event) => event.preventDefault()}
          className="absolute inset-x-0 top-full z-20 mt-1 rounded-card border border-divider bg-card p-2 shadow-floating empty:hidden"
        >
          {current === '' ? (
            recent.length > 0 && <RecentSearches items={recent} onSearch={search} onKeep={keep} />
          ) : (
            // 멈추기 전의 결과가 지금 글자의 것처럼 보이지 않게 함
            typed === current && (
              <>
                {!host && (
                  <HostMatches
                    keyword={typed}
                    onHost={(chosen) => {
                      finish('');
                      onHost(chosen);
                    }}
                  />
                )}
                {!list && <ProgramMatches keyword={typed} onOpen={() => finish('')} onSearch={() => search(typed)} />}
              </>
            )
          )}
        </div>
      )}
    </form>
  );
}

const SectionTitle = ({ children }: { children: string }) => (
  <p className="px-2 pt-2 pb-1 text-label text-text-muted">{children}</p>
);

type RecentSearchesProps = { items: string[]; onSearch: (text: string) => void; onKeep: (items: string[]) => void };

function RecentSearches({ items, onSearch, onKeep }: RecentSearchesProps) {
  return (
    <>
      <div className="flex items-center justify-between pl-2">
        <p className="text-label text-text-muted">최근 검색어</p>
        <Button variant="text" onClick={() => onKeep([])}>
          모두 지우기
        </Button>
      </div>
      <ul>
        {items.map((text) => (
          <li key={text} className="flex items-center">
            <button type="button" onClick={() => onSearch(text)} className="h-12 min-w-0 flex-1 truncate px-2 text-left">
              {text}
            </button>
            <button
              type="button"
              aria-label={`${text} 지우기`}
              onClick={() => onKeep(removeRecentSearch(items, text))}
              className="flex size-12 shrink-0 items-center justify-center text-text-muted"
            >
              <X aria-hidden className="size-4" />
            </button>
          </li>
        ))}
      </ul>
    </>
  );
}

const rowClass = 'flex h-12 w-full items-center justify-between gap-3 rounded-control px-2 text-left hover:bg-surface';

function HostMatches({ keyword, onHost }: { keyword: string; onHost: (host: ProgramHost) => void }) {
  const hosts = useHostsByName(keyword);
  if (!hosts?.length) {
    return null;
  }
  return (
    <section aria-label="호스트">
      <SectionTitle>호스트</SectionTitle>
      {hosts.map((host) => (
        <button key={host.id} type="button" onClick={() => onHost(host)} className={rowClass}>
          <Matched name={host.activityName} keyword={keyword} />
          <span className="shrink-0 text-caption text-text-muted">이 호스트의 프로그램만 보기</span>
        </button>
      ))}
    </section>
  );
}

type ProgramMatchesProps = { keyword: string; onOpen: () => void; onSearch: () => void };

function ProgramMatches({ keyword, onOpen, onSearch }: ProgramMatchesProps) {
  const query = new URLSearchParams({ keyword }).toString();
  const { data } = useQuery({
    queryKey: ['/api/programs', 'suggestions', query],
    queryFn: () => apiFetch<CursorPage<components['schemas']['ProgramCard']>>(`/api/programs?${query}`),
  });
  if (!data) {
    return null;
  }
  if (data.items.length === 0) {
    return <p className="p-2 text-text-muted">맞는 프로그램이 없어요.</p>;
  }
  return (
    <section aria-label="프로그램">
      <SectionTitle>프로그램</SectionTitle>
      {data.items.slice(0, PROGRAM_COUNT).map(({ id, title, regionName }) => (
        <Link key={id} href={`/programs/${id}`} onClick={onOpen} className={rowClass}>
          <Matched name={title} keyword={keyword} />
          <span className="shrink-0 text-caption text-text-muted">{regionName}</span>
        </Link>
      ))}
      <button type="button" onClick={onSearch} className={rowClass}>
        {`검색 결과 ${(data.totalElements ?? data.items.length).toLocaleString('ko-KR')}개 모두 보기`}
      </button>
    </section>
  );
}

const Matched = ({ name, keyword }: { name: string; keyword: string }) => (
  <span className="min-w-0 truncate">
    {splitMatches(name, keyword).map(({ text, isMatch }, index) =>
      isMatch ? (
        <b key={index} className="text-primary">
          {text}
        </b>
      ) : (
        text
      ),
    )}
  </span>
);

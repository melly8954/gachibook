'use client';

import { addRecentSearch, normalizeSearch, removeRecentSearch } from '@gachibook/shared';
import { Search, X } from 'lucide-react';
import { useRef, useState } from 'react';

import { controlClass } from '@/components/form/fieldStyle';
import { Button } from '@/components/ui/Button';
import { readRecentSearches, saveRecentSearches } from '@/lib/program/recentSearchStore';
import { KEYWORD_MAX_LENGTH } from '@/lib/program/searchParams';

type SearchBoxProps = { keyword: string; onSearch: (keyword: string) => void };

/** 프로그램 검색창. 누르면 최근 검색어를 보이고, 고르면 바로 검색한다 (007 FR-004) */
export function SearchBox({ keyword, onSearch }: SearchBoxProps) {
  const input = useRef<HTMLInputElement>(null);
  /** 보이는 최근 검색어. 닫혀 있으면 비어 있다 */
  const [recent, setRecent] = useState<string[]>([]);

  const search = (text: string) => {
    const searched = normalizeSearch(text);
    saveRecentSearches(addRecentSearch(readRecentSearches(), searched));
    if (input.current) {
      input.current.value = searched;
      input.current.blur();
    }
    setRecent([]);
    onSearch(searched);
  };
  const keep = (searches: string[]) => {
    saveRecentSearches(searches);
    setRecent(searches);
  };

  return (
    <form
      role="search"
      className="relative"
      onSubmit={(event) => {
        event.preventDefault();
        search(input.current?.value ?? '');
      }}
      onKeyDown={(event) => event.key === 'Escape' && setRecent([])}
      onBlur={(event) => !event.currentTarget.contains(event.relatedTarget) && setRecent([])}
    >
      <Search aria-hidden className="pointer-events-none absolute top-3 left-4 size-6 text-text-muted" />
      <input
        // 조건을 해제하거나 뒤로 가면 칸의 값도 주소에 맞게 다시 채움
        key={keyword}
        ref={input}
        type="search"
        aria-label="프로그램 검색"
        placeholder="프로그램, 호스트 검색"
        defaultValue={keyword}
        maxLength={KEYWORD_MAX_LENGTH}
        autoComplete="off"
        enterKeyHint="search"
        onFocus={() => setRecent(readRecentSearches())}
        onClick={() => setRecent(readRecentSearches())}
        className={`${controlClass(false)} pl-12`}
      />
      {recent.length > 0 && (
        <div
          // 버튼을 눌러도 입력 칸이 초점을 잃지 않아야 누르기 전에 목록이 닫히지 않음
          onMouseDown={(event) => event.preventDefault()}
          className="absolute inset-x-0 top-full z-20 mt-1 rounded-card border border-divider bg-card p-2 shadow-card"
        >
          <div className="flex items-center justify-between pl-2">
            <p className="text-label text-text-muted">최근 검색어</p>
            <Button variant="text" onClick={() => keep([])}>
              모두 지우기
            </Button>
          </div>
          <ul>
            {recent.map((text) => (
              <li key={text} className="flex items-center">
                <button
                  type="button"
                  onClick={() => search(text)}
                  className="h-12 min-w-0 flex-1 truncate px-2 text-left"
                >
                  {text}
                </button>
                <button
                  type="button"
                  aria-label={`${text} 지우기`}
                  onClick={() => keep(removeRecentSearch(recent, text))}
                  className="flex size-12 shrink-0 items-center justify-center text-text-muted"
                >
                  <X aria-hidden className="size-4" />
                </button>
              </li>
            ))}
          </ul>
        </div>
      )}
    </form>
  );
}

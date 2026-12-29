import { parseConditions, toSearch, type ProgramConditions } from '@gachibook/shared';

/** C-02 프로그램 목록 */
export const PROGRAMS_PATH = '/programs';

/** 그 조건으로 여는 C-02의 주소 */
export function programsUrl(conditions: ProgramConditions): string {
  const search = toSearch(conditions);
  return search ? `${PROGRAMS_PATH}?${search}` : PROGRAMS_PATH;
}

/**
 * C-02에서 방문 기록을 쌓지 않고 주소의 조건을 바꾸고 맨 위로 올린다 (007 research R10)
 *
 * 잇달아 고친 조건이 사라지지 않게 화면이 다시 그려지기 전의 값도 주소에서 읽는다.
 */
export function replaceConditions(next: (current: ProgramConditions) => ProgramConditions) {
  const current = parseConditions(new URLSearchParams(window.location.search));
  window.history.replaceState(null, '', programsUrl(next(current)));
  window.scrollTo(0, 0);
}

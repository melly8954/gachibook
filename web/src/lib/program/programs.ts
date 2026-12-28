import { toSearch, type ProgramConditions } from '@gachibook/shared';

/** C-02 프로그램 목록 */
export const PROGRAMS_PATH = '/programs';

/** 그 조건으로 여는 C-02의 주소 */
export function programsUrl(conditions: ProgramConditions): string {
  const search = toSearch(conditions);
  return search ? `${PROGRAMS_PATH}?${search}` : PROGRAMS_PATH;
}

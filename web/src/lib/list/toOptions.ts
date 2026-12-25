/** 값과 이름의 표를 고르기 칸의 항목으로 바꾼다 */
export const toOptions = (labels: Record<string, string>) =>
  Object.entries(labels).map(([value, label]) => ({ value, label }));

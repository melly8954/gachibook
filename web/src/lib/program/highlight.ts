/** 이름을 검색어와 맞는 부분과 아닌 부분으로 나눈다. 여러 단어이면 단어마다 찾는다 (007 FR-001) */
export function splitMatches(name: string, keyword: string): { text: string; isMatch: boolean }[] {
  const words = keyword.split(' ').filter(Boolean);
  if (words.length === 0) {
    return [{ text: name, isMatch: false }];
  }
  // 묶음으로 나누면 맞은 부분이 늘 홀수 번째에 놓임
  const pattern = words
    .sort((a, b) => b.length - a.length)
    .map((word) => word.replace(/[.*+?^${}()|[\]\\]/g, '\\$&'))
    .join('|');
  return name
    .split(new RegExp(`(${pattern})`, 'gi'))
    .map((text, index) => ({ text, isMatch: index % 2 === 1 }))
    .filter(({ text }) => text);
}

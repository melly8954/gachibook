// 서버의 NoticeImages와 같은 규칙이어야 함. 서버는 마크다운을 해석하지 않고 이 표기만 찾는다
const IMAGE = /]\(image:([0-9]+)/g;

/** 본문에 넣은 사진의 번호. 서버가 사진으로 세는 표기만 찾는다 (010 research R6) */
export const bodyImageIds = (markdown: string): number[] => [
  ...new Set([...markdown.matchAll(IMAGE)].map(([, id]) => Number(id))),
];

/** 본문에 넣을 이미지 표기. 설명에 있는 기호가 서식으로 읽히지 않게 한다 */
export const imageMarkdown = (imageId: number, alt: string): string =>
  `![${alt.replace(/[\\[\]*_`<&]/g, '\\$&')}](image:${imageId})`;

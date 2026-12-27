/** 마크다운 본문에서 허용 서식만 남긴 결과. 웹과 앱이 각자의 부품으로 그린다 (003 research R5) */
export type RichBlock =
  | { type: 'heading'; level: 1 | 2 | 3 | 4 | 5 | 6; children: RichInline[] }
  | { type: 'paragraph'; children: RichInline[] }
  | { type: 'list'; ordered: boolean; /** 번호 목록의 첫 번호 */ start: number; items: RichBlock[][] }
  | RichImageBlock
  | { type: 'table'; align: RichAlign[]; header: RichInline[][]; /** 행마다 칸 수는 머리줄과 같다 */ rows: RichInline[][][] };

/** 본문의 `image:<번호>`가 가리키는 사진 (010 research R6) */
export type RichImage = { imageId: number; url: string; width: number; height: number };

/** `alt`가 비어 있으면 꾸밈 이미지다 */
export type RichImageBlock = RichImage & { type: 'image'; alt: string };

export type RichAlign = 'left' | 'center' | 'right';

export type RichText = { type: 'text'; text: string; bold: boolean } | { type: 'break' };

/** `href`는 http, https, mailto 중 하나다 */
export type RichInline = RichText | { type: 'link'; href: string; children: RichText[] };

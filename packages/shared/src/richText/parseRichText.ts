import type { BlockContent, DefinitionContent, PhrasingContent, RootContent, Table } from 'mdast';
import { fromMarkdown } from 'mdast-util-from-markdown';
import { gfmTableFromMarkdown } from 'mdast-util-gfm-table';
import { gfmTable } from 'micromark-extension-gfm-table';

import type { RichBlock, RichImage, RichImageBlock, RichInline, RichText } from './types';

const SAFE_LINK = /^(https?:\/\/|mailto:)/i;
const HIDING_TAG = /^<(script|style)\b/i;
const BODY_IMAGE = /^image:(\d+)$/;

type Images = readonly RichImage[];

/**
 * 마크다운을 해석해 허용 서식만 남긴다. 그 밖의 서식은 글자만, HTML과 이미지는 남기지 않는다 (003 FR-002, research R5)
 *
 * 사진 목록을 넘기면 문단 안의 `![설명](image:<번호>)` 가운데 목록에 있는 것만 이미지 블록이 된다 (010 research R6).
 */
export function parseRichText(markdown: string, images: Images = []): RichBlock[] {
  const root = fromMarkdown(markdown, { extensions: [gfmTable()], mdastExtensions: [gfmTableFromMarkdown()] });
  return root.children.flatMap((node) => toBlocks(node, images));
}

function toBlocks(node: RootContent | BlockContent | DefinitionContent, images: Images): RichBlock[] {
  switch (node.type) {
    case 'heading':
      return withContent(toInlines(node.children), (children) => ({ type: 'heading', level: node.depth, children }));
    case 'paragraph':
      return toParagraphs(readInlines(node.children, images));
    case 'code':
      return withContent(splitLines(node.value, false), (children) => ({ type: 'paragraph', children }));
    case 'blockquote':
      return node.children.flatMap((child) => toBlocks(child, images));
    case 'list':
      return [
        {
          type: 'list',
          ordered: node.ordered ?? false,
          start: node.start ?? 1,
          items: node.children.map((item) => item.children.flatMap((child) => toBlocks(child, images))),
        },
      ];
    case 'table':
      return [toTable(node)];
    default:
      // HTML 블록은 안의 글자까지 남기지 않음
      return [];
  }
}

function withContent(children: RichInline[], create: (children: RichInline[]) => RichBlock): RichBlock[] {
  const empty = children.every((child) => child.type === 'break' || (child.type === 'text' && !child.text.trim()));
  return empty ? [] : [create(children)];
}

/** 이미지 앞뒤의 글을 따로 문단으로 나눈다 */
function toParagraphs(content: (RichInline | RichImageBlock)[]): RichBlock[] {
  if (!content.some(isImage)) {
    return toParagraph(content as RichInline[]);
  }
  const blocks: RichBlock[] = [];
  let children: RichInline[] = [];
  const flush = () => {
    blocks.push(...toParagraph(trimBreaks(children)));
    children = [];
  };
  for (const part of content) {
    if (isImage(part)) {
      flush();
      blocks.push(part);
    } else {
      children.push(part);
    }
  }
  flush();
  return blocks;
}

const isImage = (part: RichInline | RichImageBlock): part is RichImageBlock => part.type === 'image';

const toParagraph = (inlines: RichInline[]) => withContent(inlines, (children) => ({ type: 'paragraph', children }));

function trimBreaks(inlines: RichInline[]): RichInline[] {
  let start = 0;
  let end = inlines.length;
  while (inlines[start]?.type === 'break') {
    start += 1;
  }
  while (end > start && inlines[end - 1]?.type === 'break') {
    end -= 1;
  }
  return inlines.slice(start, end);
}

function toTable({ align, children }: Table): RichBlock {
  const [header = [], ...rows] = children.map((row) => row.children.map((cell) => toInlines(cell.children)));
  return {
    type: 'table',
    align: header.map((_, index) => align?.[index] ?? 'left'),
    header,
    rows: rows.map((row) => header.map((_, index) => row[index] ?? [])),
  };
}

// 제목과 표에는 이미지를 두지 않음
const toInlines = (nodes: PhrasingContent[]) => readInlines(nodes, []) as RichInline[];

function readInlines(nodes: PhrasingContent[], images: Images): (RichInline | RichImageBlock)[] {
  // 문단 안의 script와 style은 닫는 태그까지 숨김. 굵게 같은 서식 안에서 열고 밖에서 닫을 수 있어 문단 전체가 함께 씀
  let hiding: string | null = null;

  const visit = (node: PhrasingContent, bold: boolean, allowed: Images): (RichInline | RichImageBlock)[] => {
    if (node.type === 'html') {
      const tag = node.value.toLowerCase();
      if (hiding === null) {
        hiding = HIDING_TAG.exec(tag)?.[1] ?? null;
      } else if (tag.startsWith(`</${hiding}`)) {
        hiding = null;
      }
      return [];
    }
    if ('children' in node) {
      const inside = node.type === 'link' ? [] : allowed;
      const children = node.children.flatMap((child) => visit(child, bold || node.type === 'strong', inside));
      if (node.type === 'link' && SAFE_LINK.test(node.url) && children.length > 0) {
        return [{ type: 'link', href: node.url, children: merge(children) as RichText[] }];
      }
      return children;
    }
    if (hiding !== null) {
      return [];
    }
    switch (node.type) {
      case 'text':
      case 'inlineCode':
        return splitLines(node.value, bold);
      case 'break':
        return [{ type: 'break' }];
      case 'image':
        return toImage(node.url, node.alt ?? '', allowed);
      default:
        return [];
    }
  };

  return merge(nodes.flatMap((node) => visit(node, false, images)));
}

function toImage(url: string, alt: string, images: Images): RichImageBlock[] {
  const imageId = Number(BODY_IMAGE.exec(url)?.[1]);
  const image = images.find((candidate) => candidate.imageId === imageId);
  // 응답의 사진에 다른 값이 더 있어도 섞이지 않게 쓰는 값만 옮김
  return image ? [{ type: 'image', imageId, url: image.url, width: image.width, height: image.height, alt }] : [];
}

// 운영자가 엔터로 나눈 줄은 줄 끝에 공백 두 칸이 없어도 줄바꿈으로 보임
function splitLines(value: string, bold: boolean): RichText[] {
  return value
    .split(/\r?\n/)
    .flatMap((text, index): RichText[] => [
      ...(index > 0 ? [{ type: 'break' } as const] : []),
      ...(text ? [{ type: 'text', text, bold } as const] : []),
    ]);
}

// 태그를 지워 나뉜 글자를 다시 이음
function merge<T extends RichInline | RichImageBlock>(inlines: T[]): T[] {
  return inlines.reduce<T[]>((merged, inline) => {
    const last = merged.at(-1);
    if (inline.type === 'text' && last?.type === 'text' && last.bold === inline.bold) {
      merged[merged.length - 1] = { ...last, text: last.text + inline.text };
    } else {
      merged.push(inline);
    }
    return merged;
  }, []);
}

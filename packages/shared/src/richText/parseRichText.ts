import type { BlockContent, DefinitionContent, PhrasingContent, RootContent, Table } from 'mdast';
import { fromMarkdown } from 'mdast-util-from-markdown';
import { gfmTableFromMarkdown } from 'mdast-util-gfm-table';
import { gfmTable } from 'micromark-extension-gfm-table';

import type { RichBlock, RichInline, RichText } from './types';

const SAFE_LINK = /^(https?:\/\/|mailto:)/i;
const HIDING_TAG = /^<(script|style)\b/i;

/** 마크다운을 해석해 허용 서식만 남긴다. 그 밖의 서식은 글자만, HTML과 이미지는 남기지 않는다 (003 FR-002, research R5) */
export function parseRichText(markdown: string): RichBlock[] {
  const root = fromMarkdown(markdown, { extensions: [gfmTable()], mdastExtensions: [gfmTableFromMarkdown()] });
  return root.children.flatMap(toBlocks);
}

function toBlocks(node: RootContent | BlockContent | DefinitionContent): RichBlock[] {
  switch (node.type) {
    case 'heading':
      return withContent(toInlines(node.children), (children) => ({ type: 'heading', level: node.depth, children }));
    case 'paragraph':
      return withContent(toInlines(node.children), (children) => ({ type: 'paragraph', children }));
    case 'code':
      return withContent(splitLines(node.value, false), (children) => ({ type: 'paragraph', children }));
    case 'blockquote':
      return node.children.flatMap(toBlocks);
    case 'list':
      return [
        {
          type: 'list',
          ordered: node.ordered ?? false,
          start: node.start ?? 1,
          items: node.children.map((item) => item.children.flatMap(toBlocks)),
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

function toTable({ align, children }: Table): RichBlock {
  const [header = [], ...rows] = children.map((row) => row.children.map((cell) => toInlines(cell.children)));
  return {
    type: 'table',
    align: header.map((_, index) => align?.[index] ?? 'left'),
    header,
    rows: rows.map((row) => header.map((_, index) => row[index] ?? [])),
  };
}

function toInlines(nodes: PhrasingContent[]): RichInline[] {
  // 문단 안의 script와 style은 닫는 태그까지 숨김. 굵게 같은 서식 안에서 열고 밖에서 닫을 수 있어 문단 전체가 함께 씀
  let hiding: string | null = null;

  const visit = (node: PhrasingContent, bold: boolean): RichInline[] => {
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
      const children = node.children.flatMap((child) => visit(child, bold || node.type === 'strong'));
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
      default:
        return [];
    }
  };

  return merge(nodes.flatMap((node) => visit(node, false)));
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
function merge(inlines: RichInline[]): RichInline[] {
  return inlines.reduce<RichInline[]>((merged, inline) => {
    const last = merged.at(-1);
    if (inline.type === 'text' && last?.type === 'text' && last.bold === inline.bold) {
      merged[merged.length - 1] = { ...last, text: last.text + inline.text };
    } else {
      merged.push(inline);
    }
    return merged;
  }, []);
}

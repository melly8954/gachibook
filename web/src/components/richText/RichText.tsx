'use client';

import { parseRichText, type RichBlock, type RichInline } from '@gachibook/shared';
import { useMemo } from 'react';

import { useArea } from '@/lib/area/AreaProvider';

const ALIGN = { left: 'text-left', center: 'text-center', right: 'text-right' };

/** 마크다운 본문. 허용 서식만 React 요소로 그린다 (003 FR-002, research R5) */
export function RichText({ markdown }: { markdown: string }) {
  const blocks = useMemo(() => parseRichText(markdown), [markdown]);
  return (
    <div className="flex flex-col gap-3 break-keep break-words">
      <Blocks blocks={blocks} />
    </div>
  );
}

function Blocks({ blocks }: { blocks: RichBlock[] }) {
  return blocks.map((block, index) => <Block key={index} block={block} />);
}

function Block({ block }: { block: RichBlock }) {
  const { isManage } = useArea();
  switch (block.type) {
    case 'heading': {
      // h1은 화면 제목이라 본문 제목은 한 단계씩 낮춤
      const Tag = `h${Math.min(block.level + 1, 6)}` as 'h2';
      const size = block.level === 1 ? ['text-title', 'text-admin-title'] : ['text-subtitle', 'text-admin-subtitle'];
      return (
        <Tag className={`${size[isManage ? 1 : 0]} not-first:mt-3`}>
          <Inlines inlines={block.children} />
        </Tag>
      );
    }
    case 'paragraph':
      return (
        <p>
          <Inlines inlines={block.children} />
        </p>
      );
    case 'list': {
      const items = block.items.map((item, index) => (
        <li key={index}>
          <div className="flex flex-col gap-1">
            <Blocks blocks={item} />
          </div>
        </li>
      ));
      return block.ordered ? (
        <ol start={block.start} className="flex list-decimal flex-col gap-1 pl-6">
          {items}
        </ol>
      ) : (
        <ul className="flex list-disc flex-col gap-1 pl-6">{items}</ul>
      );
    }
    case 'table':
      return (
        // 키보드로도 가로로 스크롤할 수 있게 초점을 받음
        <div role="region" aria-label="표" tabIndex={0} className="overflow-x-auto">
          <table className="w-full border-collapse">
            <thead className="bg-surface">
              <tr>
                {block.header.map((cell, index) => (
                  <th
                    key={index}
                    scope="col"
                    className={`min-w-24 border border-divider px-3 py-2 font-bold ${ALIGN[block.align[index]]}`}
                  >
                    <Inlines inlines={cell} />
                  </th>
                ))}
              </tr>
            </thead>
            <tbody>
              {block.rows.map((row, rowIndex) => (
                <tr key={rowIndex}>
                  {row.map((cell, index) => (
                    <td key={index} className={`border border-divider px-3 py-2 align-top ${ALIGN[block.align[index]]}`}>
                      <Inlines inlines={cell} />
                    </td>
                  ))}
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      );
  }
}

function Inlines({ inlines }: { inlines: RichInline[] }) {
  return inlines.map((inline, index) => {
    switch (inline.type) {
      case 'break':
        return <br key={index} />;
      case 'text':
        return inline.bold ? <strong key={index}>{inline.text}</strong> : inline.text;
      case 'link':
        return (
          <a key={index} href={inline.href} rel="noopener noreferrer" className="text-primary underline">
            <Inlines inlines={inline.children} />
          </a>
        );
    }
  });
}

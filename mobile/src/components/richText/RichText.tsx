import { parseRichText, type RichBlock, type RichImage, type RichInline } from '@gachibook/shared';
import { useMemo, useState } from 'react';
import { Linking, ScrollView, Text, View } from 'react-native';

import { Photo } from '@/components/display/Photo';
import { useToast } from '@/components/feedback/Toast';
import { AppText } from '@/components/ui/AppText';

/** 표의 한 열이 이보다 좁아지면 표를 가로로 스크롤한다 */
const MIN_COLUMN_WIDTH = 112;

const ALIGN = { left: 'text-left', center: 'text-center', right: 'text-right' };

type RichTextProps = {
  markdown: string;
  /** 본문에 보일 수 있는 사진. 없으면 이미지를 보이지 않는다 (010 research R6) */
  images?: readonly RichImage[];
};

/** 마크다운 본문. 허용 서식만 그린다 (003 FR-002, research R5) */
export function RichText({ markdown, images }: RichTextProps) {
  const blocks = useMemo(() => parseRichText(markdown, images), [markdown, images]);
  return (
    <View className="gap-3">
      <Blocks blocks={blocks} />
    </View>
  );
}

function Blocks({ blocks }: { blocks: RichBlock[] }) {
  return blocks.map((block, index) => <Block key={index} block={block} first={index === 0} />);
}

function Block({ block, first }: { block: RichBlock; first: boolean }) {
  switch (block.type) {
    case 'heading':
      return (
        <AppText
          accessibilityRole="header"
          variant={block.level === 1 ? 'title' : 'subtitle'}
          className={first ? '' : 'mt-3'}
        >
          <Inlines inlines={block.children} />
        </AppText>
      );
    case 'paragraph':
      return (
        <AppText>
          <Inlines inlines={block.children} />
        </AppText>
      );
    case 'list':
      return (
        <View className="gap-1">
          {block.items.map((item, index) => (
            <View key={index} className="flex-row gap-2">
              <AppText className="min-w-5 text-right">{block.ordered ? `${block.start + index}.` : '•'}</AppText>
              <View className="flex-1 gap-1">
                <Blocks blocks={item} />
              </View>
            </View>
          ))}
        </View>
      );
    case 'image':
      return (
        <View
          // 설명이 없으면 꾸밈 이미지라 읽지 않음
          importantForAccessibility={block.alt ? 'auto' : 'no-hide-descendants'}
          // 불러오는 동안 아래의 글이 밀리지 않게 자리를 미리 잡음
          style={{ maxWidth: block.width, aspectRatio: block.width / block.height }}
          className="w-full"
        >
          <Photo src={block.url} alt={block.alt} className="size-full rounded-control" />
        </View>
      );
    case 'table':
      return <Table table={block} />;
  }
}

function Table({ table: { align, header, rows } }: { table: Extract<RichBlock, { type: 'table' }> }) {
  // 앱에는 표 배치가 없어 모든 열의 폭을 같게 둠. 화면이 넓으면 채우고, 좁으면 최소 폭으로 스크롤
  const [boxWidth, setBoxWidth] = useState(0);
  const width = Math.max(boxWidth, header.length * MIN_COLUMN_WIDTH);
  return (
    <ScrollView
      horizontal
      accessibilityLabel="표"
      onLayout={({ nativeEvent }) => setBoxWidth(nativeEvent.layout.width)}
    >
      <View style={{ width }} className="border-l border-t border-divider">
        {[header, ...rows].map((row, rowIndex) => (
          <View key={rowIndex} className={`flex-row ${rowIndex === 0 ? 'bg-surface' : ''}`}>
            {row.map((cell, index) => (
              <View key={index} className="flex-1 border-b border-r border-divider px-3 py-2">
                <AppText bold={rowIndex === 0} className={ALIGN[align[index] ?? 'left']}>
                  <Inlines inlines={cell} />
                </AppText>
              </View>
            ))}
          </View>
        ))}
      </View>
    </ScrollView>
  );
}

// 글 안의 Text는 바깥 글의 크기와 색을 물려받으므로 AppText를 쓰지 않음
function Inlines({ inlines }: { inlines: RichInline[] }) {
  const toast = useToast();
  // 메일 앱이 없는 기기에서는 mailto를 열지 못함
  const open = (href: string) => Linking.openURL(href).catch(() => toast.error('링크를 열지 못했어요.'));
  return inlines.map((inline, index) => {
    switch (inline.type) {
      case 'break':
        return '\n';
      case 'text':
        return inline.bold ? (
          <Text key={index} className="font-bold">
            {inline.text}
          </Text>
        ) : (
          inline.text
        );
      case 'link':
        return (
          <Text
            key={index}
            accessibilityRole="link"
            onPress={() => void open(inline.href)}
            className="text-primary underline"
          >
            <Inlines inlines={inline.children} />
          </Text>
        );
    }
  });
}

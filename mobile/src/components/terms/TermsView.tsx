import type { components } from '@gachibook/api-types';
import { formatDate, TERMS_KINDS, TERMS_STATUS_LABELS, type TermsType } from '@gachibook/shared';
import { useQuery } from '@tanstack/react-query';
import { useRef } from 'react';
import { Pressable, ScrollView, View, type ScrollViewInstance } from 'react-native';

import { QueryView } from '@/components/list/QueryView';
import { RichText } from '@/components/richText/RichText';
import { AppText } from '@/components/ui/AppText';
import { apiFetch } from '@/lib/api/client';

type Terms = components['schemas']['PublicTerms'];
type TermsSlug = (typeof TERMS_KINDS)[number]['slug'];

type TermsViewProps = {
  type: TermsType;
  /** 시행 예정 버전을 보려는지. 그 버전이 없으면 현재 버전을 보인다 */
  wantsUpcoming: boolean;
  onSelectKind: (slug: TermsSlug) => void;
  onSelectVersion: (upcoming: boolean) => void;
};

/** 약관 종류와 버전을 바꿔 보는 내용 (C-15) */
export function TermsView({ type, wantsUpcoming, onSelectKind, onSelectVersion }: TermsViewProps) {
  const path = `/api/terms/${type}`;
  const query = useQuery({ queryKey: [path], queryFn: () => apiFetch<Terms>(path) });
  const kinds = useRef<ScrollViewInstance>(null);
  return (
    <>
      <ScrollView
        ref={kinds}
        horizontal
        showsHorizontalScrollIndicator={false}
        accessibilityRole="tablist"
        accessibilityLabel="약관 종류"
        className="-mx-4 -mt-1.5 mb-1.5 grow-0"
        contentContainerClassName="gap-2 px-4 py-1.5"
      >
        {TERMS_KINDS.map((kind) => {
          const selected = kind.type === type;
          return (
            <Pressable
              key={kind.type}
              accessibilityRole="tab"
              accessibilityLabel={kind.label}
              accessibilityState={{ selected }}
              onPress={() => onSelectKind(kind.slug)}
              // 링크로 바로 열었을 때 고른 종류가 화면 밖에 있지 않게 함
              onLayout={({ nativeEvent }) => {
                if (selected) {
                  kinds.current?.scrollTo({ x: Math.max(0, nativeEvent.layout.x - 16), animated: false });
                }
              }}
              // 보이는 높이 36px, 누르는 영역 48px (ui-design 8장)
              hitSlop={{ top: 6, bottom: 6 }}
              className={`min-h-9 justify-center rounded-pill border px-3.5 ${selected ? 'border-primary-fill bg-selected' : 'border-divider bg-background'}`}
            >
              <AppText tone={selected ? 'selected' : 'default'}>{kind.label}</AppText>
            </Pressable>
          );
        })}
      </ScrollView>
      <QueryView query={query}>
        {({ current, upcoming }) => {
          const upcomingShown = wantsUpcoming && upcoming !== null;
          const shown = upcomingShown ? upcoming : current;
          return (
            <>
              {upcoming && <VersionTabs upcomingShown={upcomingShown} onSelect={onSelectVersion} />}
              <View className="mb-6">
                <AppText variant="caption" tone="muted">
                  {`버전 ${shown.versionNo} · ${formatDate(shown.effectiveDate)}부터 ${upcomingShown ? '시행돼요.' : '시행 중이에요.'}`}
                </AppText>
                {upcoming && !upcomingShown && (
                  <AppText variant="caption" tone="muted">
                    {`바뀐 내용은 ${formatDate(upcoming.effectiveDate)}에 시행돼요.`}
                  </AppText>
                )}
              </View>
              <RichText markdown={shown.body} />
            </>
          );
        }}
      </QueryView>
    </>
  );
}

function VersionTabs({ upcomingShown, onSelect }: { upcomingShown: boolean; onSelect: (upcoming: boolean) => void }) {
  const tabs = [
    { label: TERMS_STATUS_LABELS.CURRENT, upcoming: false },
    { label: TERMS_STATUS_LABELS.UPCOMING, upcoming: true },
  ];
  return (
    <View accessibilityRole="tablist" accessibilityLabel="버전" className="mb-4 flex-row border-b border-divider">
      {tabs.map(({ label, upcoming }) => {
        const selected = upcoming === upcomingShown;
        return (
          <Pressable
            key={label}
            accessibilityRole="tab"
            accessibilityLabel={label}
            accessibilityState={{ selected }}
            onPress={() => onSelect(upcoming)}
            className={`min-h-12 flex-1 items-center justify-center border-b-2 ${selected ? 'border-primary' : 'border-transparent'}`}
          >
            <AppText bold={selected} tone={selected ? 'default' : 'muted'}>
              {label}
            </AppText>
          </Pressable>
        );
      })}
    </View>
  );
}

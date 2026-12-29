import type { components } from '@gachibook/api-types';
import { formatDateTime } from '@gachibook/shared';
import { useQuery } from '@tanstack/react-query';
import { useLocalSearchParams } from 'expo-router';
import { View } from 'react-native';

import { NotFound } from '@/components/error/NotFound';
import { Screen } from '@/components/layout/Screen';
import { QueryView } from '@/components/list/QueryView';
import { RichText } from '@/components/richText/RichText';
import { AppText } from '@/components/ui/AppText';
import { apiFetch } from '@/lib/api/client';
import { useRefetchOnForeground } from '@/lib/list/useRefetchOnForeground';
import { isId } from '@/lib/route/isId';

/** C-13 공지 상세 (010 FR-003) */
export default function NoticeScreen() {
  const { id } = useLocalSearchParams<{ id: string }>();
  return <Screen title="공지사항">{isId(id) ? <NoticeDetail key={id} id={id} /> : <NotFound />}</Screen>;
}

function NoticeDetail({ id }: { id: string }) {
  const api = `/api/notices/${id}`;
  const query = useQuery({
    queryKey: [api],
    queryFn: () => apiFetch<components['schemas']['PublicNotice']>(api),
  });
  useRefetchOnForeground(query);
  return (
    <QueryView query={query}>
      {({ title, publishedAt, body, images }) => (
        <View className="gap-5">
          <View className="gap-1.5 border-b border-divider pb-5">
            <AppText accessibilityRole="header" variant="title">
              {title}
            </AppText>
            <AppText variant="caption" tone="muted">
              {formatDateTime(publishedAt)}
            </AppText>
          </View>
          <RichText markdown={body} images={images} />
        </View>
      )}
    </QueryView>
  );
}

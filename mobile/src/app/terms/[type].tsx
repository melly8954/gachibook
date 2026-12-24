import { TERMS_KINDS } from '@gachibook/shared';
import { useLocalSearchParams, useRouter } from 'expo-router';

import { NotFound } from '@/components/error/NotFound';
import { Screen } from '@/components/layout/Screen';
import { TermsView } from '@/components/terms/TermsView';

/** C-15 약관 보기 (003 FR-002) */
export default function TermsScreen() {
  const router = useRouter();
  const params = useLocalSearchParams<{ type: string; version?: string }>();
  const kind = TERMS_KINDS.find(({ slug }) => slug === params.type);
  if (!kind) {
    return (
      <Screen>
        <NotFound />
      </Screen>
    );
  }
  // 바꿔 본 만큼 뒤로 가기를 누르지 않게 화면을 쌓지 않고 주소만 바꿈
  return (
    <Screen title="약관">
      <TermsView
        type={kind.type}
        wantsUpcoming={params.version === 'upcoming'}
        onSelectKind={(type) => router.setParams({ type, version: undefined })}
        onSelectVersion={(upcoming) => router.setParams({ version: upcoming ? 'upcoming' : undefined })}
      />
    </Screen>
  );
}

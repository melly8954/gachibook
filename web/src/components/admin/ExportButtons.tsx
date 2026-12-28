'use client';

import { ApiClientError } from '@gachibook/shared';
import { Download } from 'lucide-react';
import { useState } from 'react';

import { Dialog } from '@/components/feedback/Dialog';
import { ReasonDialog } from '@/components/feedback/ReasonDialog';
import { useToast } from '@/components/feedback/Toast';
import { Button } from '@/components/ui/Button';
import { apiDownload } from '@/lib/api/client';
import { useActionError } from '@/lib/api/useActionError';

import { useOperatorLogin } from './AdminConsole';
import { OneTimePassword } from './OneTimePassword';

type ExportButtonsProps = {
  /** 목록 API의 주소 */
  api: string;
  /** 목록에 적용 중인 조건. 페이지와 정렬은 넣지 않는다 */
  conditions: Record<string, string>;
  /** 결과 건수. 읽기 전이면 undefined */
  count: number | undefined;
};

/** 상한을 넘었다는 오류의 안내. 다른 오류면 null (011 operations-api 6장) */
function limitMessage(error: unknown): string | null {
  if (!(error instanceof ApiClientError) || error.code !== 'EXPORT_LIMIT_EXCEEDED') {
    return null;
  }
  const { limit } = error.details as { limit: number };
  return `한 번에 ${limit.toLocaleString('ko-KR')}건까지 내려받을 수 있습니다. 조건을 좁히십시오.`;
}

/** 목록을 엑셀 파일로 내려받는 버튼. 원본은 사유를 받고, 파일을 여는 비밀번호를 한 번만 보인다 (011 FR-005) */
export function ExportButtons({ api, conditions, count }: ExportButtonsProps) {
  const toast = useToast();
  const showActionError = useActionError();
  // 버튼을 숨기는 것은 편의용이고 권한은 서버가 확인함
  const canExportOriginal = useOperatorLogin()?.account?.roles.includes('SUPER_ADMIN') ?? false;
  const [pending, setPending] = useState<'masked' | 'original' | null>(null);
  const [asking, setAsking] = useState(false);
  const [password, setPassword] = useState<string | null>(null);
  const [originalCount, setOriginalCount] = useState(0);
  const disabled = pending !== null || !count;

  const download = async (kind: 'masked' | 'original', reason?: string) => {
    setPending(kind);
    const search = new URLSearchParams(conditions).toString();
    const path = `${api}/${kind === 'masked' ? 'exports' : 'original-exports'}`;
    try {
      const file = await apiDownload(search ? `${path}?${search}` : path, {
        method: 'POST',
        json: reason === undefined ? undefined : { reason },
      });
      if (kind === 'original') {
        setPassword(file.password);
        setOriginalCount((done) => done + 1);
      }
    } catch (error) {
      const message = limitMessage(error);
      if (message) {
        toast.error(message);
      } else {
        showActionError(error);
      }
    } finally {
      // 짧은 안내는 열린 창 뒤에 가려지므로 실패해도 창을 닫음
      setAsking(false);
      setPending(null);
    }
  };

  return (
    <>
      <Button disabled={disabled} loading={pending === 'masked'} onClick={() => void download('masked')}>
        <Download aria-hidden className="size-4" />
        가린 파일 내려받기
      </Button>
      {canExportOriginal && (
        <>
          <Button disabled={disabled} loading={pending === 'original'} onClick={() => setAsking(true)}>
            원본 내려받기
          </Button>
          <ReasonDialog
            // 내려받았으면 쓰던 사유를 비움
            key={originalCount}
            open={asking}
            title="원본 내려받기"
            reasonLabel="내려받는 사유"
            // 012 research R5: 사유는 회원이 탈퇴해도 지워지지 않음
            reasonNotice="운영 기록에 남으므로 개인정보를 적지 마십시오."
            confirmLabel="원본 내려받기"
            pending={pending === 'original'}
            onConfirm={(reason) => void download('original', reason)}
            onClose={() => setAsking(false)}
          >
            개인정보를 가리지 않은 파일입니다. 파일을 여는 비밀번호는 내려받은 뒤 한 번만 보입니다.
          </ReasonDialog>
          {/* 실수로 닫으면 다시 볼 수 없으므로 닫기 버튼으로만 닫음 */}
          <Dialog open={password !== null} title="파일 비밀번호">
            {password !== null && (
              <OneTimePassword password={password} onClose={() => setPassword(null)}>
                내려받은 파일을 열 때 입력하십시오. 이 창을 닫으면 다시 볼 수 없습니다. 잃어버리면 파일을 다시
                내려받아야 합니다.
              </OneTimePassword>
            )}
          </Dialog>
        </>
      )}
    </>
  );
}

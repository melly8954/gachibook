'use client';

import { Button, ButtonLink } from '@/components/ui/Button';
import { useArea } from '@/lib/area/AreaProvider';

import { Dialog } from './Dialog';

/** 저장하지 않은 입력이 있을 때 로그인이 끝났음을 알리는 창 (001 FR-009) */
export function LoginExpiredDialog({ open, onClose }: { open: boolean; onClose: () => void }) {
  const { copy, login } = useArea();
  return (
    <Dialog open={open} title={copy.loginExpiredTitle} onEscape={onClose}>
      <p className="mt-2 text-text-muted">{copy.loginExpiredBody}</p>
      <div className="mt-5 flex flex-col-reverse gap-2 md:flex-row md:justify-end">
        <Button onClick={onClose}>닫기</Button>
        {/* 입력이 있는 화면을 그대로 두려고 새 탭에서 엶. 돌아오면 바로 저장할 수 있게 창은 닫음 */}
        <ButtonLink variant="primary" href={login} target="_blank" prefetch={false} onClick={onClose}>
          새 탭에서 로그인
        </ButtonLink>
      </div>
    </Dialog>
  );
}

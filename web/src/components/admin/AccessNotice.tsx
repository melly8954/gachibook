import { Info } from 'lucide-react';

const MESSAGES = {
  detail: '이 화면을 열 때마다 개인정보를 본 기록이 남습니다.',
  list: '이름, 이메일, 연락처로 찾거나 파일을 내려받으면 기록이 남습니다.',
};

/** 개인정보를 보면 접근 기록이 남는다는 안내 (012 integration 5장) */
export function AccessNotice({ kind }: { kind: keyof typeof MESSAGES }) {
  return (
    <p className="-mt-2 mb-4 flex items-center gap-1.5 text-admin-caption text-text-muted">
      <Info aria-hidden className="size-4 shrink-0" />
      {MESSAGES[kind]}
    </p>
  );
}

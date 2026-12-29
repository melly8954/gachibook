import { TERMS_KINDS } from '@gachibook/shared';
import Link from 'next/link';

import { AREAS } from '@/lib/area/area';

const LINK = 'text-caption text-text-muted hover:underline';

/** 넓은 화면의 바닥 영역. 공지와 약관을 설정까지 가지 않고 열게 한다 (ui-design 6장) */
export function CustomerFooter({ isHost }: { isHost: boolean }) {
  // 동의문은 가입할 때 읽는 글이라 두지 않음
  const terms = TERMS_KINDS.filter(({ type }) => type !== 'PRIVACY_CONSENT');
  return (
    <footer className="mb-[var(--bottom-bar,0px)] border-t border-divider bg-surface max-md:hidden">
      <div className="mx-auto flex h-18 max-w-[1248px] items-center gap-7 px-6">
        <span className="text-subtitle text-primary">{AREAS.customer.name}</span>
        <Link href="/notices" className={LINK}>
          공지사항
        </Link>
        {terms.map(({ type, slug, label }) => (
          <Link
            key={type}
            href={`/terms/${slug}`}
            className={type === 'PRIVACY_POLICY' ? 'text-caption font-bold! hover:underline' : LINK}
          >
            {label}
          </Link>
        ))}
        <Link href={isHost ? AREAS.host.home : '/me/host-application'} className={`ml-auto ${LINK}`}>
          {isHost ? '호스트 센터' : '호스트 입점 신청'}
        </Link>
      </div>
    </footer>
  );
}

'use client';

import { CalendarDays, ChevronDown, ChevronUp, LogOut, Settings, Store, UserRound, type LucideIcon } from 'lucide-react';
import Link from 'next/link';
import { usePathname, useSearchParams } from 'next/navigation';
import { useId, useRef, useState } from 'react';

import { useLogout } from '@/components/member/LogoutProvider';
import { NotificationBell } from '@/components/notification/NotificationBell';
import { ButtonLink } from '@/components/ui/Button';
import { AREAS } from '@/lib/area/area';
import { loginUrl } from '@/lib/auth/nextPath';
import { BOOKINGS_PATH } from '@/lib/booking/bookings';
import { useMember, type MyInfo } from '@/lib/member/session';

import { SETTINGS_PATH } from './customerTabs';

const SIGNUP_PATH = '/signup';
/** 로그인을 마친 뒤 돌아올 이유가 없는 화면 */
const LOGIN_STEPS = [AREAS.customer.login, SIGNUP_PATH, '/password-reset'];
const ITEM = 'flex h-11 w-full items-center gap-3 rounded-control px-3 text-left hover:bg-surface';

/** 상단 메뉴의 오른쪽 끝. 로그인했는지에 따라 다르다 (ui-design 6장) */
export function AccountMenu() {
  const { data: member, isPending } = useMember();
  // 로그인했는지 알기 전에 로그인 버튼이 잠깐 보이지 않게 함
  if (isPending) {
    return null;
  }
  return member ? (
    <>
      <span className="text-text-muted">
        <NotificationBell />
      </span>
      <ProfileMenu member={member} />
    </>
  ) : (
    <LoginButtons />
  );
}

function LoginButtons() {
  const pathname = usePathname();
  const search = useSearchParams().toString();
  const isLoginStep = LOGIN_STEPS.some((path) => pathname.startsWith(path));
  // 가입을 마쳐도 보던 화면으로 돌아오게 함
  const url = isLoginStep ? AREAS.customer.login : loginUrl(search ? `${pathname}?${search}` : pathname);
  return (
    <>
      <Link
        href={SETTINGS_PATH}
        aria-label="설정"
        aria-current={pathname === SETTINGS_PATH ? 'page' : undefined}
        className="flex size-12 items-center justify-center text-text-muted aria-[current]:text-primary"
      >
        <Settings aria-hidden className="size-6" />
      </Link>
      <Link href={url} className="flex h-12 items-center px-4 font-bold">
        로그인
      </Link>
      <ButtonLink href={url.replace(AREAS.customer.login, SIGNUP_PATH)} variant="primary">
        회원가입
      </ButtonLink>
    </>
  );
}

function ProfileMenu({ member }: { member: MyInfo }) {
  const [open, setOpen] = useState(false);
  const button = useRef<HTMLButtonElement>(null);
  const id = useId();
  const logout = useLogout();
  const Chevron = open ? ChevronUp : ChevronDown;
  const items: [href: string, label: string, icon: LucideIcon][] = [
    [BOOKINGS_PATH, '내 예약', CalendarDays],
    ['/me', '내 정보', UserRound],
    [SETTINGS_PATH, '설정', Settings],
    member.host
      ? [AREAS.host.home, '호스트 센터', Store]
      : ['/me/host-application', '호스트 입점 신청', Store],
  ];
  return (
    <div
      className="relative"
      onKeyDown={(event) => {
        if (open && event.key === 'Escape') {
          setOpen(false);
          button.current?.focus();
        }
      }}
      onBlur={(event) => !event.currentTarget.contains(event.relatedTarget) && setOpen(false)}
    >
      <button
        ref={button}
        type="button"
        aria-expanded={open}
        aria-controls={id}
        aria-label={`${member.name} 님의 메뉴`}
        // Safari는 누른 버튼에 초점을 주지 않아, 바깥을 눌러도 닫히지 않게 됨
        onClick={(event) => {
          event.currentTarget.focus();
          setOpen(!open);
        }}
        className="flex h-12 items-center gap-2 rounded-control pr-1 pl-3 font-bold"
      >
        <span aria-hidden className="flex size-8 shrink-0 items-center justify-center rounded-pill bg-category-4">
          <UserRound className="size-4" />
        </span>
        <span className="max-w-32 truncate">{member.name}</span>
        <Chevron aria-hidden className="size-4 shrink-0" />
      </button>
      {open && (
        <div
          id={id}
          // 링크가 아닌 자리를 눌러도 열린 채로 있게 함
          onMouseDown={(event) => event.preventDefault()}
          className="absolute top-full right-0 z-20 mt-1 w-60 rounded-card border border-divider bg-card p-2 shadow-floating"
        >
          <ul>
            {items.map(([href, label, Icon]) => (
              <li key={href}>
                <Link href={href} onClick={() => setOpen(false)} className={ITEM}>
                  <Icon aria-hidden className="size-5" />
                  {label}
                </Link>
              </li>
            ))}
          </ul>
          <div className="mx-2 my-2 border-t border-divider" />
          <button
            type="button"
            onClick={() => {
              setOpen(false);
              logout.ask();
            }}
            className={`${ITEM} text-text-muted`}
          >
            <LogOut aria-hidden className="size-5" />
            로그아웃
          </button>
        </div>
      )}
    </div>
  );
}

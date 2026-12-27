const MAX_SHOWN = 99;

/** 알림 아이콘에 겹쳐 보이는 안 읽은 수. 0이면 보이지 않으므로 null이다 (ui-design 8장) */
export function formatUnreadCount(count: number): string | null {
  if (count <= 0) {
    return null;
  }
  return count > MAX_SHOWN ? `${MAX_SHOWN}+` : String(count);
}

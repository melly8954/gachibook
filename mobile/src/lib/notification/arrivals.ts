const shown = new Set<number>();

/** 앱을 켠 뒤 처음 온 알림인지. 같은 알림이 실시간 전달과 푸시로 모두 와도 한 번만 안내한다 (009 research R7) */
export function isFirstArrival(id: number): boolean {
  if (shown.has(id)) {
    return false;
  }
  shown.add(id);
  return true;
}

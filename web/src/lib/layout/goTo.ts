/** 고정한 상단 메뉴에 가리지 않게 옮기고, 화면 낭독기도 그 자리부터 읽게 한다 */
export function goTo(element: HTMLElement | null) {
  element?.scrollIntoView({ behavior: window.matchMedia('(prefers-reduced-motion: reduce)').matches ? 'auto' : 'smooth' });
  element?.focus({ preventScroll: true });
}

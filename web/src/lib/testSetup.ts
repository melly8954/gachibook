import { vi } from 'vitest';

// jsdom에 없는, 폭에 맞춰 접는 부품이 쓰는 기능. 테스트에서는 폭이 바뀌지 않음
globalThis.ResizeObserver ??= class {
  observe = vi.fn();
  unobserve = vi.fn();
  disconnect = vi.fn();
};

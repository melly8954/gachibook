import { expect, it } from 'vitest';

import { formatUnreadCount } from './unreadCount';

it('0이면 없고 100부터는 99+다', () => {
  expect([0, 1, 99, 100, 2000].map(formatUnreadCount)).toEqual([null, '1', '99', '99+', '99+']);
});

// 브라우저 알림을 보이고 여는 일만 한다. 요청을 가로채거나 저장하지 않는다 (009 research R8)

self.addEventListener('push', (event) => {
  const { notificationId, title, body, path } = event.data.json();
  // 푸시 서버가 같은 알림을 두 번 보내도 하나만 보이게 번호를 tag로 씀
  event.waitUntil(
    self.registration.showNotification(title, {
      body,
      tag: `notification-${notificationId}`,
      lang: 'ko',
      data: { url: `${path}#notification=${notificationId}` },
    }),
  );
});

self.addEventListener('notificationclick', (event) => {
  event.notification.close();
  // 열려 있는 탭을 옮기면 저장하지 않은 입력이 사라질 수 있어 새 탭으로 엶
  event.waitUntil(self.clients.openWindow(event.notification.data.url));
});

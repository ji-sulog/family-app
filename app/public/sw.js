// 앱이 꺼져 있을 때 알림을 받는 일만 한다. 화면을 저장해두거나 요청을 가로채지 않는다.
self.addEventListener('install', () => self.skipWaiting());
self.addEventListener('activate', (event) => event.waitUntil(self.clients.claim()));

self.addEventListener('push', (event) => {
  const { text, path } = event.data.json();
  // 같은 화면의 알림은 쌓지 않고 새것으로 바꾼다. 사진을 열 장 올려도 알림은 하나다
  event.waitUntil(self.registration.showNotification('우리 집 살림', {
    body: text, icon: '/icon-192.png', tag: path, renotify: true, data: { path },
  }));
});

self.addEventListener('notificationclick', (event) => {
  event.notification.close();
  const { path } = event.notification.data;
  event.waitUntil((async () => {
    const [open] = await self.clients.matchAll({ type: 'window' });
    if (!open) return self.clients.openWindow(path);
    // 새로 열지 않고 켜둔 앱이 스스로 옮겨가게 한다. 쓰던 글이 사라지지 않는다
    await open.focus();
    open.postMessage({ path });
  })());
});

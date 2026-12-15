/* Service worker של אקווריום מנג׳ר: שומר את קובצי האפליקציה כדי שתיפתח גם בלי אינטרנט.
 * הנתונים עצמם נשמרים ב-localStorage ולא עוברים דרכו.
 *
 * כל האפליקציות ב-GitHub Pages של אותו משתמש חולקות דומיין ומטמון, וה-scope של הקובץ הזה
 * כולל גם את habits/ ו-expenses/. לכן:
 * - הוא מוחק רק מטמונים שמתחילים ב-aquarium-pwa-.
 * - הוא מטפל רק בבקשות לקבצים של האקווריום עצמו (SHELL), וכל השאר עובר לרשת כרגיל.
 * בכל שינוי בקבצים מעלים את מספר הגרסה ב-CACHE_NAME. */
const CACHE_NAME = 'aquarium-pwa-v1';
const SHELL = ['./', './index.html', './manifest.json', './icon.svg', './icon-192.png', './icon-512.png'];
const SHELL_URLS = new Set(SHELL.map((p) => new URL(p, self.location).href));

self.addEventListener('install', (event) => {
  event.waitUntil(caches.open(CACHE_NAME).then((c) => c.addAll(SHELL)).then(() => self.skipWaiting()));
});

self.addEventListener('activate', (event) => {
  event.waitUntil(
    caches.keys()
      .then((keys) => Promise.all(keys.filter((k) => k.startsWith('aquarium-pwa-') && k !== CACHE_NAME).map((k) => caches.delete(k))))
      .then(() => self.clients.claim())
  );
});

// רשת קודם (כדי לקבל עדכונים), ובלי אינטרנט: מהמטמון
self.addEventListener('fetch', (event) => {
  const req = event.request;
  if (req.method !== 'GET') return;
  const url = new URL(req.url);
  url.search = '';
  url.hash = '';
  if (!SHELL_URLS.has(url.href)) return;
  event.respondWith(
    fetch(req)
      .then((res) => {
        if (res.ok) {
          const copy = res.clone();
          caches.open(CACHE_NAME).then((c) => c.put(url.href, copy));
        }
        return res;
      })
      .catch(() => caches.match(url.href).then((hit) => hit || caches.match(new URL('./index.html', self.location).href)))
  );
});

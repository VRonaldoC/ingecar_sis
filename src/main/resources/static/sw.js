/* INGECAR · Service Worker
   Cachea solo recursos estáticos y una página offline.
   Nunca cachea HTML autenticado ni respuestas de la base de datos. */
const CACHE_NAME = 'ingecar-static-v1';
const OFFLINE_URL = '/offline.html';
const STATIC_ASSETS = [
    '/offline.html',
    '/css/theme.css',
    '/js/main.js',
    '/js/pwa.js',
    '/manifest.json',
    '/img/icons/icon-192.png',
    '/img/icons/icon-512.png',
    '/img/icons/maskable-512.png'
];

self.addEventListener('install', (event) => {
    event.waitUntil(
        caches.open(CACHE_NAME)
            .then((cache) => cache.addAll(STATIC_ASSETS))
            .then(() => self.skipWaiting())
    );
});

self.addEventListener('activate', (event) => {
    event.waitUntil(
        caches.keys()
            .then((keys) => Promise.all(
                keys.filter((key) => key !== CACHE_NAME)
                    .map((key) => caches.delete(key))
            ))
            .then(() => self.clients.claim())
    );
});

self.addEventListener('fetch', (event) => {
    const request = event.request;
    if (request.method !== 'GET') {
        return;
    }

    const url = new URL(request.url);
    if (url.origin !== self.location.origin) {
        return;
    }

    // Navegación: siempre red; si no hay conexión, página offline.
    if (request.mode === 'navigate') {
        event.respondWith(
            fetch(request).catch(() => caches.match(OFFLINE_URL))
        );
        return;
    }

    const esEstatico = url.pathname.startsWith('/css/')
        || url.pathname.startsWith('/js/')
        || url.pathname.startsWith('/img/');

    if (esEstatico) {
        // Red primero para no servir CSS/JS viejos; caché como respaldo.
        event.respondWith(
            fetch(request)
                .then((response) => {
                    if (response && response.ok) {
                        const copia = response.clone();
                        caches.open(CACHE_NAME).then((cache) => cache.put(request, copia));
                    }
                    return response;
                })
                .catch(() => caches.match(request))
        );
    }
});

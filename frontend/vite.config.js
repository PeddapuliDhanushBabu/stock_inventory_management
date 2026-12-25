import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'
export default defineConfig({
  plugins: [
    react(),
    {
      name: 'stoq-offline-shell',
      apply: 'build',
      generateBundle(_, bundle) {
        const assets = Object.keys(bundle)
          .filter((file) => /^assets\/.*\.(css|js)$/.test(file))
          .map((file) => '/' + file)
        this.emitFile({
          type: 'asset',
          fileName: 'sw.js',
          source: `
        const cacheName='stoq-shell-'+${JSON.stringify(assets.join('|'))}
        const urls=['/','/stoq.webmanifest','/stoq-192.png','/stoq-512.png',...${JSON.stringify(assets)}]
        self.addEventListener('install',e=>e.waitUntil(caches.open(cacheName).then(cache=>cache.addAll(urls))))
        self.addEventListener('activate',e=>e.waitUntil(caches.keys().then(keys=>Promise.all(keys.filter(k=>k.startsWith('stoq-shell-')&&k!==cacheName).map(k=>caches.delete(k))))))
        self.addEventListener('fetch',e=>{
          const u=new URL(e.request.url)
          if(e.request.method!=='GET'||u.origin!==location.origin||!urls.includes(u.pathname)||u.search)return
          e.respondWith(caches.open(cacheName).then(cache=>cache.match(e.request)).then(hit=>hit||fetch(e.request)))
        })
      `,
        })
      },
    },
  ],
  server: {
    proxy: {
      '/api': process.env.STOQ_API || 'http://127.0.0.1:8080',
      '/live': {
        target: process.env.STOQ_API || 'http://127.0.0.1:8080',
        ws: true,
      },
      '/swagger-ui': process.env.STOQ_API || 'http://127.0.0.1:8080',
      '/v3/api-docs': process.env.STOQ_API || 'http://127.0.0.1:8080',
    },
  },
})

import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'
import { viteSingleFile } from 'vite-plugin-singlefile'
export default defineConfig({
  plugins: [
    react(),
    {
      name: 'offline-entry',
      transformIndexHtml: {
        order: 'pre',
        handler: (html) =>
          html
            .replace('/src/main.jsx', '/src/Portfolio.jsx')
            .replace(/<link rel="(?:manifest|apple-touch-icon)"[^>]*>/g, ''),
      },
    },
    viteSingleFile(),
  ],
  publicDir: false,
  build: { outDir: 'portfolio', emptyOutDir: false },
})

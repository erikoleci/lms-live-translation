import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import vuetify from 'vite-plugin-vuetify'

// In development the Vue app talks to the Quarkus backend through this proxy, so REST and
// WebSockets share the page's origin (no CORS, no extra env vars). Set VITE_API_BASE_URL only
// when the frontend is deployed separately from the backend.
const backend = process.env.ZANA_BACKEND_URL || 'http://localhost:8080'

export default defineConfig({
  plugins: [
    vue(),
    vuetify({ autoImport: true }),
  ],
  server: {
    port: 5000,
    proxy: {
      '/api': { target: backend, changeOrigin: true },
      '/ws': { target: backend.replace(/^http/, 'ws'), ws: true, changeOrigin: true },
      '/q': { target: backend, changeOrigin: true },
    },
  },
})

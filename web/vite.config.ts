import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

const serverUrl = `http://localhost:${process.env.GYST_SERVER_PORT ?? '8081'}`

export default defineConfig({
  plugins: [react()],
  server: {
    port: Number(process.env.GYST_WEB_PORT ?? '5173'),
    strictPort: true,
    proxy: {
      '/api/': serverUrl,
      '/health': serverUrl,
      '/.well-known/jwks.json': serverUrl,
    },
  },
})

import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

// https://vite.dev/config/
export default defineConfig({
  plugins: [react()],
  // Serve on 127.0.0.1 so the dev-user cookie is set on the same host as the backend (see utils/constants.ts).
  server: { host: '127.0.0.1', port: 5173, strictPort: true },
})

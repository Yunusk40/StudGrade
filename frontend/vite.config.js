import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

// The dev server forwards API calls to the services, so the browser only talks to one origin (no CORS).
// Later this role is taken by an API gateway / the micro-frontend shell.
const api = (target, prefix) => ({
  target,
  changeOrigin: true,
  rewrite: (path) => path.replace(new RegExp(`^/api/${prefix}`), ''),
})

export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      '/api/courses': api('http://localhost:8081', 'courses'),
      '/api/submissions': api('http://localhost:8082', 'submissions'),
      '/api/results': api('http://localhost:8083', 'results'),
    },
  },
})

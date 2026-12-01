import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

// https://vite.dev/config/
export default defineConfig({
  plugins: [react()],
  server: {
    proxy: {
      '/api/auth': { target: 'http://localhost:8082' },
      '/api/public/users': { target: 'http://localhost:8082' },
      '/api/admin/users': { target: 'http://localhost:8082' },
      '/api/public/products': { target: 'http://localhost:8081' },
      '/api/admin/products': { target: 'http://localhost:8081' },
      '/api/users': { target: 'http://localhost:8084' },
      '/api/orders': { target: 'http://localhost:8084' },
      '/api/admin/orders': { target: 'http://localhost:8084' },
    }
  }
})

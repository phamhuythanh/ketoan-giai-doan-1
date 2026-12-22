import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

// Khi phát triển: chuyển /api sang backend Spring Boot ở cổng 8080 (cùng origin -> cookie & CSRF hoạt động).
export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: { '/api': 'http://localhost:8080' },
  },
  build: {
    sourcemap: false,
  },
});

import react from '@vitejs/plugin-react';
import { defineConfig } from 'vitest/config';

// The browser only ever talks to port 5180. Vite forwards /api to Spring Boot,
// so both look like one origin and no CORS setup is needed.
const server = {
  port: 5180,
  strictPort: true,
  proxy: {
    '/api': { target: process.env.API_URL || 'http://localhost:8085', changeOrigin: true },
  },
};

export default defineConfig({
  plugins: [react()],
  server,
  preview: server,
  test: {
    environment: 'jsdom',
    setupFiles: './src/test/setup.js',
    testTimeout: 15000, // a busy computer or CI server can need more than the default 5 seconds
  },
});

import react from '@vitejs/plugin-react'
import { defineConfig, loadEnv } from 'vite'
import { fileURLToPath } from 'node:url'

const envDir = fileURLToPath(new URL('..', import.meta.url))

// https://vite.dev/config/
export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, envDir, '')

  if (!env.BASE_API) {
    throw new Error('BASE_API must be set in the project-root .env file.')
  }

  return {
    plugins: [react()],
    envDir,
    envPrefix: ['VITE_', 'BASE_'],
    server: {
      port: 5173,
      proxy: {
        '/api': {
          target: env.BASE_API,
          changeOrigin: true,
        },
      },
    },
  }
})

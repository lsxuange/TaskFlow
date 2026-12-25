import { defineConfig } from 'vite'
import uni from '@dcloudio/vite-plugin-uni'

export default defineConfig(({ command }) => {
  const productionH5 = command === 'build' && process.env.UNI_PLATFORM === 'h5'
  return {
    plugins: [uni()],
    ...(productionH5 && {
      base: '/h5/',
      define: { 'import.meta.env.VITE_API_BASE_URL': JSON.stringify('/api') }
    }),
    server: {
      host: '0.0.0.0',
      port: 5174,
      strictPort: true
    }
  }
})

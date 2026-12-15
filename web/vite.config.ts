import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

// https://vite.dev/config/
export default defineConfig({
  // Caminhos relativos funcionam tanto no Firebase Hosting (raiz) quanto no
  // GitHub Pages (subpasta /CI-Treinando-Bem-/).
  base: './',
  plugins: [react()],
})

import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
const proxy = { '/api': { target: process.env.API_URL || 'http://127.0.0.1:18080' } }
export default defineConfig({ plugins: [vue()], server: { proxy }, preview: { proxy } })

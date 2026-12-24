import axios from 'axios'
import { reactive, ref, computed } from 'vue'
import { ElMessage } from 'element-plus'
export const api = axios.create({ baseURL: '/api', timeout: 15000 })
export const session = reactive({
  user: null,
  categories: [],
  overview: { dynasties: [], statuses: [], categories: [] },
})
export const isAdmin = computed(() => session.user?.authority === 'ADMIN')
export const loginOpen = ref(false)
export function signIn({ token, user }) {
  sessionStorage.token = token
  session.user = user
}
export const category = (id) => session.categories.find((c) => c.id === id)?.name || ''
export const statuses = ['在展', '在库', '修复中', '流失']
export function logout() {
  sessionStorage.removeItem('token')
  session.user = null
}
api.interceptors.request.use((config) => {
  if (sessionStorage.token && !['/login', '/register'].includes(config.url))
    config.headers.Authorization = 'Bearer ' + sessionStorage.token
  return config
})
api.interceptors.response.use(
  (res) => res.data.data,
  (err) => {
    if (err.response?.status === 401 && err.config.url !== '/login') {
      logout()
      if (
        err.config.headers.Authorization &&
        err.config.method === 'get' &&
        /^\/(relics|stats|categories)/.test(err.config.url)
      ) {
        delete err.config.headers.Authorization
        return api.request(err.config)
      }
      loginOpen.value = true
    }
    ElMessage.error(err.response?.data?.message || '服务暂不可用，请稍后重试')
    return Promise.reject(err)
  },
)
export async function refreshUser() {
  try {
    session.user = await api.get('/me')
  } catch {
    logout()
  }
}
export async function refresh() {
  const [categories, overview] = await Promise.all([api.get('/categories'), api.get('/stats')])
  Object.assign(session, { categories, overview })
}

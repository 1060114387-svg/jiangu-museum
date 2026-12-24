import { createApp } from 'vue'
import { createRouter, createWebHistory } from 'vue-router'
import {
  ElButton,
  ElDialog,
  ElDropdown,
  ElDropdownItem,
  ElDropdownMenu,
  ElEmpty,
  ElImageViewer,
  ElInput,
  ElInputNumber,
  ElLoading,
  ElOption,
  ElPagination,
  ElResult,
  ElSelect,
  ElSwitch,
  ElTabPane,
  ElTable,
  ElTableColumn,
  ElTabs,
  ElConfigProvider,
} from 'element-plus'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
import 'element-plus/dist/index.css'
import './style.css'
import App from './App.vue'
import Home from './Home.vue'
import Catalog from './Catalog.vue'
import Detail from './Detail.vue'
import { session, isAdmin, refreshUser } from './store'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/', component: Home },
    { path: '/collection', component: Catalog },
    { path: '/lost', component: Catalog },
    { path: '/item/:id', component: Detail },
    { path: '/stats', component: () => import('./Stats.vue') },
    { path: '/register', component: () => import('./Register.vue') },
    { path: '/admin', component: () => import('./Admin.vue') },
    { path: '/:pathMatch(.*)*', redirect: '/' },
  ],
  scrollBehavior(to, from, saved) {
    return saved || (to.path === from.path ? false : { top: 0 })
  },
})
router.beforeEach(async (to) => {
  if (sessionStorage.token && (!session.user || to.path === '/admin')) await refreshUser()
  if (to.path === '/admin' && !isAdmin.value) return '/'
  if (to.path === '/register' && session.user) return '/'
})
const app = createApp(App).use(router)
for (const plugin of [
  ElButton,
  ElDialog,
  ElDropdown,
  ElDropdownItem,
  ElDropdownMenu,
  ElEmpty,
  ElImageViewer,
  ElInput,
  ElInputNumber,
  ElLoading,
  ElOption,
  ElPagination,
  ElResult,
  ElSelect,
  ElSwitch,
  ElTabPane,
  ElTable,
  ElTableColumn,
  ElTabs,
])
  app.use(plugin)
app.use(ElConfigProvider, { locale: zhCn }).mount('#app')

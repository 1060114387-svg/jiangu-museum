<script setup>
import { ref, reactive, watch, computed, onMounted, nextTick } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { Search, UserRound, Menu, X, LogOut, Settings2 } from 'lucide-vue-next'
import { api, session, loginOpen, isAdmin, logout, refresh, signIn } from './store'
const router = useRouter(),
  route = useRoute(),
  menu = ref(false),
  search = ref(false),
  term = ref(''),
  input = ref(),
  busy = ref(false)
const form = reactive({ username: '', password: '' })
const links = computed(() => [
  ['/', '首页'],
  ['/collection', '馆藏文物'],
  ['/lost', '流失文物'],
  ['/stats', '数据大屏'],
  ...(isAdmin.value ? [['/admin', '管理中心']] : !session.user ? [['/register', '注册', 'mobile']] : []),
])
watch(
  () => route.fullPath,
  () => {
    menu.value = false
    search.value = false
  },
)
watch(isAdmin, (allowed) => {
  if (!allowed && route.path === '/admin') router.replace('/')
})
watch(loginOpen, (v) => {
  if (!v) {
    form.password = ''
  }
})
onMounted(() => {
  refresh().catch(() => {})
})
async function login() {
  if (busy.value) return
  busy.value = true
  try {
    signIn(await api.post('/login', form))
    loginOpen.value = false
    if (isAdmin.value) router.push('/admin')
    else if (route.path === '/register' || route.path === '/admin') router.replace('/')
  } catch {
  } finally {
    busy.value = false
  }
}
function openLogin() {
  menu.value = false
  loginOpen.value = true
}
function toggleMenu() {
  menu.value = !menu.value
  search.value = false
}
function toggleSearch() {
  menu.value = false
  search.value = !search.value
  nextTick(() => input.value?.focus())
}
function submit() {
  router.push({ path: '/collection', query: { q: term.value.trim() } })
  search.value = false
}
function signOut() {
  logout()
  router.push('/')
}
</script>
<template>
  <header class="top">
    <div class="wrap top-inner">
      <router-link class="brand" to="/">
        <img src="/seal.svg" alt="" />
        <span>
          鉴古文博
          <small>文物管理系统</small>
        </span>
      </router-link>
      <nav :class="{ shown: menu }">
        <router-link
          v-for="[url, label, mode] in links"
          :key="url"
          :to="url"
          :class="{
            'mobile-register': mode === 'mobile',
            active: route.path === url || (url === '/collection' && route.path.startsWith('/item')),
          }"
          @click="menu = false"
        >
          {{ label }}
        </router-link>
      </nav>
      <div class="tools">
        <button aria-label="搜索" class="icon" @click="toggleSearch"><Search :size="21" /></button>
        <i />
        <div v-if="!session.user" class="auth-links">
          <button class="signin" aria-label="登录" @click="openLogin">
            <UserRound :size="19" />
            登录
          </button>
          <router-link to="/register" class="join">注册</router-link>
        </div>
        <el-dropdown v-else trigger="click">
          <button class="signin" :aria-label="session.user.nickname">
            <UserRound :size="19" />
            <span>{{ session.user.nickname }}</span>
          </button>
          <template #dropdown>
            <el-dropdown-menu>
              <el-dropdown-item v-if="isAdmin" @click="router.push('/admin')">
                <Settings2 :size="16" />
                管理中心
              </el-dropdown-item>
              <el-dropdown-item @click="signOut">
                <LogOut :size="16" />
                退出登录
              </el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>
        <button aria-label="菜单" class="icon mobile" @click="toggleMenu">
          <X v-if="menu" />
          <Menu v-else />
        </button>
      </div>
    </div>
    <form v-if="search" @submit.prevent="submit" class="search-bar">
      <div class="wrap">
        <Search />
        <input
          v-model="term"
          ref="input"
          @keydown.esc="search = false"
          placeholder="输入文物名称或档案编号"
          maxlength="80"
        />
        <button>搜索馆藏</button>
        <button type="button" aria-label="关闭" @click="search = false"><X /></button>
      </div>
    </form>
  </header>
  <main><router-view /></main>
  <el-dialog v-model="loginOpen" width="420px" align-center title="账号登录" class="login-dialog">
    <form class="stack" @submit.prevent="login">
      <label>
        用户名
        <el-input
          v-model.trim="form.username"
          placeholder="请输入用户名"
          autocomplete="username"
          size="large"
          required
        />
      </label>
      <label>
        密码
        <el-input
          v-model="form.password"
          placeholder="请输入密码"
          autocomplete="current-password"
          type="password"
          show-password
          size="large"
          required
        />
      </label>
      <el-button type="primary" size="large" native-type="submit" :loading="busy">登录</el-button>
      <p class="auth-switch">
        还没有账号？
        <router-link to="/register" @click="loginOpen = false">注册游客账号</router-link>
      </p>
    </form>
  </el-dialog>
</template>

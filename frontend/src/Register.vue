<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { api, signIn, loginOpen } from './store'

const router = useRouter()
const form = reactive({ username: '', nickname: '', password: '', confirm: '' })
const busy = ref(false)
const error = ref('')
async function register() {
  if (busy.value) return
  const { username, nickname, password, confirm } = form
  if (!/^[a-zA-Z0-9_.-]{3,40}$/.test(username)) {
    error.value = '用户名需为 3 至 40 位字母、数字、点、下划线或短横线'
    return
  }
  if (password.trim().length < 10 || new TextEncoder().encode(password).length > 72) {
    error.value = '密码至少 10 个字符且不超过 72 字节'
    return
  }
  if (password !== confirm) {
    error.value = '两次输入的密码不一致'
    return
  }
  busy.value = true
  try {
    const data = await api.post('/register', { username, nickname, password })
    signIn(data)
    ElMessage.success('注册成功，已登录游客账号')
    await router.replace('/')
  } catch (e) {
    error.value = e.response?.data?.message || '注册失败，请稍后重试'
  } finally {
    busy.value = false
  }
}
</script>
<template>
  <section class="register-page wrap">
    <figure class="register-art">
      <img src="/images/36.webp" alt="清代青釉双耳瓶" />
      <figcaption>清　·　青釉双耳瓶</figcaption>
    </figure>
    <form class="stack register-form" @submit.prevent="register" @input="error = ''">
      <h2>
        <i class="ornament" />
        游客注册
      </h2>
      <label>
        用户名
        <el-input
          v-model.trim="form.username"
          placeholder="3 至 40 位字母、数字或 . _ -"
          size="large"
          autocomplete="username"
          maxlength="40"
          required
        />
      </label>
      <label>
        昵称（选填）
        <el-input
          v-model.trim="form.nickname"
          placeholder="留空将使用用户名"
          size="large"
          autocomplete="nickname"
          maxlength="40"
        />
      </label>
      <label>
        密码
        <el-input
          v-model="form.password"
          placeholder="至少 10 个字符"
          size="large"
          type="password"
          autocomplete="new-password"
          maxlength="72"
          required
          show-password
        />
      </label>
      <label>
        确认密码
        <el-input
          v-model="form.confirm"
          placeholder="请再次输入密码"
          size="large"
          type="password"
          autocomplete="new-password"
          maxlength="72"
          required
          show-password
        />
      </label>
      <p v-if="error" class="form-error" role="alert">{{ error }}</p>
      <el-button native-type="submit" type="primary" size="large" :loading="busy">注册并登录</el-button>
      <p class="auth-switch">
        已有账号？
        <button type="button" @click="loginOpen = true">立即登录</button>
      </p>
    </form>
  </section>
</template>

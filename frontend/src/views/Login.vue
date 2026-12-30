<template>
  <div class="auth-wrap">
    <div class="auth-brand">
      <div class="brand-logo">
        <el-icon :size="30"><GitBranch /></el-icon>
      </div>
      <h1>CodeHub</h1>
      <p>轻量级代码托管与代码评审平台</p>
      <ul class="brand-points">
        <li><el-icon class="pt-icon"><Check /></el-icon>真实 Git 仓库托管，支持 clone / push</li>
        <li><el-icon class="pt-icon"><Check /></el-icon>Pull Request 评审，行级评论与冲突检测</li>
        <li><el-icon class="pt-icon"><Check /></el-icon>仓库级权限控制，私有化部署</li>
      </ul>
    </div>
    <div class="auth-card">
      <el-tabs v-model="tab" stretch>
        <el-tab-pane label="登录" name="login">
          <el-form :model="loginForm" label-width="0" @keyup.enter="doLogin">
            <el-form-item>
              <el-input v-model="loginForm.username" placeholder="用户名" size="large" :prefix-icon="User" />
            </el-form-item>
            <el-form-item>
              <el-input v-model="loginForm.password" type="password" placeholder="密码" size="large" show-password :prefix-icon="Lock" />
            </el-form-item>
            <el-button type="primary" size="large" style="width:100%" :loading="loading" @click="doLogin">登 录</el-button>
          </el-form>
        </el-tab-pane>
        <el-tab-pane label="注册" name="register">
          <el-form :model="regForm" label-width="0" @keyup.enter="doRegister">
            <el-form-item><el-input v-model="regForm.username" placeholder="用户名（字母开头，3-30位）" size="large" :prefix-icon="User" /></el-form-item>
            <el-form-item><el-input v-model="regForm.nickname" placeholder="昵称（可选）" size="large" /></el-form-item>
            <el-form-item><el-input v-model="regForm.email" placeholder="邮箱（可选）" size="large" /></el-form-item>
            <el-form-item><el-input v-model="regForm.password" type="password" placeholder="密码（至少8位）" size="large" show-password :prefix-icon="Lock" /></el-form-item>
            <el-button type="primary" size="large" style="width:100%" :loading="loading" @click="doRegister">注册并登录</el-button>
          </el-form>
        </el-tab-pane>
      </el-tabs>
      <div class="auth-tip muted">演示账号：alice / alice123</div>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import User from '~icons/lucide/user'
import Lock from '~icons/lucide/lock'
import GitBranch from '~icons/lucide/git-branch'
import Check from '~icons/lucide/check'
import api from '../api'
import { useUserStore } from '../stores/user'

const router = useRouter()
const store = useUserStore()
const tab = ref('login')
const loading = ref(false)
const loginForm = reactive({ username: '', password: '' })
const regForm = reactive({ username: '', password: '', nickname: '', email: '' })
const USERNAME_RE = /^[a-zA-Z][a-zA-Z0-9_-]{2,29}$/
const EMAIL_RE = /^[^\s@]+@[^\s@]+\.[^\s@]+$/

async function doLogin() {
  if (!loginForm.username || !loginForm.password) return ElMessage.warning('请输入用户名和密码')
  loading.value = true
  try {
    const data = await api.post('/auth/login', loginForm)
    store.setLogin(data)
    router.push('/')
  } finally { loading.value = false }
}

async function doRegister() {
  if (!USERNAME_RE.test(regForm.username)) {
    return ElMessage.warning('用户名需以字母开头，3-30位字母/数字/下划线/中划线')
  }
  if (!regForm.password || regForm.password.length < 8 || regForm.password.length > 64) {
    return ElMessage.warning('密码长度需为 8-64 位')
  }
  if (regForm.email && !EMAIL_RE.test(regForm.email)) {
    return ElMessage.warning('邮箱格式不正确')
  }
  if (regForm.nickname && regForm.nickname.length > 50) {
    return ElMessage.warning('昵称最长 50 个字符')
  }
  loading.value = true
  try {
    const data = await api.post('/auth/register', regForm)
    store.setLogin(data)
    router.push('/')
  } finally { loading.value = false }
}
</script>

<style scoped>
.auth-wrap {
  min-height: calc(100vh - 52px); display: flex; align-items: center; justify-content: center; gap: 72px;
  padding: 40px 24px; flex-wrap: wrap;
  background: radial-gradient(1000px 500px at 15% 20%, rgba(var(--primary-rgb), .20), transparent 60%),
              radial-gradient(800px 400px at 85% 80%, rgba(var(--primary-bright-rgb), .10), transparent 60%),
              var(--bg);
}
.auth-brand { color: var(--text); max-width: 380px; }
.brand-logo {
  width: 56px; height: 56px; border-radius: var(--radius-xxl); color: #fff;
  display: flex; align-items: center; justify-content: center; margin-bottom: 18px;
  background:
    radial-gradient(120% 90% at 85% 115%, rgba(153, 246, 228, .5), transparent 55%),
    linear-gradient(145deg, #7ff0e0 0%, #2bb8a8 45%, #0f7d72 100%);
  box-shadow:
    inset 0 1px 0 rgba(255, 255, 255, .35), inset 0 -2px 0 rgba(0, 0, 0, .28),
    0 0 0 1px rgba(255, 255, 255, .08), 0 8px 32px rgba(13, 129, 117, .45);
}
.brand-logo :deep(svg) { filter: drop-shadow(0 1px 2px rgba(0, 0, 0, .35)); }
.brand-logo :deep(svg [stroke-width]) { stroke-width: 2; }
.auth-brand h1 { margin: 0 0 8px; font-size: 36px; letter-spacing: .5px; }
.auth-brand p { margin: 0 0 24px; font-size: 16px; opacity: .75; }
.brand-points { list-style: none; padding: 0; margin: 0; }
.brand-points li { display: flex; align-items: center; gap: 8px; padding: 7px 0; opacity: .8; font-size: 14px; }
.pt-icon { color: var(--primary-bright); flex-shrink: 0; }
.auth-card {
  width: 400px; border: 1px solid var(--border-bright); border-radius: var(--radius-xxl);
  background: var(--card);
  padding: 28px 28px 18px;
  box-shadow: inset 0 1px 0 rgba(255, 255, 255, .06), 0 24px 80px rgba(0, 0, 0, .55);
  backdrop-filter: blur(12px);
}
.auth-tip { text-align: center; margin-top: 14px; }
</style>
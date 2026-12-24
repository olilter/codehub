<template>
  <div class="auth-wrap">
    <div class="auth-brand">
      <div class="brand-logo">
        <el-icon :size="30"><Connection /></el-icon>
      </div>
      <h1>CodeHub</h1>
      <p>轻量级代码托管与代码评审平台</p>
      <ul class="brand-points">
        <li>真实 Git 仓库托管，支持 clone / push</li>
        <li>Pull Request 评审，行级评论与冲突检测</li>
        <li>仓库级权限控制，私有化部署</li>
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
            <el-form-item><el-input v-model="regForm.password" type="password" placeholder="密码（至少6位）" size="large" show-password :prefix-icon="Lock" /></el-form-item>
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
import { User, Lock, Connection } from '@element-plus/icons-vue'
import api from '../api'
import { useUserStore } from '../stores/user'

const router = useRouter()
const store = useUserStore()
const tab = ref('login')
const loading = ref(false)
const loginForm = reactive({ username: '', password: '' })
const regForm = reactive({ username: '', password: '', nickname: '', email: '' })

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
  if (!regForm.username || !regForm.password) return ElMessage.warning('请输入用户名和密码')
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
  background: radial-gradient(1000px 500px at 15% 20%, rgba(99, 102, 241, .22), transparent 60%),
              radial-gradient(800px 400px at 85% 80%, rgba(34, 211, 238, .12), transparent 60%),
              #0b0e14;
}
.auth-brand { color: #fff; max-width: 380px; }
.brand-logo {
  width: 56px; height: 56px; border-radius: 14px; background: linear-gradient(135deg, #6366f1, #22d3ee);
  display: flex; align-items: center; justify-content: center; margin-bottom: 18px;
  box-shadow: 0 8px 32px rgba(99, 102, 241, .4);
}
.auth-brand h1 { margin: 0 0 8px; font-size: 36px; letter-spacing: .5px; }
.auth-brand p { margin: 0 0 24px; font-size: 16px; opacity: .75; }
.brand-points { list-style: none; padding: 0; margin: 0; }
.brand-points li { padding: 7px 0 7px 24px; position: relative; opacity: .8; font-size: 14px; }
.brand-points li::before { content: "✓"; position: absolute; left: 0; font-weight: 700; color: #22d3ee; }
.auth-card {
  width: 400px; background: rgba(19, 23, 34, .85); border: 1px solid #2c3547; border-radius: 14px;
  padding: 28px 28px 18px; box-shadow: 0 24px 80px rgba(0, 0, 0, .55); backdrop-filter: blur(12px);
}
.auth-tip { text-align: center; margin-top: 14px; }
</style>
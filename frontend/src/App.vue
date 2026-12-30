<template>
  <div>
    <header class="topbar">
      <div class="topbar-inner">
        <router-link to="/" class="logo">
          <span class="logo-mark"><el-icon :size="16"><GitBranch /></el-icon></span>
          CodeHub
        </router-link>
        <span class="slogan">轻量级代码托管与代码评审平台</span>
        <div class="spacer"></div>
        <router-link v-if="store.loggedIn" to="/coach" class="guide-link" aria-label="Git 教练" title="Git 教练">
          <el-icon :size="15"><GraduationCap /></el-icon>
          <span>Git 教练</span>
        </router-link>
        <router-link to="/guide" class="guide-link" aria-label="新手指引" title="新手指引">
          <el-icon :size="15"><CircleHelp /></el-icon>
          <span>新手指引</span>
        </router-link>
        <template v-if="store.loggedIn">
          <router-link to="/repos/new" aria-label="新建仓库" title="新建仓库">
            <el-button size="small" type="primary" :icon="Plus"><span class="btn-label">新建仓库</span></el-button>
          </router-link>
          <router-link to="/notifications" class="notif-link" title="站内通知">
            <span class="sr-only">站内通知</span>
            <el-badge :value="store.unread" :hidden="!store.unread" :max="99">
              <el-icon :size="18"><Bell /></el-icon>
            </el-badge>
          </router-link>
          <el-dropdown @command="onCommand">
            <span class="user-chip">
              <Avatar :name="store.user?.nickname || store.user?.username" :size="26" />
              <span class="user-name">{{ store.user?.nickname }}</span>
              <el-icon :size="12"><ChevronDown /></el-icon>
            </span>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item disabled>@{{ store.user?.username }}</el-dropdown-item>
                <el-dropdown-item command="logout" divided>退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </template>
        <router-link v-else to="/login"><el-button size="small">登录</el-button></router-link>
      </div>
    </header>
    <main class="app-main">
      <router-view />
    </main>
  </div>
</template>

<script setup>
import { onMounted } from 'vue'
import { useRouter } from 'vue-router'
import ChevronDown from '~icons/lucide/chevron-down'
import GitBranch from '~icons/lucide/git-branch'
import Bell from '~icons/lucide/bell'
import Plus from '~icons/lucide/plus'
import CircleHelp from '~icons/lucide/circle-help'
import GraduationCap from '~icons/lucide/graduation-cap'
import { useUserStore } from './stores/user'
import Avatar from './components/Avatar.vue'

const store = useUserStore()
const router = useRouter()

function onCommand(cmd) {
  if (cmd === 'logout') {
    store.logout()
    router.push('/login')
  }
}

onMounted(() => {
  store.refreshUnread()
  setInterval(() => store.refreshUnread(), 30000)
})
</script>

<style scoped>
.topbar { background: rgba(10, 11, 13, .88); backdrop-filter: blur(12px); color: var(--text); position: sticky; top: 0; z-index: 100; border-bottom: 1px solid var(--border); }
.topbar-inner { max-width: 1140px; margin: 0 auto; padding: 9px 16px; display: flex; align-items: center; gap: 14px; }
.logo { color: var(--text); font-weight: 700; font-size: 17px; display: flex; align-items: center; gap: 8px; white-space: nowrap; }
.logo:hover { color: var(--text); }
.logo-mark {
  width: 28px; height: 28px; border-radius: var(--radius-md); display: flex; align-items: center; justify-content: center;
  color: #fff;
  background:
    radial-gradient(120% 90% at 85% 115%, rgba(153, 246, 228, .5), transparent 55%),
    linear-gradient(145deg, #7ff0e0 0%, #2bb8a8 45%, #0f7d72 100%);
  box-shadow:
    inset 0 1px 0 rgba(255, 255, 255, .35), inset 0 -1px 0 rgba(0, 0, 0, .28),
    0 0 0 1px rgba(255, 255, 255, .07), 0 2px 8px rgba(13, 129, 117, .45);
}
.logo-mark :deep(svg) { filter: drop-shadow(0 1px 1px rgba(0, 0, 0, .35)); }
.logo-mark :deep(svg [stroke-width]) { stroke-width: 2.2; }
.slogan { color: var(--muted); font-size: 12px; }
.notif-link { color: var(--muted); display: flex; align-items: center; padding: 4px; }
.notif-link:hover { color: var(--text); }
.guide-link { color: var(--muted); display: flex; align-items: center; gap: 5px; font-size: 13px; padding: 4px 8px; border-radius: var(--radius-md); white-space: nowrap; }
.guide-link:hover { color: var(--primary-bright); background: rgba(var(--primary-rgb), .14); }
.user-chip { color: var(--text); cursor: pointer; display: flex; align-items: center; gap: 7px; padding: 3px 6px; border-radius: var(--radius-md); white-space: nowrap; }
.user-chip:hover { background: rgba(255, 255, 255, .07); }
.user-name { font-size: 13px; }
/* 窄屏收起次要文字，只保留图标与主操作，避免顶栏撑出横向滚动 */
@media (max-width: 720px) {
  .topbar-inner { gap: 8px; padding: 8px 12px; }
  .slogan, .guide-link span, .btn-label, .user-name { display: none; }
  .guide-link { padding: 6px; }
  .logo { font-size: 16px; gap: 6px; }
}
@media (max-width: 380px) {
  .topbar-inner { gap: 6px; padding: 8px 10px; }
  .logo { font-size: 15px; }
}
</style>
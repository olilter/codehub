import { createRouter, createWebHistory } from 'vue-router'

const routes = [
  { path: '/login', component: () => import('../views/Login.vue') },
  { path: '/', component: () => import('../views/Dashboard.vue') },
  { path: '/repos/new', component: () => import('../views/RepoCreate.vue') },
  { path: '/notifications', component: () => import('../views/Notifications.vue') },
  { path: '/guide', component: () => import('../views/Guide.vue') },
  { path: '/coach', component: () => import('../views/Coach.vue') },
  {
    path: '/repo/:repoId',
    component: () => import('../views/RepoLayout.vue'),
    children: [
      { path: '', redirect: to => `/repo/${to.params.repoId}/code` },
      { path: 'code', component: () => import('../views/repo/CodeView.vue') },
      { path: 'commits', component: () => import('../views/repo/CommitsView.vue') },
      { path: 'commit/:sha', component: () => import('../views/repo/CommitDetail.vue') },
      { path: 'branches', component: () => import('../views/repo/BranchesView.vue') },
      { path: 'graph', component: () => import('../views/repo/GraphWorkbench.vue') },
      { path: 'prs', component: () => import('../views/repo/PrList.vue') },
      { path: 'pr/new', component: () => import('../views/repo/PrCreate.vue') },
      { path: 'pr/:prId', component: () => import('../views/repo/PrDetail.vue') },
      { path: 'issues', component: () => import('../views/repo/IssueList.vue') },
      { path: 'issue/:issueId', component: () => import('../views/repo/IssueDetail.vue') },
      { path: 'members', component: () => import('../views/repo/MembersView.vue') },
      { path: 'stats', component: () => import('../views/repo/StatsView.vue') },
      { path: 'logs', component: () => import('../views/repo/LogsView.vue') },
      { path: 'settings', component: () => import('../views/repo/SettingsView.vue') }
    ]
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior(to) {
    if (to.hash) return { el: to.hash, behavior: 'smooth' }
    return { top: 0 }
  }
})

router.beforeEach((to) => {
  const token = localStorage.getItem('token')
  const publicPaths = ['/login', '/guide']
  if (!token && !publicPaths.includes(to.path)) {
    // 公开仓库浏览允许匿名，其余页面要求登录
    if (!to.path.startsWith('/repo/')) return '/login'
  }
  return true
})

export default router
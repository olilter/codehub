import axios from 'axios'
import { ElMessage } from 'element-plus'
import router from '../router'
import { useUserStore } from '../stores/user'

const api = axios.create({ baseURL: '/api', timeout: 30000 })

api.interceptors.request.use(config => {
  const token = localStorage.getItem('token')
  if (token) config.headers.Authorization = `Bearer ${token}`
  return config
})

function forceLogout() {
  try { useUserStore().logout() } catch (e) { /* pinia 未就绪时兜底清本地存储 */ }
  localStorage.removeItem('token')
  localStorage.removeItem('user')
  router.push('/login')
}

api.interceptors.response.use(
  res => {
    const body = res.data
    if (body.code !== 0) {
      ElMessage.error(body.message || '请求失败')
      if (body.code === 401) forceLogout()
      return Promise.reject(new Error(body.message))
    }
    return body.data
  },
  err => {
    const msg = err.response?.data?.message || err.message || '网络错误'
    ElMessage.error(msg)
    if (err.response?.status === 401) forceLogout()
    return Promise.reject(err)
  }
)

export default api

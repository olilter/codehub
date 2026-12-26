// 统一时间展示：列表用相对时间（悬停 title 显示完整时间），详情用绝对时间
// 兼容两种后端格式：ISO 字符串（业务表）与毫秒时间戳（JGit 提交时间）
function pad(n) { return String(n).padStart(2, '0') }

export function fmtTime(t) {
  if (t == null || t === '') return ''
  const d = new Date(t)
  if (isNaN(d.getTime())) return ''
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())} ${pad(d.getHours())}:${pad(d.getMinutes())}`
}

export function timeAgo(t) {
  if (!t) return ''
  const diff = Date.now() - new Date(t).getTime()
  if (diff < 60e3) return '刚刚'
  if (diff < 3600e3) return Math.floor(diff / 60e3) + ' 分钟前'
  if (diff < 86400e3) return Math.floor(diff / 3600e3) + ' 小时前'
  if (diff < 30 * 86400e3) return Math.floor(diff / 86400e3) + ' 天前'
  return fmtTime(t).slice(0, 10)
}

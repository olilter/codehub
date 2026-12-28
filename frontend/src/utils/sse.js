// SSE 客户端：用 fetch + ReadableStream 而非 EventSource，
// 因为 EventSource 无法携带 Authorization 头（平台鉴权是 Bearer JWT）
export async function streamSSE(url, { onEvent, signal, method = 'GET', body } = {}) {
  const token = localStorage.getItem('token')
  const headers = token ? { Authorization: `Bearer ${token}` } : {}
  if (body !== undefined) headers['Content-Type'] = 'application/json'
  const res = await fetch(url, {
    method,
    headers,
    body: body !== undefined ? JSON.stringify(body) : undefined,
    signal
  })
  if (!res.ok) {
    let msg = `请求失败 (${res.status})`
    try {
      const body = await res.json()
      msg = body.message || msg
    } catch (e) { /* 非 JSON 错误体，保留默认提示 */ }
    throw new Error(msg)
  }
  // 平台约定：业务错误走 HTTP 200 + Result.code（如 400/401/409），不是 SSE 流
  const ct = res.headers.get('content-type') || ''
  if (ct.includes('application/json')) {
    const j = await res.json()
    if (j.code !== 0) throw new Error(j.message || `请求失败 (${j.code})`)
    return
  }
  const reader = res.body.getReader()
  const decoder = new TextDecoder()
  let buffer = ''
  for (;;) {
    const { done, value } = await reader.read()
    if (done) break
    buffer += decoder.decode(value, { stream: true })
    let idx
    while ((idx = buffer.indexOf('\n\n')) >= 0) {
      const frame = buffer.slice(0, idx)
      buffer = buffer.slice(idx + 2)
      let event = 'message'
      const dataLines = []
      for (const line of frame.split('\n')) {
        if (line.startsWith('event:')) event = line.slice(6).trim()
        else if (line.startsWith('data:')) dataLines.push(line.slice(5).replace(/^ /, ''))
      }
      if (!dataLines.length) continue
      let data = dataLines.join('\n')
      try { data = JSON.parse(data) } catch (e) { /* 保留原始字符串 */ }
      if (onEvent) onEvent(event, data)
    }
  }
}
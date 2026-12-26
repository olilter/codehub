/* 共用星空背景：闪烁星点 + 偶发流星，ResizeObserver 自适应容器
   opts.drift：星场整体慢速视差漂移；opts.lively：更深的闪烁/更密的流星（全屏深空用） */
export function startStarSky(cv, shell, opts = {}) {
  if (!cv || !shell) return () => {}
  const ctx = cv.getContext('2d')
  const dpr = Math.min(window.devicePixelRatio || 1, 2)
  let W = 0, H = 0, stars = [], shoot = null, nextShoot = 0
  let raf = 0
  const resize = () => {
    W = shell.clientWidth
    H = shell.clientHeight
    cv.width = W * dpr
    cv.height = H * dpr
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0)
    stars = Array.from({ length: Math.max(60, Math.round(W * H / 4200)) }, () => ({
      x: Math.random() * W, y: Math.random() * H,
      r: Math.random() * 1.1 + 0.3,
      p: Math.random() * Math.PI * 2,
      s: Math.random() * (opts.lively ? 1.8 : 1.5) + (opts.lively ? 0.8 : 0.4),
      tint: Math.random() < 0.12 ? '#9be8ff' : (Math.random() < 0.06 ? '#c4b5fd' : '#e8f0ff')
    }))
  }
  resize()
  const ro = new ResizeObserver(resize)
  ro.observe(shell)
  const reduced = matchMedia('(prefers-reduced-motion: reduce)').matches
  const draw = t => {
    ctx.clearRect(0, 0, W, H)
    const ox = opts.drift ? (t * 0.0032) % W : 0
    const oy = opts.drift ? (t * 0.0011) % H : 0
    for (const st of stars) {
      const tw = 0.5 + 0.5 * Math.sin(t / 1000 * st.s + st.p)
      const a = reduced ? 0.65 : (opts.lively ? 0.1 + 0.85 * tw : 0.3 + 0.5 * tw)
      const x = (st.x + ox) % W, y = (st.y + oy) % H
      const rr = opts.lively && st.r > 1.15 ? st.r * (1 + 0.3 * tw) : st.r
      ctx.globalAlpha = a
      ctx.fillStyle = st.tint
      ctx.beginPath()
      ctx.arc(x, y, rr, 0, 6.283)
      ctx.fill()
      if (st.r > 1.15) {
        ctx.globalAlpha = a * (opts.lively ? 0.5 : 0.35)
        ctx.fillRect(x - rr * 3, y - 0.3, rr * 6, 0.6)
        ctx.fillRect(x - 0.3, y - rr * 3, 0.6, rr * 6)
      }
    }
    if (!reduced) {
      if (!shoot && t > nextShoot) {
        shoot = {
          x: W * 0.25 + Math.random() * W * 0.65, y: Math.random() * H * 0.35,
          vx: -(4 + Math.random() * 3), vy: 2 + Math.random() * 1.5, life: 1
        }
      }
      if (shoot) {
        shoot.x += shoot.vx
        shoot.y += shoot.vy
        shoot.life -= 0.016
        const tailK = opts.lively ? 16 : 12
        const tailX = shoot.x - shoot.vx * tailK, tailY = shoot.y - shoot.vy * tailK
        const g = ctx.createLinearGradient(shoot.x, shoot.y, tailX, tailY)
        g.addColorStop(0, `rgba(230,240,255,${Math.max(shoot.life, 0)})`)
        g.addColorStop(1, 'rgba(230,240,255,0)')
        ctx.globalAlpha = 1
        ctx.strokeStyle = g
        ctx.lineWidth = opts.lively ? 1.8 : 1.4
        ctx.beginPath()
        ctx.moveTo(shoot.x, shoot.y)
        ctx.lineTo(tailX, tailY)
        ctx.stroke()
        if (shoot.life <= 0 || shoot.x < -80 || shoot.y > H + 80) {
          shoot = null
          nextShoot = t + (opts.lively ? 2200 + Math.random() * 2600 : 4000 + Math.random() * 6000)
        }
      }
      raf = requestAnimationFrame(draw)
    }
    ctx.globalAlpha = 1
  }
  raf = requestAnimationFrame(draw)
  return () => { cancelAnimationFrame(raf); ro.disconnect() }
}

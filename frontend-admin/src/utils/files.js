/** 管理端与 API 分端口时，静态资源需指向后端源站 */
export function resolveFileUrl(p) {
  if (p == null || p === '') return ''
  const s = String(p).trim()
  if (/^https?:\/\//i.test(s)) return s
  const path = s.startsWith('/') ? s : '/' + s
  if (path.startsWith('/files/')) {
    if (import.meta.env.DEV) {
      return `${import.meta.env.VITE_API_ORIGIN || 'http://127.0.0.1:8080'}${path}`
    }
    return path
  }
  return path
}

export function isVideoUrl(u) {
  if (!u) return false
  const base = String(u).split('?')[0].toLowerCase()
  return /\.(mp4|mov|webm|m4v)$/.test(base)
}

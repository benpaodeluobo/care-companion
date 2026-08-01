/**
 * 统一展示后端日期：支持 ISO 字符串、yyyy-MM-dd HH:mm:ss、Jackson 数组 [y,M,d,h,m,s]。
 */
export function formatDateTime(val) {
  if (val == null || val === '') return '—'
  if (typeof val === 'string') {
    const s = val.trim()
    if (!s) return '—'
    if (s.includes('T')) {
      return s.replace('T', ' ').replace(/\.\d{3}Z?$/, '').slice(0, 19)
    }
    return s.length >= 19 ? s.slice(0, 19) : s
  }
  if (Array.isArray(val) && val.length >= 3) {
    const y = val[0]
    const m = val[1] ?? 1
    const d = val[2] ?? 1
    const h = val[3] ?? 0
    const mi = val[4] ?? 0
    const sec = val[5] ?? 0
    const pad = (n) => String(n).padStart(2, '0')
    return `${y}-${pad(m)}-${pad(d)} ${pad(h)}:${pad(mi)}:${pad(sec)}`
  }
  return String(val)
}

export function formatDate(val) {
  const s = formatDateTime(val)
  if (s === '—') return s
  return s.slice(0, 10)
}

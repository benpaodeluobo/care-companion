const { baseURL } = require('./config.js')

/** 将后端返回的相对路径或对象转为可请求的完整 URL（与后端 FileUpload 一致） */
function fileFull(u) {
  if (u == null || u === '') return ''
  const raw = typeof u === 'object' && u !== null && 'url' in u ? u.url : u
  const s = typeof raw === 'string' ? raw : String(raw)
  if (!s || s === 'undefined' || s === 'null') return ''
  if (/^https?:\/\//i.test(s)) return s
  return baseURL.replace(/\/$/, '') + (s.startsWith('/') ? s : '/' + s)
}

/** 服务封面：无图时用本地 tab 图标轮换，避免白块 */
const PLACEHOLDER_COVERS = [
  '/assets/tab-home.png',
  '/assets/tab-coupon.png',
  '/assets/tab-order.png',
  '/assets/tab-mine.png'
]

function serviceCoverUrl(coverUrl, index) {
  const full = fileFull(coverUrl)
  if (full) return full
  return PLACEHOLDER_COVERS[(index || 0) % PLACEHOLDER_COVERS.length]
}

module.exports = {
  fileFull,
  serviceCoverUrl
}

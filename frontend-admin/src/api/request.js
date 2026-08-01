import axios from 'axios'
import { ElMessage } from 'element-plus'
import { useUserStore } from '../stores/user'

const request = axios.create({ baseURL: '/api', timeout: 30000 })
//axios 拦截器自动在 Header 里加上 Bearer + token
request.interceptors.request.use((config) => {
  const t = localStorage.getItem('admin_token')
  if (t) config.headers.Authorization = `Bearer ${t}`
  return config
})

request.interceptors.response.use(
  (res) => {
    const d = res.data
    if (d.code !== 0) {
      ElMessage.error(d.message || '请求失败')
      return Promise.reject(new Error(d.message))
    }
    return d.data
  },
  (err) => {
    const status = err.response?.status
    const msg = err.response?.data?.message
    if (status === 401) {
      const s = useUserStore()
      s.setToken('')
      s.clearProfile()
      ElMessage.error(msg || '登录已失效，请重新登录')
      if (window.location.pathname !== '/login') window.location.href = '/login'
      return Promise.reject(err)
    }
    if (status === 403) {
      ElMessage.error(msg || '无权限访问')
      return Promise.reject(err)
    }
    ElMessage.error(msg || '网络错误')
    return Promise.reject(err)
  }
)

export default request

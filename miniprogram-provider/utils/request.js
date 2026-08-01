const { baseURL } = require('./config.js')

function qs(data) {
  if (!data) return ''
  const parts = Object.keys(data)
    .filter((k) => data[k] !== undefined && data[k] !== null && data[k] !== '')
    .map((k) => encodeURIComponent(k) + '=' + encodeURIComponent(data[k]))
  return parts.length ? '?' + parts.join('&') : ''
}

function tokenHeader() {
  const raw = wx.getStorageSync('pv_token')
  const t = typeof raw === 'string' ? raw.trim() : ''
  if (!t) return { 'Content-Type': 'application/json' }
  return {
    'Content-Type': 'application/json',
    Authorization: 'Bearer ' + t,
    'X-Access-Token': t
  }
}

function request(method, url, data) {
  const isGet = method === 'GET'
  return new Promise((resolve, reject) => {
    wx.request({
      url: baseURL + url + (isGet ? qs(data) : ''),
      method,
      data: isGet ? undefined : data,
      header: tokenHeader(),
      success(res) {
        const body = res.data
        const isAuthPath = url.indexOf('/provider/auth/') !== -1 || url.indexOf('/client/auth/') !== -1
        if (res.statusCode === 401 || res.statusCode === 403) {
          const msg = (body && body.message) || (res.statusCode === 401 ? '登录已失效' : '无权限')
          wx.removeStorageSync('pv_token')
          if (!isAuthPath) {
            wx.showToast({ title: msg, icon: 'none' })
            setTimeout(() => wx.reLaunch({ url: '/pages/login/login' }), 400)
          }
          reject(res)
          return
        }
        if (res.statusCode !== 200) {
          wx.showToast({ title: 'HTTP ' + res.statusCode, icon: 'none' })
          reject(res)
          return
        }
        if (body.code !== 0) {
          wx.showToast({ title: body.message || '失败', icon: 'none' })
          reject(body)
          return
        }
        resolve(body.data)
      },
      fail: reject
    })
  })
}

function uploadFile(url, filePath, name = 'file') {
  const raw = wx.getStorageSync('pv_token')
  const t = typeof raw === 'string' ? raw.trim() : ''
  const authHeader = t
    ? { Authorization: 'Bearer ' + t, 'X-Access-Token': t }
    : {}
  return new Promise((resolve, reject) => {
    wx.uploadFile({
      url: baseURL + url,
      filePath,
      name,
      header: authHeader,
      success(res) {
        let body
        try {
          body = typeof res.data === 'string' ? JSON.parse(res.data) : res.data
        } catch (e) {
          body = null
        }
        if (res.statusCode === 401 || res.statusCode === 403) {
          const msg = (body && body.message) || (res.statusCode === 401 ? '登录已失效' : '无权限')
          wx.removeStorageSync('pv_token')
          wx.showToast({ title: msg, icon: 'none' })
          setTimeout(() => wx.reLaunch({ url: '/pages/login/login' }), 400)
          reject(res)
          return
        }
        if (res.statusCode !== 200) {
          wx.showToast({ title: 'HTTP ' + res.statusCode, icon: 'none' })
          reject(res)
          return
        }
        if (!body) {
          wx.showToast({ title: '响应解析失败', icon: 'none' })
          reject(new Error('parse'))
          return
        }
        if (body.code !== 0) {
          wx.showToast({ title: body.message || '失败', icon: 'none' })
          reject(body)
          return
        }
        resolve(body.data)
      },
      fail: reject
    })
  })
}

module.exports = {
  get: (url, params) => request('GET', url, params),
  post: (url, body) => request('POST', url, body),
  uploadFile
}

const { baseURL } = require('./config.js')

function qs(data) {
  if (!data) return ''
  const parts = Object.keys(data)
    .filter((k) => data[k] !== undefined && data[k] !== null && data[k] !== '')
    .map((k) => encodeURIComponent(k) + '=' + encodeURIComponent(data[k]))
  return parts.length ? '?' + parts.join('&') : ''
}

function request(method, url, data) {
  const token = wx.getStorageSync('user_token')
  const isGet = method === 'GET'
  return new Promise((resolve, reject) => {
    wx.request({
      url: baseURL + url + (isGet ? qs(data) : ''),
      method,
      data: isGet ? undefined : data,
      header: {
        'Content-Type': 'application/json',
        Authorization: token ? 'Bearer ' + token : ''
      },
      success(res) {
        const body = res.data
        if (res.statusCode === 401 || res.statusCode === 403) {
          const msg = (body && body.message) || (res.statusCode === 401 ? '登录已失效' : '无权限')
          wx.removeStorageSync('user_token')
          wx.showToast({ title: msg, icon: 'none' })
          setTimeout(() => {
            wx.reLaunch({ url: '/pages/login/login' })
          }, 400)
          reject(res)
          return
        }
        if (res.statusCode !== 200) {
          wx.showToast({ title: 'HTTP ' + res.statusCode, icon: 'none' })
          reject(res)
          return
        }
        if (body.code !== 0) {
          wx.showToast({ title: body.message || '请求失败', icon: 'none' })
          reject(body)
          return
        }
        resolve(body.data)
      },
      fail(err) {
        wx.showToast({ title: '网络错误', icon: 'none' })
        reject(err)
      }
    })
  })
}

function uploadFile(url, filePath, name = 'file') {
  const token = wx.getStorageSync('user_token')
  const authHeader = token ? { Authorization: 'Bearer ' + token } : {}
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
          wx.removeStorageSync('user_token')
          wx.showToast({ title: '登录已失效', icon: 'none' })
          setTimeout(() => wx.reLaunch({ url: '/pages/login/login' }), 400)
          reject(res)
          return
        }
        if (res.statusCode !== 200 || !body) {
          wx.showToast({ title: '上传失败', icon: 'none' })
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

module.exports = {
  get: (url, params) => request('GET', url, params),
  post: (url, body) => request('POST', url, body),
  put: (url, body) => request('PUT', url, body),
  uploadFile
}

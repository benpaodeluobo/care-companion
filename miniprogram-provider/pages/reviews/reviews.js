const req = require('../../utils/request.js')

Page({
  data: { list: [] },
  onShow() {
    if (!wx.getStorageSync('pv_token')) {
      wx.reLaunch({ url: '/pages/login/login' })
      return
    }
    this.load()
  },
  async load() {
    try {
      const d = await req.get('/provider/review/page', { page: 1, size: 50 })
      this.setData({ list: d.records || [] })
    } catch (_) {}
  }
})

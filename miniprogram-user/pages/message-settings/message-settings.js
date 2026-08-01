const KEY_ORDER = 'user_setting_notify'
const KEY_MARKETING = 'user_setting_marketing'

Page({
  data: {
    notifyOrder: true,
    notifyMarketing: true
  },
  onShow() {
    if (!wx.getStorageSync('user_token')) {
      wx.redirectTo({ url: '/pages/login/login' })
      return
    }
    const o = wx.getStorageSync(KEY_ORDER)
    const m = wx.getStorageSync(KEY_MARKETING)
    this.setData({
      notifyOrder: o !== '0',
      notifyMarketing: m !== '0'
    })
  },
  onOrderNotify(e) {
    const on = !!e.detail.value
    wx.setStorageSync(KEY_ORDER, on ? '1' : '0')
    this.setData({ notifyOrder: on })
  },
  onMarketing(e) {
    const on = !!e.detail.value
    wx.setStorageSync(KEY_MARKETING, on ? '1' : '0')
    this.setData({ notifyMarketing: on })
  }
})

const KEY_NICK = 'user_privacy_show_nickname'
const KEY_ANA = 'user_privacy_analytics'

Page({
  data: {
    showNicknameToProvider: true,
    analyticsOk: false
  },
  onShow() {
    if (!wx.getStorageSync('user_token')) {
      wx.redirectTo({ url: '/pages/login/login' })
      return
    }
    const n = wx.getStorageSync(KEY_NICK)
    const a = wx.getStorageSync(KEY_ANA)
    this.setData({
      showNicknameToProvider: n !== '0',
      analyticsOk: a === '1'
    })
  },
  onNick(e) {
    const on = !!e.detail.value
    wx.setStorageSync(KEY_NICK, on ? '1' : '0')
    this.setData({ showNicknameToProvider: on })
  },
  onAnalytics(e) {
    const on = !!e.detail.value
    wx.setStorageSync(KEY_ANA, on ? '1' : '0')
    this.setData({ analyticsOk: on })
  },
  showAgreement() {
    wx.showModal({
      title: '用户服务协议（摘要）',
      content: '您使用本小程序预约陪诊服务时，应如实填写订单信息并遵守平台规则；禁止恶意下单、虚假信息等。完整协议以平台公示为准。',
      showCancel: false
    })
  },
  showPrivacyFull() {
    wx.showModal({
      title: '隐私保护说明',
      content: '我们按合法、正当、必要原则处理个人信息，用于注册登录、订单履约、客服与安全保障。未经您同意，不向无关第三方出售个人信息。您可申请注销或联系客服处理相关请求。',
      showCancel: false
    })
  }
})

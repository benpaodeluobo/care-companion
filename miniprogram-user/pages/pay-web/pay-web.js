const req = require('../../utils/request.js')

Page({
  data: {
    url: '',
    orderId: 0,
    checking: false
  },
  _pollTimer: null,
  _pollLeft: 0,
  onLoad(query) {
    const url = query.url ? decodeURIComponent(query.url) : ''
    const orderId = Number(query.orderId || 0)
    if (!url) {
      wx.showToast({ title: '支付地址无效', icon: 'none' })
      setTimeout(() => wx.navigateBack({ delta: 1 }), 600)
      return
    }
    this.setData({ url, orderId })
  },
  onShow() {
    this.startAutoCheck()
  },
  onHide() {
    this.stopAutoCheck()
  },
  onUnload() {
    this.stopAutoCheck()
  },
  startAutoCheck() {
    if (!this.data.orderId || this._pollTimer) return
    // 最多轮询约 2 分钟，适配支付页切回小程序的延迟
    this._pollLeft = 40
    this._pollTimer = setInterval(async () => {
      if (this._pollLeft <= 0) {
        this.stopAutoCheck()
        return
      }
      this._pollLeft -= 1
      const ok = await this.checkPaidAndRedirect(false)
      if (ok) this.stopAutoCheck()
    }, 3000)
  },
  stopAutoCheck() {
    if (this._pollTimer) {
      clearInterval(this._pollTimer)
      this._pollTimer = null
    }
  },
  async checkPaidAndRedirect(showPendingTip) {
    const d = await req.get('/client/order/' + this.data.orderId)
    const o = d && d.order
    if (o && Number(o.payStatus) === 1) {
      wx.showModal({
        title: '支付成功',
        content: '将自动跳转到订单列表并刷新状态。',
        showCancel: false,
        success: () => {
          wx.setStorageSync('user_orders_tab', 2)
          wx.switchTab({ url: '/pages/orders/orders' })
        }
      })
      return true
    }
    if (showPendingTip) {
      wx.showModal({
        title: '状态未更新',
        content: '暂未查询到支付成功，请稍等 2-3 秒后再试。',
        showCancel: false
      })
    }
    return false
  },
  async confirmPaid() {
    if (this.data.checking) return
    if (!this.data.orderId) {
      wx.showToast({ title: '订单号缺失，请返回重试', icon: 'none' })
      return
    }
    this.setData({ checking: true })
    try {
      await this.checkPaidAndRedirect(true)
    } catch (_) {
      wx.showToast({ title: '查询订单失败，请重试', icon: 'none' })
    } finally {
      this.setData({ checking: false })
    }
  }
})

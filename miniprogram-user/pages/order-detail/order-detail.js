const req = require('../../utils/request.js')
const { baseURL } = require('../../utils/config.js')

function fileFull(u) {
  if (u == null || u === '') return ''
  const raw = typeof u === 'object' && u !== null && 'url' in u ? u.url : u
  const s = typeof raw === 'string' ? raw : String(raw)
  if (!s || s === 'undefined' || s === 'null') return ''
  if (/^https?:\/\//i.test(s)) return s
  return baseURL.replace(/\/$/, '') + (s.startsWith('/') ? s : '/' + s)
}

Page({
  data: {
    id: 0,
    data: null,
    statusText: '',
    showRev: false,
    score: 5,
    revContent: '',
    channel: { alipayEnabled: false, mockEnabled: true },
    proofMedia: [],
    progressNote: '',
    showServiceTrace: false,
    showRefund: false,
    refundReason: ''
  },
  _backPollTimer: null,
  _backPollLeft: 0,


  onLoad(q) {
    const id = Number(q.id)
    this.setData({ id })
    this.load()
  },


  onShow() {
    this.startBackAutoCheck()
  },
  onHide() {
    this.stopBackAutoCheck()
  },
  onUnload() {
    this.stopBackAutoCheck()
  },
  startBackAutoCheck() {
    const id = this.data.id
    if (!id || this._backPollTimer) return
    this._backPollLeft = 20
    this._backPollTimer = setInterval(async () => {
      if (this._backPollLeft <= 0) {
        this.stopBackAutoCheck()
        return
      }
      this._backPollLeft -= 1
      try {
        const d = await req.get('/client/order/' + id)
        const o = d && d.order
        if (o && Number(o.payStatus) === 1) {
          this.stopBackAutoCheck()
          // 评价弹窗显示时或退款中状态时不弹出支付成功提示
          // 订单状态已进入后续阶段时也不弹出
          if (this.data.showRev || o.status !== 0) return
          wx.showModal({
            title: '支付成功',
            content: '将自动跳转到订单列表并刷新状态。',
            showCancel: false,
            success: () => {
              wx.setStorageSync('user_orders_tab', 2)
              wx.switchTab({ url: '/pages/orders/orders' })
            }
          })
        }
      } catch (_) { }
    }, 3000)
  },

  stopBackAutoCheck() {
    if (this._backPollTimer) {
      clearInterval(this._backPollTimer)
      this._backPollTimer = null
    }
  },
  async onPullDownRefresh() {
    await this.load()
    wx.stopPullDownRefresh()
  },

  // 加载订单详情
  async load() {
    try {
      //1、加载订单详情
      const d = await req.get('/client/order/' + this.data.id)
      //2、加载支付渠道   支付宝
      const ch = await req.get('/client/pay/channel')
      const o = d.order
      //3、加载服务信息
      let statusText = d.statusLabel || ''//订单状态文本
      if (o.payStatus === 2) statusText = '已退款'
      const list = d.serviceProofUrls || []//服务证明URL列表
      const proofMedia = list
        .map(fileFull)
        .filter((x) => typeof x === 'string' && x.length > 0)
      const progressNote = (o.serviceProgressNote && String(o.serviceProgressNote).trim()) || ''//服务进度备注
      const st = o.status || 0//订单状态
      const showServiceTrace = st >= 3 && st <= 5
      this.setData({
        data: d,
        statusText,
        channel: ch || this.data.channel,
        proofMedia,
        progressNote,
        showServiceTrace
      })
    } catch (_) { }
  },
  previewImg(e) {
    const url = e.currentTarget.dataset.url
    const urls = this.data.proofMedia.filter((u) => !/\.(mp4|mov|webm|m4v)(\?|$)/i.test(u))
    if (!url || !urls.length) return
    wx.previewImage({ current: url, urls })
  },
  // 异步支付宝支付
  async alipayPay() {
    if (!this.data.channel.alipayEnabled) {
      wx.showToast({ title: '未开启支付宝，请在后端配置沙箱密钥', icon: 'none' })
      return
    }
    try {
      //1、创建支付宝订单   获取加密支付连接
      const d = await req.post('/client/pay/alipay/webpay', { orderId: this.data.id })
      if (!d || !d.payUrl) {
        wx.showToast({ title: '创建支付失败', icon: 'none' })
        return
      }
     
      const sys = wx.getSystemInfoSync ? wx.getSystemInfoSync() : {}
      const isDevtools = sys && sys.platform === 'devtools'
      if (isDevtools) {
      // 2、复制支付链接到剪贴板
        wx.setClipboardData({
          data: d.payUrl,
          success: () => {
            wx.showModal({
              title: '开发者工具限制',
              content:
                '微信开发者工具不支持 alipay:// 深链。已复制支付链接，请粘贴到系统浏览器打开并完成沙箱支付，完成后回小程序下拉刷新订单状态。',
              showCancel: false
            })
          }
        })
        return
      }
      //
      wx.navigateTo({
        url:
          '/pages/pay-web/pay-web?url=' +
          encodeURIComponent(d.payUrl) +
          '&orderId=' +
          this.data.id
      })
    } catch (e) {
      const msg = (e && (e.message || (e.data && e.data.message))) || '无法发起支付'
      wx.showToast({ title: msg, icon: 'none' })
    }
  },
  async mockPay() {
    try {
      await req.post('/client/pay/mock', { orderId: this.data.id })
      wx.showToast({ title: '支付成功' })
      this.load()
    } catch (_) { }
  },
  //取消订单
  async cancel() {
    this.stopBackAutoCheck()
    const r = await new Promise((resolve) => {
      wx.showModal({ title: '取消订单？', success: (res) => resolve(res.confirm) })
    })
    if (!r) return
    try {
      //1、触发取消订单接口
      await req.post('/client/order/cancel', { orderId: this.data.id, reason: '用户取消' })
      wx.showToast({ title: '已取消' })
      this.load()
    } catch (_) { }
  },
 
  openRefund() {
    this.stopBackAutoCheck()
    this.setData({ showRefund: true, refundReason: '' })
  },
  closeRefund() {
    this.setData({ showRefund: false, refundReason: '' })
  },
  onRefundReason(e) {
    this.setData({ refundReason: e.detail.value })
  },
  /**
   * 申请退款
   */
  async submitRefund() {
    const reason = (this.data.refundReason || '').trim()

    if (!reason) {
      wx.showToast({ title: '请填写退款原因', icon: 'none' })
      return
    }
    try {
      await req.post('/client/refund/apply', { orderId: this.data.id, reason })
      wx.showToast({ title: '已提交' })
      this.setData({ showRefund: false, refundReason: '' })
      this.load()
    } catch (_) { }
  },
  tipAlipay() {
    wx.showModal({
      content:
        '将打开支付宝沙箱支付页。开发者工具内若出现 ERR_UNKNOWN_URL_SCHEME（alipay://），请改用系统浏览器打开支付链接；真机也可能受微信内核限制。',
      showCancel: false
    })
  },
  openRev() {
    this.setData({ showRev: true, score: 5, revContent: '' })
  },
  closeRev() {
    this.setData({ showRev: false })
  },
  onStar(e) {
    const n = Number(e.currentTarget.dataset.n)
    if (n >= 1 && n <= 5) this.setData({ score: n })
  },
  
  onRevContent(e) {
    this.setData({ revContent: e.detail.value })
  },

  async submitRev() {
    try {
      await req.post('/client/order/review', {
        orderId: this.data.id,
        score: this.data.score,
        content: this.data.revContent
      })
      wx.showToast({ title: '感谢评价' })
      this.setData({ showRev: false })
      this.load()
    } catch (_) { }
  },
  noop() { }
})

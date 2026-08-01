const req = require('../../utils/request.js')

Page({
  data: {
    list: [],
    page: 1,
    finished: false,
    loading: false,
    errorMessage: '',
    touched: false,
    commissionRate: 0.75
  },
  onShow() {
    if (!wx.getStorageSync('pv_token')) {
      wx.reLaunch({ url: '/pages/login/login' });
      return;
    }
    this.setData({ list: [], page: 1, finished: false, errorMessage: '', touched: false });
    //1、加载佣金比例
    this.loadRate();
    //2、加载订单列表
    this.loadMore();
  },
  async onPullDownRefresh() {
    this.setData({ list: [], page: 1, finished: false, loading: false, errorMessage: '' })
    await this.loadMore()
    wx.stopPullDownRefresh()
  },
  onReachBottom() {
    this.loadMore()
  },
  /**
   * 加载佣金比例
   */
  async loadRate() {
    try {
      const p = await req.get('/provider/profile')
      this.setData({ commissionRate: Number(p.commissionRate) || 0.75 })
    } catch (_) {}
  },
  async loadMore() {
    if (this.data.finished || this.data.loading) return
    this.setData({ loading: true })
    try {
      // 1、获取订单列表
      const d = await req.get('/provider/order/grab/page', { page: this.data.page, size: 15 })
      // 2、算出佣金显示
      const r = (d.records || []).map(item => ({
        ...item,
        payAmount: ((item.totalAmount || item.payAmount) * this.data.commissionRate).toFixed(2)
      }))
      this.setData({
        list: this.data.list.concat(r),
        page: this.data.page + 1,
        finished: r.length < 15,
        errorMessage: '',
        touched: true
      })
    } catch (e) {
      let msg = '加载失败，请检查网络后重试'
      if (e && typeof e === 'object') {
        if (e.message) msg = String(e.message)
        else if (e.errMsg) msg = String(e.errMsg)
      }
      if (this.data.page === 1) {
        this.setData({ errorMessage: msg, touched: true })
      } else {
        wx.showToast({ title: msg, icon: 'none' })
      }
    } finally {
      this.setData({ loading: false })
    }
  },
  retryLoad() {
    this.setData({ errorMessage: '', page: 1, list: [], finished: false })
    this.loadMore()
  },
  async grab(e) {
    const id = e.currentTarget.dataset.id;
    if (!id) return;
    try {
      await req.post('/provider/order/grab', { orderId: id });
      wx.showToast({ title: '抢单成功' });
      this.setData({ list: this.data.list.filter((x) => x.id !== id) });
    } catch (e) {
      const msg = (e && e.message) || '抢单失败';
      wx.showToast({ title: msg, icon: 'none' });
    }
  }
})

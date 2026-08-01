const req = require('../../utils/request.js')

Page({
  data: {
    today: '0.00',
    month: '0.00',
    todayOrders: 0,
    cert: -1,
    realName: '服务者',
    levelText: '初级陪诊师',
    score: 99,
    autoGrab: true,
    tasks: []
  },
  onShow() {
    if (!wx.getStorageSync('pv_token')) {
      wx.reLaunch({ url: '/pages/login/login' })
      return
    }
    this.load()
  },
  async onPullDownRefresh() {
    await this.load()
    wx.stopPullDownRefresh()
  },
  async load() {
    try {
      // 1、今日已完成订单收益
      const stats = await req.get('/provider/order/stats/today')
      //  2、获取陪诊师信息
      const p = await req.get('/provider/profile')
      this.setData({
        today: Number(stats.todayEarning || 0).toFixed(2),
        todayOrders: stats.todayCompletedOrders != null ? stats.todayCompletedOrders : 0,
        cert: p.certStatus,//0:未认证 1:已认证 2:已拒绝
        realName: p.realName || '服务者',
        levelText: p.level >= 3 ? '高级陪诊师' : (p.level === 2 ? '中级陪诊师' : '初级陪诊师'),
        autoGrab: p.autoGrab !== false,//是否自动接单
        commissionRate: Number(p.commissionRate) || 0.75
      })
      // 3、获取抢单池订单
      const d = await req.get('/provider/order/grab/page', { page: 1, size: 4 })

      const rate = Number(p.commissionRate) || 0.75
      // 4、计算订单佣金
      const tasks = (d.records || []).map(item => ({
        ...item,
        payAmount: ((item.totalAmount || item.payAmount) * rate).toFixed(2)
      }))
      this.setData({ tasks })
    } catch (_) { }
  },
  /**
   * 自动接单切换按钮
   */
  toggleAutoGrab() {
    // 1、切换自动接单状态
    const newVal = !this.data.autoGrab
    this.setData({ autoGrab: newVal })
    req.post('/provider/profile/auto-grab', { enabled: newVal }).catch(() => {
      this.setData({ autoGrab: !newVal })
    })
  },
  goGrab() { wx.navigateTo({ url: '/pages/grab/grab' }) },
  goOrders() { wx.switchTab({ url: '/pages/orders/orders' }) },
  goEarn() { wx.navigateTo({ url: '/pages/earn/earn' }) },
  goMine() { wx.switchTab({ url: '/pages/mine/mine' }) },
  /**
   * 立即抢单
   * @param {*} e 
   */
  async grabOrder(e) {
    // 1、获取订单ID
    const id = e.currentTarget.dataset.id;
    if (!id) return;
    try {
      // 2、调用抢单接口
      await req.post('/provider/order/grab', { orderId: id });
      wx.showToast({ title: '抢单成功' });
      this.load();
    } catch (e) {
      const msg = (e && e.message) || '抢单失败';
      wx.showToast({ title: msg, icon: 'none' });
    }
  }
})
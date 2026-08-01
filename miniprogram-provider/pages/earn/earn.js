const req = require('../../utils/request.js')

Page({
  data: { tab: 0, earns: [], wds: [], amt: '', accName: '', accNo: '', totalAmount: 0, balance: '0.00', totalEarning: '0.00', withdrawn: '0.00' },
  onShow() {
    if (!wx.getStorageSync('pv_token')) {
      wx.reLaunch({ url: '/pages/login/login' })
      return
    }
    this.load()
  },
  switchTab(e) {
    this.setData({ tab: Number(e.currentTarget.dataset.i) })
  },
  async load() {
    try {
      const e = await req.get('/provider/finance/earnings', { page: 1, size: 50 })
      const w = await req.get('/provider/finance/withdrawals', { page: 1, size: 30 })
      const b = await req.get('/provider/finance/balance')
      const earns = e.records || []
      this.setData({
        earns,
        wds: w.records || [],
        totalAmount: Number(b.totalEarning || 0).toFixed(2),
        balance: Number(b.balance || 0).toFixed(2),
        totalEarning: Number(b.totalEarning || 0).toFixed(2),
        withdrawn: Number(b.withdrawn || 0).toFixed(2)
      })
    } catch (_) {
      this.setData({ totalAmount: 0, balance: '0.00' })
    }
  },
  onAmt(e) { this.setData({ amt: e.detail.value }) },
  onName(e) { this.setData({ accName: e.detail.value }) },
  onNo(e) { this.setData({ accNo: e.detail.value }) },
  async withdraw() {
    try {
      await req.post('/provider/finance/withdraw', {
        amount: Number(this.data.amt),
        accountName: this.data.accName,
        accountNo: this.data.accNo
      })
      wx.showToast({ title: '已提交' })
      this.load()
    } catch (_) {}
  }
})

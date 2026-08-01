const req = require('../../utils/request.js')
const { serviceCoverUrl } = require('../../utils/url.js')

Page({
  data: {
    list: [],
    loading: true
  },
  onShow() {
    if (!wx.getStorageSync('user_token')) {
      wx.redirectTo({ url: '/pages/login/login' })
      return
    }
    this.load()
  },
  async onPullDownRefresh() {
    await this.load()
    wx.stopPullDownRefresh()
  },
  async load() {
    this.setData({ loading: true })
    try {
      //1、从数据库查询所有服务
      const types = await req.get('/client/service-type/list')
      //2、处理服务列表
      const list = (types || []).map((t, idx) => ({
        ...t,
        coverFull: serviceCoverUrl(t.coverUrl, idx),//封面
        priceText: Number(t.price || 0).toFixed(2)//价格
      }))
      this.setData({ list, loading: false })
    } catch (_) {
      this.setData({ list: [], loading: false })
    }
  },
  goBook(e) {
    const sid = e.currentTarget.dataset.id
    if (!sid) return
    wx.navigateTo({ url: '/pages/book/book?sid=' + sid })
  }
})

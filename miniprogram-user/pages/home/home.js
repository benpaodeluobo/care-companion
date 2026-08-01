const req = require('../../utils/request.js')
const { serviceCoverUrl } = require('../../utils/url.js')

Page({
  data: {
    types: [],
    banners: [{ title: '迎新服务季', content: '宿舍深度清洁5折起，专业师傅上门' }],
    displayTypes: [],
    recommends: [],
    announceText: '[公告] 暂无最新通知',
    unusedCouponCount: 0,
    pendingPayCount: 0
  },
  onShow() {
    if (!wx.getStorageSync('user_token')) {
      wx.reLaunch({ url: '/pages/login/login' })
      return
    }
    // 获取底部导航栏，设置选中项为首页图标
    const tb = this.getTabBar && this.getTabBar()
    // 高亮显示
    if (tb && tb.setData) tb.setData({ selected: 0 })
    this.load()
  },
  async onPullDownRefresh() {
    await this.load()
    wx.stopPullDownRefresh()
  },
  async load() {
    try {
      // 缓存中获取     5通知、5服务
      const d = await req.get('/client/home/data')
      const types = d.serviceTypes || []
      const ann = d.announcements && d.announcements.length ? d.announcements : this.data.banners
      
      // 热门服务推荐，按管理员排序(sort_order)
      const hotRes = await req.get('/client/service-type/hot')
      const hotTypes = hotRes || []
      // 颜色映射
      const colorMap = ['#ffedd5', '#dbeafe', '#dcfce7', '#f3e8ff', '#fce7f3', '#e0e7ff', '#cffafe', '#fef9c3']
      const iconColorMap = ['#ea580c', '#2563eb', '#16a34a', '#9333ea', '#db2777', '#4f46e5', '#0891b2', '#ca8a04']
      
      // 热门服务推荐：按管理员排序后的结果
      const displayTypes = hotTypes.map((t, idx) => ({
        ...t,
        coverFull: t.coverUrl
      }))

      // 服务列表：按创建时间排序的所有服务
      const recommends = types.map((t, idx) => ({
        id: t.id,
        name: t.name,
        subtitle: t.subtitle || '',//服务描述
        price: Number(t.price || 0).toFixed(2),//服务价格
        coverFull: serviceCoverUrl(t.coverUrl, idx + 1)//服务封面
      }))
      // 最新通知：取第一个通知
      const firstAnn = ann[0]
      // 最新通知：取第一个通知的标题或内容
      const announceText = '[公告] ' + ((firstAnn && (firstAnn.title || firstAnn.content)) || '暂无最新通知')
      // 最新通知：设置banners数据
      this.setData({ types, banners: ann, displayTypes, recommends, announceText })
    } catch (_) {}
    // 服务列表：获取用户待支付订单数和可用优惠券数
    try {
      const b = await req.get('/client/profile/brief')
      this.setData({
        unusedCouponCount: b.unusedCouponCount || 0,// 未用券数量
        pendingPayCount: b.pendingPayOrderCount || 0// 待支付订单数
      })
    } catch (_) {
      this.setData({ unusedCouponCount: 0, pendingPayCount: 0 })
    }
  },
  goBook(e) {
    const sid = e.currentTarget.dataset.id// 服务id
    console.log("服务的路径为/pages/book/book?sid=", sid);
    wx.navigateTo({ url: '/pages/book/book?sid=' + sid })
    
  },
  goBookQuick() {
    wx.navigateTo({ url: '/pages/service-list/service-list' })
  },
  goOrders() {
    wx.setStorageSync('user_orders_tab', 1)
    wx.switchTab({ url: '/pages/orders/orders' })
  },
  goCoupons() {
    wx.setStorageSync('user_coupons_tab', 1)
    wx.switchTab({ url: '/pages/coupons/coupons' })
  }
})

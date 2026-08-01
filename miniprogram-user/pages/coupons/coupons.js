const req = require('../../utils/request.js')

function formatUsageRow(row) {
  const uc = row.userCoupon || {}
  const c = row.coupon || {}
  const os = row.orderSummary || {}
  let usedTime = '—'
  if (uc.usedTime != null) {
    usedTime = typeof uc.usedTime === 'string' ? uc.usedTime.replace('T', ' ').slice(0, 19) : String(uc.usedTime)
  }
  return {
    ucId: uc.id,
    couponName: c.name || '优惠券',
    usedTime,
    orderNo: os.orderNo || '',
    payAmount: os.payAmount != null ? os.payAmount : '—',
    verifyLabel: row.verifyTypeLabel || '订单支付核销'
  }
}

Page({
  data: {
    tab: 0,
    grabList: [],
    grabPage: 1,
    grabFinished: false,
    loadingGrab: false,
    mine: [],
    minePage: 1,
    mineFinished: false,
    loadingMine: false,
    allMineIds: null,
    usageList: [],
    usagePage: 1,
    usageFinished: false,
    loadingUsage: false
  },
  async onShow() {
    if (!wx.getStorageSync('user_token')) {
      wx.redirectTo({ url: '/pages/login/login' })
      return
    }
    //1、设置底部导航选中状态
    const tb = this.getTabBar && this.getTabBar()
    if (tb && tb.setData) tb.setData({ selected: 1 })
    // 2、恢复上次停留的 tab
    const pref = wx.getStorageSync('user_coupons_tab')
    let nextTab = this.data.tab
    if (pref !== '' && pref != null) {
      wx.removeStorageSync('user_coupons_tab')
      const t = Number(pref)
      if (t === 0 || t === 1 || t === 2) nextTab = t
    }
    //3、初始化数据 + 加载当前 tab 列表
    this.setData({
      tab: nextTab,
      grabList: [], grabPage: 1, grabFinished: false,//抢券列表
      mine: [], minePage: 1, mineFinished: false,//我的优惠券列表
      allMineIds: null,//所有优惠券 id 列表
    })
    //4、刷新当前 tab 列表
    await this.refreshCurrentTab()

    if (this.data.tab === 2) this.resetUsage()///使用/核销
  },
  switchTab(e) {
    const i = Number(e.currentTarget.dataset.i)
    this.setData({ tab: i })
    if (i === 0) {
      if (!this.data.grabList.length) {
        this.setData({ grabList: [], grabPage: 1, grabFinished: false, allMineIds: null }, () => this.loadGrab())
      }
    } else if (i === 1) {
      if (!this.data.mine.length) {
        this.setData({ mine: [], minePage: 1, mineFinished: false }, () => this.loadMine())
      }
    } else if (i === 2) {
      this.resetUsage()
    }
  },
  //5、刷新当前 tab 列表
  async refreshCurrentTab() {
    if (this.data.tab === 0) {
      await this.loadAllMineIds()//加载所有优惠券 id 列表
      await this.loadGrab()//加载抢券列表
    } else if (this.data.tab === 1) {
      await this.loadMine() //加载我的优惠券列表
    }
  },
//使用/核销页面加载
  resetUsage() {
    this.setData({ usageList: [], usagePage: 1, usageFinished: false }, () => this.loadUsage())
  },
  onReachBottom() {
    if (this.data.tab === 0) this.loadGrab()
    else if (this.data.tab === 1) this.loadMine()
    else if (this.data.tab === 2) this.loadUsage()
  },
  //6、加载抢券大厅
  async loadGrab() {
    if (this.data.grabFinished || this.data.loadingGrab) return
    this.setData({ loadingGrab: true })
    try {
      //1、从缓存查询抢券大厅
      const d = await req.get('/client/coupon/grab/list', { page: this.data.grabPage, size: 10 })
      const records = d.records || []
      const total = d.total || 0

      //2获取用户已抢到的优惠券 ID 集合
      const allIds = this.data.allMineIds || new Set()
      //设置按钮状态和文字
      const list = records.map((c) => {
        const grabbed = allIds.has(c.id)//是否已抢
        const soldOut = c.remainCount != null && c.remainCount <= 0//是否已抢光
        const disabled = grabbed || soldOut//是否禁用按钮
        let btnText = '抢'
        if (grabbed) btnText = '已抢'
        else if (soldOut) btnText = '已抢光'
        return { ...c, grabbed, soldOut, disabled, btnText }//合并数据
      })
      //3、处理后的优惠券列表再追加到抢卷列表中
      this.setData({
        grabList: this.data.grabList.concat(list),//
        grabPage: this.data.grabPage + 1,
        grabFinished: this.data.grabList.length + list.length >= total
      })
    } catch (_) {
      if (!this.data.grabList.length) this.setData({ grabList: [] })
    } finally {

      this.setData({ loadingGrab: false })
    }
  },
  //7、加载自己优惠券 id 列表
  async loadAllMineIds() {
    if (this.data.allMineIds != null) return
    try {
      //1、从数据库查询自己所有优惠券
      const d = await req.get('/client/coupon/mine', { page: 1, size: 200 })
      const allIds = new Set()
      const records = d.records || []
      //2、，提取所有优惠券 id =》 allMineIds
      for (const x of records) {
        const cid = (x.coupon && x.coupon.id) || (x.userCoupon && x.userCoupon.couponId)
        if (cid) allIds.add(cid)
      }

      this.setData({ allMineIds: allIds })
    } catch (_) {
      this.setData({ allMineIds: new Set() })
    }
  },
  async loadMine() {
    if (this.data.mineFinished || this.data.loadingMine) return
    this.setData({ loadingMine: true })
    try {
      const d = await req.get('/client/coupon/mine', { page: this.data.minePage, size: 10 })
      const records = d.records || []
      const now = Date.now()
      const processedRecords = records.map((item) => {
        const endTime = item.coupon && item.coupon.endTime ? new Date(item.coupon.endTime.replace(/-/g, '/')).getTime() : 0
        const userCouponStatus = item.userCoupon && item.userCoupon.status ? Number(item.userCoupon.status) : 0
        return {
          ...item,
          isExpired: endTime > 0 && endTime <= now,
          isUsed: userCouponStatus === 1
        }
      })
      this.setData({
        mine: this.data.mine.concat(processedRecords),
        minePage: this.data.minePage + 1,
        mineFinished: records.length < 10
      })
    } catch (_) {
      if (!this.data.mine.length) this.setData({ mine: [] })
    } finally {
      this.setData({ loadingMine: false })
    }
  },
  // 加载使用/核销页
  async loadUsage() {
    if (this.data.usageFinished || this.data.loadingUsage || this.data.tab !== 2) return
    this.setData({ loadingUsage: true })
    try {
      const d = await req.get('/client/coupon/usage/page', {
        page: this.data.usagePage,
        size: 15
      })
      const rec = (d.records || []).map(formatUsageRow)
      this.setData({
        usageList: this.data.usageList.concat(rec),
        usagePage: this.data.usagePage + 1,
        usageFinished: !rec.length || rec.length < 15
      })
    } finally {
      this.setData({ loadingUsage: false })
    }
  },
  //查看使用详情
  goUsageDetail(e) {
    const id = e.currentTarget.dataset.id
    if (!id) return
    wx.navigateTo({ url: '/pages/coupon-usage-detail/coupon-usage-detail?id=' + id })
  },
  async grab(e) {
    
    const id = e.currentTarget.dataset.id//获取ID

    const grabList = this.data.grabList || []
    const row = grabList.find((x) => x.id === id)//根据ID查找行
    if (row && row.disabled) return             
    try {
      //1、请求抢券接口
      await req.post('/client/coupon/grab/' + id)

      wx.showToast({ title: '抢券成功' })
      //2、更新本地数据
      const newList = grabList.map((x) => {
        if (x.id === id) {
          return { ...x, grabbed: true, disabled: true, btnText: '已抢' }
        }
        return x
      })
      //3、更新已经抢的优惠券 id 列表
      const allIds = this.data.allMineIds || new Set()
      allIds.add(id)
      
      this.setData({ grabList: newList, allMineIds: allIds })
    } catch (e) {
      let msg = '系统繁忙，请稍后重试'
      if (e && typeof e === 'object' && e.message) {
        msg = String(e.message)
      }
      wx.showToast({ title: msg, icon: 'none' })
    }
  }
})

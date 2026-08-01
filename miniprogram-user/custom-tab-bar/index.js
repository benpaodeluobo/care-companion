Component({
  data: {
    selected: 0
  },
  pageLifetimes: {
    show() {
      const pages = getCurrentPages()
      const current = pages[pages.length - 1]
      const route = '/' + (current && current.route ? current.route : '')
      this.setSelectedByRoute(route)
    }
  },
  methods: {
    setSelectedByRoute(route) {
      const idx =
        route === '/pages/home/home' ? 0 :
        route === '/pages/coupons/coupons' ? 1 :
        route === '/pages/orders/orders' ? 2 :
        route === '/pages/mine/mine' ? 3 : -1
      if (idx >= 0) this.setData({ selected: idx })
    },
    switchTab(e) {
      const path = e.currentTarget.dataset.path
      const index = Number(e.currentTarget.dataset.index)
      if (!path) return
      if (!Number.isNaN(index)) this.setData({ selected: index })
      wx.switchTab({ url: path })
    }
  }
})

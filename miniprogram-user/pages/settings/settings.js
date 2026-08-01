Page({
  onShow() {
    if (!wx.getStorageSync('user_token')) {
      wx.redirectTo({ url: '/pages/login/login' })
    }
  },
  goMessage() {
    wx.navigateTo({ url: '/pages/message-settings/message-settings' })
  },
  goPrivacy() {
    wx.navigateTo({ url: '/pages/privacy-settings/privacy-settings' })
  },
  goAbout() {
    wx.navigateTo({ url: '/pages/about/about' })
  },
  contact() {
    wx.showModal({
      title: '联系客服',
      content: '客服电话：13852456545  开发者夏政杰（\n服务时间：9:00-18:00\n您也可通过「常见问题」自助查询。',
      confirmText: '知道了',
      showCancel: false
    })
  },
  logout() {
    wx.showModal({
      title: '退出登录',
      content: '确定退出当前账号？',
      success: (r) => {
        if (r.confirm) {
          wx.removeStorageSync('user_token')
          wx.reLaunch({ url: '/pages/login/login' })
        }
      }
    })
  }
})

const req = require('../../utils/request.js')

Page({
  data: { tab: 0, list: [], helpList: [] },
  onLoad() {
    this.loadFaq()
  },
  switchTab(e) {
    const i = Number(e.currentTarget.dataset.i)
    this.setData({ tab: i })
    if (i === 1 && (!this.data.helpList || this.data.helpList.length === 0)) {
      this.loadHelp()
    }
  },
  async loadFaq() {
    try {
      const list = await req.get('/client/faq/list')
      this.setData({ list: list || [] })
    } catch (_) {}
  },
  async loadHelp() {
    try {
      const list = await req.get('/client/help/list')
      this.setData({ helpList: list || [] })
    } catch (_) {}
  }
})

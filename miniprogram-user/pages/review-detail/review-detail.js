const req = require('../../utils/request.js')

function starText(score) {
  const n = Math.min(5, Math.max(0, Number(score) || 0))
  return '★'.repeat(n) + '☆'.repeat(5 - n)
}

Page({
  data: { id: 0, rev: null, starText: '', timeText: '' },
  onLoad(q) {
    this.setData({ id: Number(q.id) || 0 })
    this.load()
  },
  async load() {
    try {
      const rev = await req.get('/client/review/detail/' + this.data.id)
      let t = ''
      if (rev.createTime != null) {
        t = typeof rev.createTime === 'string' ? rev.createTime.replace('T', ' ') : JSON.stringify(rev.createTime)
      }
      this.setData({
        rev,
        starText: starText(rev.score),
        timeText: t.length > 19 ? t.slice(0, 19) : t
      })
    } catch (_) {
      wx.showToast({ title: '加载失败', icon: 'none' })
    }
  }
})

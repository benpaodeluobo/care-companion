const req = require('../../utils/request.js')

function displayOrderNo(item) {
  const raw = item && item.orderNo != null ? String(item.orderNo).trim() : ''
  if (!raw || raw.toLowerCase() === 'undefined') return '#' + (item && item.id != null ? item.id : '-')
  return raw
}

function starText(score) {
  const n = Math.min(5, Math.max(0, Number(score) || 0))
  return '★'.repeat(n) + '☆'.repeat(5 - n)
}

function buildScoreBars(stats) {
  const dist = stats && stats.scoreDistribution ? stats.scoreDistribution : {}
  const submitted = Number(stats.submittedCount) || 0
  const bars = []
  for (let star = 5; star >= 1; star--) {
    const cnt = Number(dist[String(star)]) || 0
    const pct = submitted > 0 ? Math.min(100, Math.round((100 * cnt) / submitted)) : 0
    bars.push({ star, cnt, pct, label: star + '星' })
  }
  return bars
}

function formatTime(v) {
  if (v == null) return ''
  if (typeof v === 'string') return v.replace('T', ' ').slice(0, 16)
  if (Array.isArray(v) && v.length >= 3) {
    const p = (n) => String(n).padStart(2, '0')
    return `${v[0]}-${p(v[1])}-${p(v[2])}` + (v.length > 3 ? ` ${p(v[3] || 0)}:${p(v[4] || 0)}` : '')
  }
  return String(v)
}

Page({
  data: {
    tab: 0,
    stats: { pendingCount: 0, submittedCount: 0 },
    scoreBars: [],
    avgText: '—',
    pendingList: [],
    pendingPage: 1,
    pendingFinished: false,
    doneList: [],
    donePage: 1,
    doneFinished: false,
    loading: false
  },
  onLoad(q) {
    if (q.tab === '1') this.setData({ tab: 1 })
  },
  onShow() {
    if (!wx.getStorageSync('user_token')) {
      wx.redirectTo({ url: '/pages/login/login' })
      return
    }
    this.loadStats()
    this.refreshCurrent()
  },
  async onPullDownRefresh() {
    await this.loadStats()
    await this.refreshCurrent()
    wx.stopPullDownRefresh()
  },
  async loadStats() {
    try {
      const s = await req.get('/client/review/stats')
      const stats = s || { pendingCount: 0, submittedCount: 0 }
      const avgText = stats.avgScore != null && stats.avgScore !== '' ? String(stats.avgScore) : '—'
      const scoreBars = buildScoreBars(stats)
      this.setData({ stats, avgText, scoreBars })
    } catch (_) {
      this.setData({ stats: { pendingCount: 0, submittedCount: 0 }, avgText: '—', scoreBars: [] })
    }
  },
  switchTab(e) {
    const i = Number(e.currentTarget.dataset.i)
    if (i === this.data.tab) return
    this.setData({ tab: i }, () => this.refreshCurrent())
  },
  async refreshCurrent() {
    if (this.data.tab === 0) {
      this.setData({ pendingList: [], pendingPage: 1, pendingFinished: false }, () => this.loadPending())
    } else {
      this.setData({ doneList: [], donePage: 1, doneFinished: false }, () => this.loadDone())
    }
  },
  async loadPending() {
    if (this.data.pendingFinished || this.data.loading) return
    this.setData({ loading: true })
    try {
      const d = await req.get('/client/review/pending-page', {
        page: this.data.pendingPage,
        size: 15
      })
      const rec = (d.records || []).map((x) => ({ ...x, displayNo: displayOrderNo(x) }))
      this.setData({
        pendingList: this.data.pendingList.concat(rec),
        pendingPage: this.data.pendingPage + 1,
        pendingFinished: !rec.length || rec.length < 15
      })
    } finally {
      this.setData({ loading: false })
    }
  },
  async loadDone() {
    if (this.data.doneFinished || this.data.loading) return
    this.setData({ loading: true })
    try {
      const d = await req.get('/client/review/list', { page: this.data.donePage, size: 15 })
      const rec = (d.records || []).map((x) => ({
        ...x,
        starText: starText(x.score),
        createTime: formatTime(x.createTime)
      }))
      this.setData({
        doneList: this.data.doneList.concat(rec),
        donePage: this.data.donePage + 1,
        doneFinished: !rec.length || rec.length < 15
      })
    } finally {
      this.setData({ loading: false })
    }
  },
  onReachBottom() {
    if (this.data.tab === 0) this.loadPending()
    else this.loadDone()
  },
  goOrder(e) {
    const id = e.currentTarget.dataset.id
    wx.navigateTo({ url: '/pages/order-detail/order-detail?id=' + id })
  },
  goReviewDetail(e) {
    const id = e.currentTarget.dataset.id
    wx.navigateTo({ url: '/pages/review-detail/review-detail?id=' + id })
  }
})

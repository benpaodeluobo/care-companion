const req = require('../../utils/request.js')
const { baseURL } = require('../../utils/config.js')

function fileFull(u) {
  if (!u) return ''
  const s = String(u)
  if (s === 'null' || s === 'undefined') return ''
  if (s.startsWith('http')) return u
  return baseURL.replace(/\/$/, '') + (s.startsWith('/') ? u : '/' + u)
}

/** 完成服务时提交相对路径，与上传接口写入库中的一致，避免重复 */
function toRelativeProof(u) {
  if (!u) return ''
  const s = String(u).trim()
  const i = s.indexOf('/files/')
  if (i >= 0) return s.slice(i)
  return s
}

Page({
  data: { id: 0, d: null, note: '', proofPaths: [] },
  onLoad(q) {
    this.setData({ id: Number(q.id) })
    this.load()
  },
  onNote(e) {
    this.setData({ note: e.detail.value })
  },
  async onPullDownRefresh() {
    await this.load()
    wx.stopPullDownRefresh()
  },
  async load() {
    try {
      const d = await req.get('/provider/order/' + this.data.id)
      const paths = ((d.order && d.order.serviceProofList) || []).map(fileFull)
      this.setData({ d, proofPaths: paths, note: (d.order && d.order.serviceProgressNote) || '' })
    } catch (_) {}
  },
  async saveNote() {
    try {
      await req.post('/provider/order/progress-note', { orderId: this.data.id, note: this.data.note })
      wx.showToast({ title: '已保存备注' })
      this.load()
    } catch (_) {}
  },
  async uploadProof() {
    const id = this.data.id
    wx.chooseImage({
      count: 3,
      sizeType: ['compressed'],
      success: async (res) => {
        for (const path of res.tempFilePaths) {
          try {
            const url = await req.uploadFile('/provider/order/proof-upload?orderId=' + id, path, 'file')
            const proofPaths = (this.data.proofPaths || []).concat(fileFull(url))
            this.setData({ proofPaths })
          } catch (_) {}
        }
        wx.showToast({ title: '上传完成', icon: 'none' })
        this.load()
      }
    })
  },
  async uploadVideo() {
    const id = this.data.id
    wx.chooseMedia({
      count: 1,
      mediaType: ['video'],
      maxDuration: 120,
      sourceType: ['album', 'camera'],
      success: async (res) => {
        const f = res.tempFiles && res.tempFiles[0]
        const path = f && f.tempFilePath
        if (!path) return
        try {
          wx.showLoading({ title: '上传中' })
          const url = await req.uploadFile('/provider/order/proof-upload?orderId=' + id, path, 'file')
          const proofPaths = (this.data.proofPaths || []).concat(fileFull(url))
          this.setData({ proofPaths })
          wx.showToast({ title: '视频已上传', icon: 'none' })
          this.load()
        } catch (_) {
        } finally {
          wx.hideLoading()
        }
      }
    })
  },
  async start() {
    try {
      await req.post('/provider/order/start', { orderId: this.data.id })
      wx.showToast({ title: '已开始服务' })
      this.load()
    } catch (_) {}
  },
  async done() {
    try {
      const paths = (this.data.proofPaths || []).map(toRelativeProof).filter(Boolean)
      await req.post('/provider/order/complete', {
        orderId: this.data.id,
        proofUrls: paths.length ? paths : undefined
      })
      wx.showToast({ title: '已完成' })
      this.load()
    } catch (_) {}
  }
})

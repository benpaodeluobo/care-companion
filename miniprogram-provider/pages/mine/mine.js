const req = require('../../utils/request.js')
const { baseURL } = require('../../utils/config.js')

function fileFull(u) {
  if (!u) return ''
  const s = String(u)
  if (s === 'null' || s === 'undefined' || !s) return ''
  if (/^https?:\/\//i.test(s)) return s
  return baseURL.replace(/\/$/, '') + (s.startsWith('/') ? s : '/' + s)
}

Page({
  data: {
    certText: '未认证',
    certStatus: -1,
    idCard: '',
    certPhotoUrl: '',
    certPhotoTemp: '',
    avatarUrl: '',
    realName: '服务者',
    levelText: '初级陪诊师',
    namePh: '服',
    phone: '',
    email: '',
    oldPwd: '',
    newPwd: '',
    newPwd2: '',
    _loaded: false
  },
  onShow() {
    if (!wx.getStorageSync('pv_token')) {
      wx.reLaunch({ url: '/pages/login/login' })
      return
    }
    if (!this.data._loaded) {
      this.data._loaded = true
      this.load()
    }
  },
  async load() {
    try {
      const p = await req.get('/provider/profile')
      const c = p.certStatus
      let certText = '未认证'
      if (c === 1) certText = '已认证'
      else if (c === 0) certText = '审核中'
      else if (c === 2) certText = '未通过'
      const realName = p.realName || '服务者'
      const level = p.level || 1
      const levelText = level >= 3 ? '高级陪诊师' : (level === 2 ? '中级陪诊师' : '初级陪诊师')
      const updateData = {
        certText,
        certStatus: c,
        realName,
        levelText,
        namePh: realName.charAt(0),
        avatarUrl: fileFull(p.avatar),
        phone: p.phone || '',
        email: p.email || ''
      }
      if (p.idCard) {
        updateData.idCard = p.idCard
      }
      if (c === 1 || !this.data.certPhotoTemp) {
        updateData.certPhotoUrl = fileFull(p.certPhotoUrl)
      }
      this.setData(updateData)
    } catch (_) {}
  },
  onRealName(e) { this.setData({ realName: e.detail.value }) },
  onPhone(e) { this.setData({ phone: e.detail.value }) },
  onEmail(e) { this.setData({ email: e.detail.value }) },
  onId(e) {
    this.setData({ idCard: e.detail.value })
  },
  onOld(e) { this.setData({ oldPwd: e.detail.value }) },
  onNew(e) { this.setData({ newPwd: e.detail.value }) },
  onNew2(e) { this.setData({ newPwd2: e.detail.value }) },
  chooseAvatar() {
    wx.chooseMedia({
      count: 1,
      mediaType: ['image'],
      sourceType: ['album', 'camera'],
      success: async (r) => {
        const f = r.tempFiles && r.tempFiles[0]
        const p = f && f.tempFilePath
        if (!p) return
        try {
          wx.showLoading({ title: '上传中' })
          await req.uploadFile('/provider/profile/avatar', p, 'file')
          wx.showToast({ title: '头像已更新' })
          this.load()
        } catch (_) {
          wx.showToast({ title: '上传失败', icon: 'none' })
        } finally {
          wx.hideLoading()
        }
      }
    })
  },
  async saveProfile() {
    const rn = (this.data.realName || '').trim()
    if (!rn) {
      wx.showToast({ title: '请输入姓名', icon: 'none' })
      return
    }
    const phone = (this.data.phone || '').trim()
    if (phone && !/^1\d{10}$/.test(phone)) {
      wx.showToast({ title: '请输入正确的11位手机号', icon: 'none' })
      return
    }
    const email = (this.data.email || '').trim()
    if (email && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
      wx.showToast({ title: '请输入正确的邮箱地址', icon: 'none' })
      return
    }
    try {
      await req.post('/provider/profile/update', {
        realName: rn,
        phone,
        email
      })
      wx.showToast({ title: '已保存' })
      this.load()
    } catch (e) {
      const msg = (e && e.message) || '保存失败'
      wx.showToast({ title: msg, icon: 'none' })
    }
  },
  async submitCert() {
    const { idCard, certPhotoTemp } = this.data
    if (!idCard || !idCard.trim()) {
      wx.showToast({ title: '请输入身份证号', icon: 'none' })
      return
    }
    if (idCard.trim().length < 15) {
      wx.showToast({ title: '请输入正确的身份证号', icon: 'none' })
      return
    }
    if (!certPhotoTemp) {
      wx.showToast({ title: '请上传认证凭证照片', icon: 'none' })
      return
    }
    try {
      wx.showLoading({ title: '上传认证资料中' })
      await req.uploadFile('/provider/profile/cert-photo', certPhotoTemp, 'file')
      await req.post('/provider/profile/cert', { idCard })
      wx.hideLoading()
      wx.showToast({ title: '已提交' })
      this.setData({ certPhotoTemp: '' })
      this.load()
    } catch (e) {
      wx.hideLoading()
      const msg = (e && e.message) || '提交失败'
      wx.showToast({ title: msg, icon: 'none' })
    }
  },
  chooseCertPhoto() {
    wx.chooseMedia({
      count: 1,
      mediaType: ['image'],
      sourceType: ['album', 'camera'],
      success: (r) => {
        let p = ''
        if (r.tempFiles && r.tempFiles[0] && r.tempFiles[0].tempFilePath) {
          p = r.tempFiles[0].tempFilePath
        } else if (r.tempFilePath) {
          p = r.tempFilePath
        }
        if (!p) return
        this.setData({ certPhotoTemp: p, certPhotoUrl: p })
      }
    })
  },
  async savePwd() {
    const { oldPwd, newPwd, newPwd2 } = this.data
    if (!oldPwd || !newPwd) {
      wx.showToast({ title: '请填写原密码与新密码', icon: 'none' })
      return
    }
    if (newPwd !== newPwd2) {
      wx.showToast({ title: '两次新密码不一致', icon: 'none' })
      return
    }
    try {
      await req.post('/provider/profile/password', { oldPassword: oldPwd, newPassword: newPwd })
      wx.showToast({ title: '密码已更新' })
      this.setData({ oldPwd: '', newPwd: '', newPwd2: '' })
    } catch (_) {}
  },
  goReviews() { wx.navigateTo({ url: '/pages/reviews/reviews' }) },
  showHelp() {
    wx.showModal({
      title: '服务者端说明',
      content: '1. 完成实名认证后可参与抢单。\n2. 抢单成功后请在「订单」中开始/完成服务并上传凭证。\n3. 收益在「收益提现」中查看与申请提现。\n如有问题请联系平台运营。',
      showCancel: false
    })
  },
  logout() {
    wx.removeStorageSync('pv_token')
    wx.reLaunch({ url: '/pages/login/login' })
  }
})

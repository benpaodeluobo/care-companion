const req = require('../../utils/request.js')
const { fileFull } = require('../../utils/url.js')

Page({
  data: {
    nickname: '',
    phone: '',
    email: '',
    nickPh: '我',
    avatarUrl: '',
    oldPwd: '',
    newPwd: '',
    newPwd2: ''
  },
  onShow() {
    if (!wx.getStorageSync('user_token')) {
      wx.redirectTo({ url: '/pages/login/login' })
      return
    }
    this.load()
  },
  async load() {
    try {
      const u = await req.get('/client/profile')
      const nick = u.nickname || '用户'
      this.setData({
        nickname: nick,
        phone: u.phone || '',
        email: u.email || '',
        nickPh: nick.length ? nick.charAt(0) : '我',
        avatarUrl: u.avatar ? fileFull(u.avatar) : ''
      })
    } catch (_) {}
  },
  onNick(e) {
    this.setData({ nickname: e.detail.value })
  },
  onPhone(e) {
    this.setData({ phone: e.detail.value })
  },
  onEmail(e) {
    this.setData({ email: e.detail.value })
  },
  onOld(e) {
    this.setData({ oldPwd: e.detail.value })
  },
  onNew(e) {
    this.setData({ newPwd: e.detail.value })
  },
  onNew2(e) {
    this.setData({ newPwd2: e.detail.value })
  },
  async saveProfile() {
    const { nickname, phone, email } = this.data
    if (!nickname || !nickname.trim()) {
      wx.showToast({ title: '请输入昵称', icon: 'none' })
      return
    }
    const phoneTrimmed = phone ? phone.trim() : ''
    if (phoneTrimmed && !/^1\d{10}$/.test(phoneTrimmed)) {
      wx.showToast({ title: '请输入正确的11位手机号', icon: 'none' })
      return
    }
    const emailTrimmed = email ? email.trim() : ''
    if (emailTrimmed && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(emailTrimmed)) {
      wx.showToast({ title: '请输入正确的邮箱地址', icon: 'none' })
      return
    }
    try {
      await req.put('/client/profile', {
        nickname: nickname.trim(),
        phone: phoneTrimmed || null,
        email: emailTrimmed || null
      })
      wx.showToast({ title: '已保存' })
      this.load()
    } catch (e) {
      const msg = (e && (e.message || (e.data && e.data.message))) || '保存失败'
      wx.showToast({ title: msg, icon: 'none' })
    }
  },
  /** 微信推荐：从基础库 2.21.2 起用 chooseAvatar 获取头像临时路径 */
  async onChooseAvatar(e) {
    const p = e.detail && e.detail.avatarUrl
    if (!p) return
    try {
      wx.showLoading({ title: '上传中' })
      const path = await req.uploadFile('/client/profile/avatar', p, 'file')
      this.setData({ avatarUrl: fileFull(path) })
      wx.showToast({ title: '头像已更新' })
    } catch (err) {
      wx.showToast({ title: '上传失败，请重试', icon: 'none' })
    } finally {
      wx.hideLoading()
    }
  },
  pickAvatar() {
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
          const path = await req.uploadFile('/client/profile/avatar', p, 'file')
          this.setData({ avatarUrl: fileFull(path) })
          wx.showToast({ title: '头像已更新' })
        } catch (_) {
          wx.showToast({ title: '上传失败', icon: 'none' })
        } finally {
          wx.hideLoading()
        }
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
      await req.post('/client/profile/password', { oldPassword: oldPwd, newPassword: newPwd })
      wx.showToast({ title: '密码已更新' })
      this.setData({ oldPwd: '', newPwd: '', newPwd2: '' })
    } catch (_) {}
  }
})

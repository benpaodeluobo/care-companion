const req = require('../../utils/request.js')

Page({
  noop() {},
  data: {
    phone: '',
    password: '',
    loginEmail: '',
    email: '',
    regCode: '',
    realName: '',
    code: '',
    codeMode: false,
    sending: false,
    agreed: false,
    registerMode: false,
    showReset: false,
    resetEmail: '',
    resetCode: '',
    resetPwd: ''
  },
  onShow() {
    if (wx.getStorageSync('pv_token')) {
      wx.reLaunch({ url: '/pages/home/home' })
    }
  },
  toggleAgree() {
    this.setData({ agreed: !this.data.agreed })
  },
  onAgreeChange(e) {
    const v = (e.detail && e.detail.value) || []
    this.setData({ agreed: v.indexOf('1') >= 0 })
  },
  onPhone(e) { this.setData({ phone: e.detail.value }) },
  onPwd(e) { this.setData({ password: e.detail.value }) },
  onLoginEmail(e) { this.setData({ loginEmail: e.detail.value }) },
  onEmail(e) { this.setData({ email: e.detail.value }) },
  onRegCode(e) { this.setData({ regCode: e.detail.value }) },
  onRealName(e) { this.setData({ realName: e.detail.value }) },
  onCode(e) { this.setData({ code: e.detail.value }) },
  toggleMode() {
    this.setData({ codeMode: !this.data.codeMode })
  },
  switchView(e) {
    const mode = e.currentTarget.dataset.mode
    this.setData({ registerMode: mode === 'register' })
  },
  showRegister() {
    this.setData({ registerMode: true })
  },
  hideRegister() {
    this.setData({ registerMode: false })
  },
  async sendCode() {
    const em = (this.data.loginEmail || '').trim()
    if (!em || em.indexOf('@') < 0) {
      wx.showToast({ title: '请输入登录邮箱', icon: 'none' })
      return
    }
    if (this.data.sending) return
    this.setData({ sending: true })
    try {
      const d = await req.post('/provider/auth/sendCode', { email: em })
      wx.showToast({ title: (d && d.hint) || '验证码已发送，请查收登录邮箱', icon: 'none' })
    } catch (_) {
    } finally {
      this.setData({ sending: false })
    }
  },
  async sendRegisterCode() {
    const em = (this.data.email || '').trim()
    if (!em) {
      wx.showToast({ title: '请填写邮箱', icon: 'none' })
      return
    }
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(em)) {
      wx.showToast({ title: '请输入正确的邮箱格式', icon: 'none' })
      return
    }
    try {
      const d = await req.post('/provider/auth/sendRegisterCode', { email: em })
      wx.showToast({ title: (d && d.hint) || '注册验证码已发至邮箱', icon: 'none' })
    } catch (err) {
      const msg = (err && err.message) || '发送失败'
      if (msg.includes('已注册') || msg.includes('已存在')) {
        wx.showToast({ title: msg, icon: 'none', duration: 2500 })
      } else {
        wx.showToast({ title: msg, icon: 'none' })
      }
    }
  },
  async go() {
    try {
      let d
      if (this.data.codeMode) {
        if (!(this.data.code || '').trim()) {
          wx.showToast({ title: '请输入邮箱验证码', icon: 'none' })
          return
        }
        d = await req.post('/provider/auth/loginCode', {
          email: this.data.loginEmail,
          code: this.data.code
        })
      } else {
        const p = (this.data.phone || '').trim()
        const pw = (this.data.password || '').trim()
        if (!p || p.length < 11) {
          wx.showToast({ title: '请填写手机号', icon: 'none' })
          return
        }
        if (!pw) {
          wx.showToast({ title: '请填写密码', icon: 'none' })
          return
        }
        d = await req.post('/provider/auth/login', { phone: p, password: pw })
      }
      wx.setStorageSync('pv_token', (d.token && String(d.token).trim()) || '')
      wx.reLaunch({ url: '/pages/home/home' })
    } catch (err) {
      wx.showToast({ title: err.message || '登录失败', icon: 'none' })
    }
  },
  async reg() {
    if (!this.data.agreed) {
      wx.showToast({ title: '请先勾选同意服务者协议', icon: 'none' })
      return
    }
    const p = (this.data.phone || '').trim()
    const pw = (this.data.password || '').trim()
    const em = (this.data.email || '').trim()

    if (!p) {
      wx.showToast({ title: '请填写手机号', icon: 'none' })
      return
    }
    if (!/^1\d{10}$/.test(p)) {
      wx.showToast({ title: '请输入正确的11位手机号', icon: 'none' })
      return
    }
    if (!pw) {
      wx.showToast({ title: '请填写密码', icon: 'none' })
      return
    }
    if (pw.length < 6) {
      wx.showToast({ title: '密码至少6个字符', icon: 'none' })
      return
    }
    if (!em) {
      wx.showToast({ title: '请填写注册邮箱', icon: 'none' })
      return
    }
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(em)) {
      wx.showToast({ title: '请输入正确的邮箱格式', icon: 'none' })
      return
    }
    if (!this.data.regCode) {
      wx.showToast({ title: '请填写邮箱验证码', icon: 'none' })
      return
    }
    const rn = (this.data.realName || '').trim()
    if (!rn) {
      wx.showToast({ title: '请填写真实姓名', icon: 'none' })
      return
    }
    try {
      const d = await req.post('/provider/auth/register', {
        phone: p,
        password: pw,
        realName: rn,
        email: em,
        code: this.data.regCode
      })
      wx.setStorageSync('pv_token', (d.token && String(d.token).trim()) || '')
      wx.showToast({ title: '注册成功，请等待审核', icon: 'none' })
      setTimeout(() => {
        wx.reLaunch({ url: '/pages/home/home' })
      }, 1500)
    } catch (err) {
      const msg = (err && err.message) || '注册失败'
      if (msg.includes('已注册') || msg.includes('已存在') || msg.includes('已被使用')) {
        wx.showToast({ title: msg, icon: 'none', duration: 2500 })
      } else {
        wx.showToast({ title: msg, icon: 'none' })
      }
    }
  },
  // 忘记密码相关功能
  openReset() {
    this.setData({
      showReset: true,
      resetEmail: '',
      resetCode: '',
      resetPwd: ''
    })
  },
  closeReset() {
    this.setData({ showReset: false })
  },
  onRe(e) { this.setData({ resetEmail: e.detail.value }) },
  onRc(e) { this.setData({ resetCode: e.detail.value }) },
  onRw(e) { this.setData({ resetPwd: e.detail.value }) },
  async sendResetCode() {
    const em = (this.data.resetEmail || '').trim()
    if (!em || em.indexOf('@') < 0) {
      wx.showToast({ title: '请输入注册邮箱', icon: 'none' })
      return
    }
    try {
      const d = await req.post('/provider/auth/sendCode', { email: em })
      wx.showToast({ title: (d && d.hint) || '验证码已发送，请查收邮箱', icon: 'none' })
    } catch (err) {
      wx.showToast({ title: err.message || '发送失败', icon: 'none' })
    }
  },
  async doReset() {
    try {
      const em = (this.data.resetEmail || '').trim()
      if (!em || em.indexOf('@') < 0) {
        wx.showToast({ title: '请输入注册邮箱', icon: 'none' })
        return
      }
      if (!(this.data.resetCode || '').trim()) {
        wx.showToast({ title: '请输入邮箱验证码', icon: 'none' })
        return
      }
      if (!(this.data.resetPwd || '').trim()) {
        wx.showToast({ title: '请输入新密码', icon: 'none' })
        return
      }
      await req.post('/provider/auth/resetPassword', {
        email: em,
        code: this.data.resetCode,
        newPassword: this.data.resetPwd
      })
      wx.showToast({ title: '密码已重置，请登录' })
      this.setData({ showReset: false, codeMode: false, registerMode: false })
    } catch (err) {
      wx.showToast({ title: err.message || '重置失败', icon: 'none' })
    }
  }
})
import { ElMessageBox } from 'element-plus'

/**
 * 管理端统一使用 Element Plus MessageBox（对应 Element UI 2 的 $alert / $confirm / $prompt）。
 * 与全局样式类 `cc-message-box` / `cc-message-box-modal` 配套。
 */
const MESSAGEBOX_BASE = {
  customClass: 'cc-message-box',
  modalClass: 'cc-message-box-modal',
  modal: true,
  lockScroll: true,
  showClose: true,
  closeOnClickModal: false,
  closeOnPressEscape: true,
  distinguishCancelAndClose: true,
  center: false,
  roundButton: false
}

function mergeMsgBox(options) {
  return {
    ...MESSAGEBOX_BASE,
    appendTo: typeof document !== 'undefined' ? document.body : undefined,
    ...options
  }
}

/** 确认框：确定 / 取消 */
export function confirmInBody(message, title = '确认', options = {}) {
  return ElMessageBox.confirm(message, title, mergeMsgBox({
    confirmButtonText: '确定',
    cancelButtonText: '取消',
    ...options
  }))
}

/** 输入框：确定 / 取消 */
export function promptInBody(message, title = '提示', options = {}) {
  return ElMessageBox.prompt(message, title, mergeMsgBox({
    confirmButtonText: '确定',
    cancelButtonText: '取消',
    ...options
  }))
}

/** 提示框：仅确定（Element UI MessageBox.alert） */
export function alertInBody(message, title = '提示', options = {}) {
  return ElMessageBox.alert(message, title, mergeMsgBox({
    confirmButtonText: '确定',
    ...options
  }))
}

/** MessageBox 用户点取消或关闭角标时，Promise 会 reject 'cancel' / 'close' */
export function isMessageBoxCancel(err) {
  return err === 'cancel' || err === 'close'
}

import { defineStore } from 'pinia'
import { ref } from 'vue'
import request from '../api/request'

//权限加载工具函数
function loadPermissions() {
  try {
    const raw = localStorage.getItem('admin_permissions')
    if (!raw) return []
    const arr = JSON.parse(raw)
    return Array.isArray(arr) ? arr : []
  } catch (_) {
    return []
  }
}
//定义工厂函数
export const useUserStore = defineStore('adminUser', () => {
  const token = ref(localStorage.getItem('admin_token') || '')
  const nickname = ref(localStorage.getItem('admin_nickname') || '')
  const username = ref(localStorage.getItem('admin_username') || '')
  const avatar = ref(localStorage.getItem('admin_avatar') || '')
  const roleNames = ref(localStorage.getItem('admin_role_names') || '')
  const permissions = ref(loadPermissions())
//登录成功后保存 token，退出时删除。
  function setToken(t) {
    token.value = t
    if (t) localStorage.setItem('admin_token', t)
    else localStorage.removeItem('admin_token')
  }
  
//用户信息批量设置
  function setProfile(p) {
    if (!p) return
    if (p.nickname != null) {
      nickname.value = p.nickname
      localStorage.setItem('admin_nickname', p.nickname)
    }
    if (p.username != null) {
      username.value = p.username
      localStorage.setItem('admin_username', p.username)
    }
    if (p.roleNames != null) {
      roleNames.value = p.roleNames
      localStorage.setItem('admin_role_names', p.roleNames)
    }
    if (p.permissions != null) {
      permissions.value = Array.isArray(p.permissions) ? p.permissions : []
      localStorage.setItem('admin_permissions', JSON.stringify(permissions.value))
    }
    if (p.avatar != null) {
      avatar.value = String(p.avatar)
      if (avatar.value) localStorage.setItem('admin_avatar', avatar.value)
      else localStorage.removeItem('admin_avatar')
    }
  }
//退出清理
  function clearProfile() {
    nickname.value = ''
    username.value = ''
    avatar.value = ''
    roleNames.value = ''
    permissions.value = []
    localStorage.removeItem('admin_nickname')
    localStorage.removeItem('admin_username')
    localStorage.removeItem('admin_avatar')
    localStorage.removeItem('admin_role_names')
    localStorage.removeItem('admin_permissions')
  }
  // 获取当前登录管理员的用户信息 + 权限
  async function fetchProfile() {
    if (!token.value) return null
    try {
      const p = await request.get('/admin/auth/profile')
      setProfile(p)
      return p
    } catch (_) {
      setToken('')
      clearProfile()
      return null
    }
  }

  return { token, nickname, username, avatar, roleNames, permissions, setToken, setProfile, clearProfile, fetchProfile }
})


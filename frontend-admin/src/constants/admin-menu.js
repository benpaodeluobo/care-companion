/** 与后端 AdminPermissionEnforcerFilter 权限码一致；分组仅用于侧栏展示，顺序用于默认首页回退 */
export const ADMIN_MENU_GROUPS = [
  {
    title: '核心管理',
    items: [
      { path: '/statistics', label: '数据统计', icon: 'dash', perm: 'admin:dashboard' },
      { path: '/services', label: '服务管理', icon: 'svc', perm: 'admin:service' },
      { path: '/orders', label: '订单管理', icon: 'ord', perm: 'admin:order' }
    ]
  },
  {
    title: '用户治理',
    items: [
      { path: '/users', label: '用户管理', icon: 'usr', perm: 'admin:user' },
      { path: '/providers', label: '服务人员管理', icon: 'prv', perm: 'admin:provider' },
      { path: '/reviews', label: '评价管理', icon: 'rev', perm: 'admin:review' }
    ]
  },
  {
    title: '运营与财务',
    items: [
      { path: '/coupons', label: '优惠券管理', icon: 'cpn', perm: 'admin:coupon' },
      { path: '/finance', label: '财务统计', icon: 'fin', perm: 'admin:finance' },
      { path: '/messages', label: '消息管理', icon: 'msg', perm: 'admin:message' }
    ]
  },
  {
    title: '系统设置',
    items: [
      { path: '/config', label: '系统配置', icon: 'cfg', perm: 'admin:config' },
      { path: '/content', label: '内容管理', icon: 'doc', perm: 'admin:config' },
      { path: '/admin-accounts', label: '管理员管理', icon: 'acc', perm: 'admin:admin_manage' }
    ]
  }
]

export const ADMIN_MENU = ADMIN_MENU_GROUPS.flatMap((g) => g.items)

export function hasPerm(permissions, code) {
  if (!code) return true
  const s = permissions || []
  if (s.includes('*')) return true
  return s.includes(code)
}

//有权限访问的菜单路径
export function firstAllowedPath(permissions) {
    // 遍历所有菜单
    for (const m of ADMIN_MENU) {
        // 判断当前账号有没有这个菜单的权限
        if (hasPerm(permissions, m.perm)) {
            return m.path
        }
    }
    return null
}

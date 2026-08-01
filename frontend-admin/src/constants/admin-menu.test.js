import { describe, it, expect } from 'vitest'
import { hasPerm, firstAllowedPath, ADMIN_MENU } from './admin-menu.js'

describe('admin-menu', () => {
  it('hasPerm: * 放行', () => {
    expect(hasPerm(['*'], 'admin:order')).toBe(true)
  })

  it('hasPerm: 精确匹配', () => {
    expect(hasPerm(['admin:user', 'admin:order'], 'admin:order')).toBe(true)
    expect(hasPerm(['admin:user'], 'admin:order')).toBe(false)
  })

  it('firstAllowedPath: 按菜单顺序返回首个可访问路径', () => {
    expect(firstAllowedPath(['admin:order'])).toBe('/orders')
    expect(firstAllowedPath(['admin:admin_manage'])).toBe('/admin-accounts')
  })

  it('ADMIN_MENU 与路由权限码一一对应数量', () => {
    expect(ADMIN_MENU.length).toBeGreaterThanOrEqual(10)
    ADMIN_MENU.forEach((m) => {
      expect(m.path).toMatch(/^\//)
      expect(m.perm).toMatch(/^admin:[a-z_:]+$/)
    })
  })
})

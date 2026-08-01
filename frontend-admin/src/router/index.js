import {createRouter, createWebHistory} from 'vue-router'
import {ElMessage} from 'element-plus'
import {useUserStore} from '../stores/user'
import {firstAllowedPath, hasPerm} from '../constants/admin-menu'

const routes = [
    {
        path: '/login', component: () => import('../views/Login.vue'), meta: {public: true}
    },
    {
        // 主页面、懒加载
        path: '/',
        component: () => import('../views/Layout.vue'),
        // 子路由
        children: [
            // 用户访问网站首页 /
// 自动跳转到他有权限访问的第一个页面
            {
                path: '',
                redirect: () => {
                    const s = useUserStore()
                    return firstAllowedPath(s.permissions) || '/login'
                }
            },
            // 子页面
            {
                path: 'statistics',
                component: () => import('../views/Dashboard.vue'),
                // meta.title → 页面标题
                // meta.perm → 访问这个页面需要的权限
                meta: {title: '数据统计', perm: 'admin:dashboard'}
            },
            {
                path: 'users',
                component: () => import('../views/Users.vue'),
                meta: {title: '用户管理', perm: 'admin:user'}
            },
            {
                path: 'providers',
                component: () => import('../views/Providers.vue'),
                meta: {title: '服务人员管理', perm: 'admin:provider'}
            },
            {
                path: 'services',
                component: () => import('../views/ServiceTypes.vue'),
                meta: {title: '服务管理', perm: 'admin:service'}
            },
            {
                path: 'orders',
                component: () => import('../views/Orders.vue'),
                meta: {title: '订单管理', perm: 'admin:order'}
            },
            {
                path: 'reviews',
                component: () => import('../views/Reviews.vue'),
                meta: {title: '评价管理', perm: 'admin:review'}
            },
            {
                path: 'coupons',
                component: () => import('../views/Coupons.vue'),
                meta: {title: '优惠券管理', perm: 'admin:coupon'}
            },
            {
                path: 'finance',
                component: () => import('../views/Finance.vue'),
                meta: {title: '财务统计', perm: 'admin:finance'}
            },
            {
                path: 'config',
                component: () => import('../views/Config.vue'),
                meta: {title: '系统配置', perm: 'admin:config'}
            },
            {
                path: 'content',
                component: () => import('../views/ContentManage.vue'),
                meta: {title: '内容管理', perm: 'admin:config'}
            },
            {
                path: 'messages',
                component: () => import('../views/Messages.vue'),
                meta: {title: '消息管理', perm: 'admin:message'}
            },
            {
                path: 'admin-accounts',
                component: () => import('../views/AdminAccounts.vue'),
                meta: {title: '管理员管理', perm: 'admin:admin_manage'}
            },
            // 重定向页面（兼容旧链接）
            {path: 'dashboard', redirect: '/statistics'},
            {path: 'service-types', redirect: '/services'},
            {path: 'announcements', redirect: {path: '/content', query: {tab: 'announcement'}}},
            {path: 'faqs', redirect: {path: '/content', query: {tab: 'faq'}}},
            {path: 'roles', redirect: '/admin-accounts'},
            {path: 'permissions', redirect: '/admin-accounts'}
        ]
    }
]

const router = createRouter({history: createWebHistory(), routes})

//全局路由守卫
router.beforeEach(async (to) => {
    // 获取全局用户信息
    const s = useUserStore()
    // 判断当前目标页面是否是不需要登录的页面
    if (to.meta.public) {
        if (to.path === '/login' && s.token) {
            //如果当前还没拉取过权限列表
            if (s.permissions.length === 0) {
                //// 异步请求，拉取用户信息+权限
                const p = await s.fetchProfile()
                //// 拉取失败，放行留在登录页
                if (!p) return true
            }
            //// 获取该用户第一个有权限的页面路径
            const dest = firstAllowedPath(s.permissions)
            //访问
            if (dest) return dest
        }
        return true
    }
    // 非公开页面、没有token → 强制跳登录
    if (!s.token) return '/login'

    if (s.permissions.length === 0) {
        const p = await s.fetchProfile()
        if (!p) return '/login'
    }

    const need = [...to.matched].reverse().find((m) => m.meta?.perm)?.meta?.perm
    if (need && !hasPerm(s.permissions, need)) {
        const fb = firstAllowedPath(s.permissions)
        if (fb && fb !== to.path) {
            ElMessage.warning('无权限访问该页面')
            return fb
        }
        ElMessage.warning('当前账号无任何菜单权限')
        return '/login'
    }
    return true
})

export default router

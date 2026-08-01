<template>
  <el-container class="layout">
    <el-aside width="256px" class="aside">
      <div class="aside-head">
        <div class="logo-mark" aria-hidden="true">
          <svg viewBox="0 0 24 24" fill="currentColor" class="logo-svg">
            <path
                d="M12 1L3 5v6c0 5.55 3.84 10.74 9 12 5.16-1.26 9-6.45 9-12V5l-9-4zm0 10.99h7c-.53 4.12-3.28 7.79-7 8.94V12H5V6.3l7-3.11v8.8z"
            />
          </svg>
        </div>
        <div class="brand-text">
          <div class="brand-title">陪诊帮</div>
          <div class="brand-sub">MANAGEMENT SYSTEM</div>
        </div>
      </div>
      <el-scrollbar class="menu-scroll">

        <el-menu
            :default-active="menuActive"
            router
            class="side-menu"
            background-color="transparent"
            text-color="#94a3b8"
            active-text-color="#fff"
        >
          <el-menu-item-group v-for="group in menuGroups" :key="group.title">
            <!-- //自定义标题插槽 -->
            <template #title>
              <span class="nav-section-title">{{ group.title }}</span>
            </template>

            <el-menu-item v-for="item in group.items" :key="item.path" :index="item.path" class="nav-item">
              <span class="mi" v-html="menuIcon(item.icon)"></span>
              <span>{{ item.label }}</span>
            </el-menu-item>


          </el-menu-item-group>
        </el-menu>
      </el-scrollbar>
      <div class="aside-foot">
        <!-- 上传头像区域 -->
        <el-upload
            class="av-uploader"
            :show-file-list="false"
            accept="image/jpeg,image/png,image/webp,image/gif"
            :http-request="onAdminAvatarRequest"
        >
          <el-avatar :size="36" class="av" :src="adminAvatarSrc">{{ displayInitial }}</el-avatar>
        </el-upload>
        <!-- 用户名 + 角色 -->
        <div class="foot-meta">
          <div class="foot-name">{{ displayName }}</div>
          <div class="foot-role">{{ store.roleNames || '管理员' }}</div>
        </div>
        <!-- 退出按钮 -->
        <button type="button" class="logout-btn" title="退出登录" @click="logout">
          <svg viewBox="0 0 24 24" fill="currentColor" class="logout-ico">
            <path
                d="M17 7l-1.41 1.41L18.17 11H8v2h10.17l-2.58 2.58L17 17l5-5zM4 5h8V3H4c-1.1 0-2 .9-2 2v14c0 1.1.9 2 2 2h8v-2H4V5z"
            />
          </svg>
        </button>
      </div>
    </el-aside>
    <!-- 右侧内容区  -->
    <el-container class="right">
      <!-- 顶部标题栏，数据统计页面不显示标题栏 -->
      <el-header v-if="!isStatisticsPage" class="header">
        <div class="header-left">
          <span class="crumb">{{ pageTitle }}</span>
        </div>
      </el-header>

      <el-main class="main" :class="{ 'main--full': isStatisticsPage }">
        <!-- 路由视图容器 点击菜单，自动渲染对应页面-->
        <router-view/>
      </el-main>
    </el-container>
  </el-container>
</template>

<script setup>
import {computed, onMounted} from 'vue'
import {useRoute, useRouter} from 'vue-router'
import {ElMessage} from 'element-plus'
import {useUserStore} from '../stores/user'
import {ADMIN_MENU_GROUPS, hasPerm} from '../constants/admin-menu'
import {resolveFileUrl} from '../utils/files'
import {postAdminFile} from '../utils/adminUpload'

const route = useRoute()
const router = useRouter()
const store = useUserStore()


// 管理员权限筛选菜单
//计算权限展现菜单
const menuGroups = computed(() =>
//   遍历所有菜单分组
//  根据用户权限过滤左侧导航栏
// 如果一个分组下面没有任何菜单
//     就不显示这个分组
        ADMIN_MENU_GROUPS.map((g) => ({
          title: g.title,
          items: g.items.filter((m) => hasPerm(store.permissions, m.perm))//把每个菜单分组里的 item 用 hasPerm 过滤一遍
        })).filter((g) => g.items.length > 0)
)

const menuActive = computed(() => route.path)

const isStatisticsPage = computed(() => route.path === '/statistics')

const pageTitle = computed(() => route.meta?.title || '陪诊帮')

const displayName = computed(() => store.nickname || store.username || '管理员')
const displayInitial = computed(() => (displayName.value && displayName.value[0]) || '管')
const adminAvatarSrc = computed(() => resolveFileUrl(store.avatar))

async function onAdminAvatarRequest({file}) {
  try {
    const url = await postAdminFile('/admin/auth/avatar', file)
    store.setProfile({avatar: url})
    ElMessage.success('头像已更新')
  } catch {
    /* 拦截器已提示 */
  }
}

const ICONS = {
  dash: '<svg viewBox="0 0 24 24" fill="currentColor"><path d="M3 13h8V3H3v10zm0 8h8v-6H3v6zm10 0h8V11h-8v10zm0-18v6h8V3h-8z"/></svg>',
  svc: '<svg viewBox="0 0 24 24" fill="currentColor"><path d="M22.7 19l-9.1-9.1c.9-2.3.4-5-1.5-6.9-2-2-5-2.4-7.4-1.3L9 6 6 9 1.6 4.7C.4 7.1.9 10.1 2.9 12.1c1.9 1.9 4.6 2.4 6.9 1.5l9.1 9.1c.4.4 1 .4 1.4 0l2.3-2.3c.5-.4.5-1.1.1-1.4z"/></svg>',
  ord: '<svg viewBox="0 0 24 24" fill="currentColor"><path d="M19 3h-4.18C14.4 1.84 13.3 1 12 1c-1.3 0-2.4.84-2.82 2H5c-1.1 0-2 .9-2 2v14c0 1.1.9 2 2 2h14c1.1 0 2-.9 2-2V5c0-1.1-.9-2-2-2zm-7 0c.55 0 1 .45 1 1s-.45 1-1 1-1-.45-1-1 .45-1 1-1zm2 14H7v-2h7v2zm3-4H7v-2h10v2zm0-4H7V7h10v2z"/></svg>',
  usr: '<svg viewBox="0 0 24 24" fill="currentColor"><path d="M16 11c1.66 0 2.99-1.34 2.99-3S17.66 5 16 5c-1.66 0-3 1.34-3 3s1.34 3 3 3zm-8 0c1.66 0 2.99-1.34 2.99-3S9.66 5 8 5C6.34 5 5 6.34 5 8s1.34 3 3 3zm0 2c-2.33 0-7 1.17-7 3.5V19h14v-2.5c0-2.33-4.67-3.5-7-3.5zm8 0c-.29 0-.62.02-.97.05 1.16.84 1.97 1.97 1.97 3.45V19h6v-2.5c0-2.33-4.67-3.5-7-3.5z"/></svg>',
  prv: '<svg viewBox="0 0 24 24" fill="currentColor"><path d="M12 12c2.21 0 4-1.79 4-4s-1.79-4-4-4-4 1.79-4 4 1.79 4 4 4zm0 2c-2.67 0-8 1.34-8 4v2h16v-2c0-2.66-5.33-4-8-4z"/></svg>',
  rev: '<svg viewBox="0 0 24 24" fill="currentColor"><path d="M12 17.27L18.18 21l-1.64-7.03L22 9.24l-7.19-.61L12 2 9.19 8.63 2 9.24l5.46 4.73L5.82 21z"/></svg>',
  cpn: '<svg viewBox="0 0 24 24" fill="currentColor"><path d="M21.41 11.58l-9-9C12.05 2.22 11.55 2 11 2H4c-1.1 0-2 .9-2 2v7c0 .55.22 1.05.59 1.42l9 9c.36.36.86.58 1.41.58.55 0 1.05-.22 1.41-.59l7-7c.37-.36.59-.86.59-1.41 0-.55-.23-1.06-.59-1.42zM5.5 7C4.67 7 4 6.33 4 5.5S4.67 4 5.5 4 7 4.67 7 5.5 6.33 7 5.5 7z"/></svg>',
  fin: '<svg viewBox="0 0 24 24" fill="currentColor"><path d="M11.8 10.9c-2.27-.59-3-1.2-3-2.15 0-1.09 1.01-1.85 2.7-1.85 1.78 0 2.44.85 2.5 2.1h2.21c-.07-1.72-1.12-3.3-3.21-3.81V3h-3v2.16c-1.94.42-3.5 1.68-3.5 3.61 0 2.31 1.91 3.46 4.7 4.13 2.5.6 3 1.48 3 2.41 0 .69-.49 1.79-2.7 1.79-2.06 0-2.87-.92-2.98-2.1h-2.2c.12 2.19 1.76 3.42 3.68 3.83V21h3v-2.15c1.95-.37 3.5-1.5 3.5-3.55 0-2.84-2.43-3.81-4.7-4.4z"/></svg>',
  msg: '<svg viewBox="0 0 24 24" fill="currentColor"><path d="M20 4H4c-1.1 0-1.99.9-1.99 2L2 18c0 1.1.9 2 2 2h16c1.1 0 2-.9 2-2V6c0-1.1-.9-2-2-2zm0 4l-8 5-8-5V6l8 5 8-5v2z"/></svg>',
  cfg: '<svg viewBox="0 0 24 24" fill="currentColor"><path d="M19.14 12.94c.04-.31.06-.63.06-.94 0-.31-.02-.63-.06-.94l2.03-1.58c.18-.14.23-.41.12-.61l-1.92-3.32c-.12-.22-.37-.29-.59-.22l-2.39.96c-.5-.38-1.03-.7-1.62-.94l-.36-2.54c-.04-.24-.24-.41-.48-.41h-3.84c-.24 0-.43.17-.47.41l-.36 2.54c-.59.24-1.13.57-1.62.94l-2.39-.96c-.22-.08-.47 0-.59.22L2.74 8.87c-.12.21-.08.47.12.61l2.03 1.58c-.04.31-.06.63-.06.94s.02.63.06.94l-2.03 1.58c-.18.14-.23.41-.12.61l1.92 3.32c.12.22.37.29.59.22l2.39-.96c.5.38 1.03.7 1.62.94l.36 2.54c.05.24.24.41.48.41h3.84c.24 0 .44-.17.47-.41l.36-2.54c.59-.24 1.13-.56 1.62-.94l2.39.96c.22.08.47 0 .59-.22l1.92-3.32c.12-.22.07-.47-.12-.61l-2.01-1.58zM12 15.6c-1.98 0-3.6-1.62-3.6-3.6s1.62-3.6 3.6-3.6 3.6 1.62 3.6 3.6-1.62 3.6-3.6 3.6z"/></svg>',
  doc: '<svg viewBox="0 0 24 24" fill="currentColor"><path d="M14 2H6c-1.1 0-1.99.9-1.99 2L4 20c0 1.1.89 2 1.99 2H18c1.1 0 2-.9 2-2V8l-6-6zm2 16H8v-2h8v2zm0-4H8v-2h8v2zm-3-5V3.5L18.5 9H13z"/></svg>',
  acc: '<svg viewBox="0 0 24 24" fill="currentColor"><path d="M16 11c1.66 0 2.99-1.34 2.99-3S17.66 5 16 5c-1.66 0-3 1.34-3 3s1.34 3 3 3zm-8 0c1.66 0 2.99-1.34 2.99-3S9.66 5 8 5C6.34 5 5 6.34 5 8s1.34 3 3 3zm0 2c-2.33 0-7 1.17-7 3.5V19h14v-2.5c0-2.33-4.67-3.5-7-3.5zm8 0c-.29 0-.62.02-.97.05 1.16.84 1.97 1.97 1.97 3.45V19h6v-2.5c0-2.33-4.67-3.5-7-3.5z"/></svg>'
}

function menuIcon(key) {
  return ICONS[key] || ICONS.dash
}

function logout() {
  store.setToken('')
  store.clearProfile()
  router.push('/login')
}

onMounted(() => {
  // 获取当前登录管理员的用户信息 + 权限
  store.fetchProfile()
})
</script>

<style scoped lang="scss">
.layout {
  min-height: 100vh;
  background: #f1f5f9;
}

.aside {
  background: #0f172a;
  display: flex;
  flex-direction: column;
  border-right: 1px solid rgba(255, 255, 255, 0.06);
}

.aside-head {
  padding: 28px 20px 20px;
  display: flex;
  align-items: center;
  gap: 12px;
  flex-shrink: 0;
}

.logo-mark {
  width: 40px;
  height: 40px;
  border-radius: 10px;
  background: #2563eb;
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.logo-svg {
  width: 22px;
  height: 22px;
}

.brand-text {
  line-height: 1.25;
  min-width: 0;
}

.brand-title {
  color: #fff;
  font-weight: 700;
  font-size: 15px;
  letter-spacing: 0.02em;
}

.brand-sub {
  color: #64748b;
  font-size: 10px;
  margin-top: 4px;
  letter-spacing: 0.12em;
  text-transform: uppercase;
}

.menu-scroll {
  flex: 1;
  height: 0;
}

.side-menu {
  border: none;
  padding: 0 12px 16px;
  background: transparent !important;
}

.nav-section-title {
  font-size: 11px;
  color: #64748b;
  text-transform: uppercase;
  letter-spacing: 0.08em;
  font-weight: 600;
}

.side-menu :deep(.el-menu-item-group__title) {
  padding: 16px 12px 8px !important;
  background: transparent !important;
}

.side-menu :deep(.el-menu-item-group:first-child .el-menu-item-group__title) {
  padding-top: 0 !important;
}

.side-menu :deep(.el-menu-item) {
  margin: 0 0 4px;
  height: 44px;
  line-height: 44px;
  border-radius: 10px;
  padding-left: 14px !important;
  color: #94a3b8 !important;
}

.side-menu :deep(.el-menu-item:hover) {
  background: rgba(255, 255, 255, 0.06) !important;
  color: #e2e8f0 !important;
}

.side-menu :deep(.el-menu-item.is-active) {
  background: #2563eb !important;
  color: #fff !important;
}

.mi {
  display: inline-flex;
  width: 22px;
  height: 22px;
  margin-right: 10px;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  opacity: 0.95;
}

.mi :deep(svg) {
  width: 18px;
  height: 18px;
}

.aside-foot {
  margin-top: auto;
  padding: 16px 16px 20px;
  border-top: 1px solid rgba(255, 255, 255, 0.08);
  display: flex;
  align-items: center;
  gap: 10px;
  flex-shrink: 0;
}

.av-uploader :deep(.el-upload) {
  border: none;
  background: transparent;
  padding: 0;
  cursor: pointer;
  border-radius: 50%;
  line-height: 0;
}

.av-uploader :deep(.el-upload:hover) .av {
  opacity: 0.92;
  box-shadow: 0 0 0 2px rgba(37, 99, 235, 0.5);
}

.av {
  background: #2563eb !important;
  color: #fff !important;
  font-weight: 700;
  flex-shrink: 0;
}

.foot-meta {
  flex: 1;
  min-width: 0;
  line-height: 1.25;
}

.foot-name {
  font-size: 12px;
  font-weight: 700;
  color: #f1f5f9;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.foot-role {
  font-size: 10px;
  color: #64748b;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.logout-btn {
  border: none;
  background: transparent;
  padding: 6px;
  cursor: pointer;
  color: #64748b;
  border-radius: 8px;
  display: flex;
  align-items: center;
  justify-content: center;
  transition: color 0.15s, background 0.15s;
}

.logout-btn:hover {
  color: #fff;
  background: rgba(255, 255, 255, 0.08);
}

.logout-ico {
  width: 20px;
  height: 20px;
}

.right {
  min-width: 0;
}

.header {
  height: 50px !important;
  display: flex;
  align-items: center;
  padding: 0 24px !important;
  background: #fff;
  border-bottom: 1px solid #e2e8f0;
}

.crumb {
  font-size: 16px;
  font-weight: 600;
  color: #1e293b;
}

.main {
  background: #f1f5f9;
  min-height: calc(100vh - 50px);
  padding: 16px 20px 24px !important;
}

.main--full {
  min-height: 100vh;
  padding: 0 !important;
}
</style>

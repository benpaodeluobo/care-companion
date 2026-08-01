<template>
  <div class="login-wrap">
    <aside class="login-hero" aria-hidden="false">
      <div class="hero-top">
        <div class="logo-mark">
          <svg viewBox="0 0 24 24" fill="currentColor" class="logo-svg">
            <path
                d="M12 1L3 5v6c0 5.55 3.84 10.74 9 12 5.16-1.26 9-6.45 9-12V5l-9-4zm0 10.99h7c-.53 4.12-3.28 7.79-7 8.94V12H5V6.3l7-3.11v8.8z"
            />
          </svg>
        </div>
        <div class="hero-brand">
          <div class="brand-name">陪诊帮</div>
          <div class="brand-sub">MANAGEMENT SYSTEM</div>
        </div>
      </div>
      <div class="hero-mid">
        <h2 class="hero-title">
          高效陪诊服务
          <br/>
          智能运营管理
        </h2>
        <p class="hero-desc">
          一站式陪诊服务调度系统，助力服务者高效接单，管理者实时掌控运营数据。
        </p>
      </div>
      <footer class="hero-foot">© 2026 夏政杰 版权所有</footer>
    </aside>

    <main class="login-main">
      <div class="login-card">
        <header class="card-head">
          <h1 class="card-title">欢迎登录</h1>
          <p class="card-sub">请输入您的账号密码以访问系统</p>
        </header>

        <el-form :model="form" label-position="top" class="login-form" @submit.prevent="onSubmit">
          <el-form-item label="账号">
            <el-input v-model="form.username" size="large" placeholder="请输入账号" clearable class="inp"/>
          </el-form-item>
          <el-form-item label="密码">
            <el-input
                v-model="form.password"
                type="password"
                size="large"
                placeholder="请输入密码"
                show-password
                class="inp"
            />
          </el-form-item>
          <div class="form-row">
            <el-checkbox v-model="remember">记住密码</el-checkbox>

          </div>
          <el-button type="primary" size="large" native-type="submit" :loading="loading" class="submit-btn">
            登录
          </el-button>
        </el-form>

      </div>
    </main>
  </div>
</template>

<script setup>
import {ref, reactive, onMounted} from 'vue'
import {useRouter} from 'vue-router'
import {ElMessage} from 'element-plus'
import {firstAllowedPath} from '../constants/admin-menu'
import {useUserStore} from '../stores/user'
import request from '../api/request'
//记住密码
const REMEMBER_KEY = 'carecompanion_admin_login_remember'

const router = useRouter()
const store = useUserStore()
const loading = ref(false)
const remember = ref(false)
const form = reactive({username: 'admin', password: 'admin123'})


onMounted(() => {
  try {
    const raw = localStorage.getItem(REMEMBER_KEY)
    if (!raw) return
    const j = JSON.parse(raw)
    if (j && typeof j.username === 'string') form.username = j.username
    if (j && typeof j.password === 'string') form.password = j.password
    remember.value = true
  } catch {
    localStorage.removeItem(REMEMBER_KEY)
  }
})


/**
 * 登录提交
 */
async function onSubmit() {
  loading.value = true
  try {

    const data = await request.post('/admin/auth/login', form)
    // 2. 登录成功后，将JWT、管理员ID、用户名、昵称、头像、角色、权限集合存储到store中
    store.setToken(data.token)
    store.setProfile({
      username: data.username,
      nickname: data.nickname,
      roleNames: data.nickname || '',
      permissions: data.permissions || [],
      avatar: data.avatar != null ? data.avatar : ''
    })
    const dest = firstAllowedPath(store.permissions)
    if (!dest) {
      ElMessage.error('当前账号未分配任何菜单权限')
      store.setToken('')
      store.clearProfile()
      return
    }
    //登录成功时候判断是否勾选记住密码，如果记住密码则存到浏览器内
    if (remember.value) {
      localStorage.setItem(
          REMEMBER_KEY,
          JSON.stringify({username: form.username, password: form.password})
      )
    } else {
      localStorage.removeItem(REMEMBER_KEY)
    }
    router.push(dest)
  } catch (e) {
    ElMessage.error(e?.message || '登录失败，请稍后重试')
  } finally {
    loading.value = false
  }
}
</script>

<style scoped lang="scss">
.login-wrap {
  min-height: 100vh;
  display: flex;
  background: #f1f5f9;
}

.login-hero {
  width: 40%;
  min-width: 320px;
  max-width: 520px;
  background: #0f172a;
  color: #fff;
  display: flex;
  flex-direction: column;
  padding: 40px 48px 32px;
  flex-shrink: 0;
}

.hero-top {
  display: flex;
  align-items: center;
  gap: 14px;
}

.logo-mark {
  width: 44px;
  height: 44px;
  border-radius: 10px;
  background: #2563eb;
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.logo-svg {
  width: 24px;
  height: 24px;
}

.hero-brand {
  line-height: 1.25;
  min-width: 0;
}

.brand-name {
  font-size: 18px;
  font-weight: 700;
  letter-spacing: 0.02em;
}

.brand-sub {
  margin-top: 4px;
  font-size: 10px;
  letter-spacing: 0.14em;
  text-transform: uppercase;
  color: #64748b;
}

.hero-mid {
  flex: 1;
  display: flex;
  flex-direction: column;
  justify-content: center;
  padding: 32px 0 48px;
}

.hero-title {
  margin: 0;
  font-size: clamp(1.75rem, 2.8vw, 2.25rem);
  font-weight: 800;
  line-height: 1.35;
  color: #f8fafc;
}

.hero-desc {
  margin: 20px 0 0;
  max-width: 360px;
  font-size: 14px;
  line-height: 1.7;
  color: #94a3b8;
}

.hero-foot {
  font-size: 12px;
  color: #475569;
}

.login-main {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 32px 24px;
  min-width: 0;
}

.login-card {
  width: 100%;
  max-width: 420px;
  background: #fff;
  border-radius: 16px;
  padding: 40px 40px 36px;
  box-shadow: 0 4px 6px -1px rgba(15, 23, 42, 0.06),
  0 10px 24px -8px rgba(15, 23, 42, 0.12);
  border: 1px solid #e2e8f0;
}

.card-head {
  margin-bottom: 28px;
}

.card-title {
  margin: 0;
  font-size: 26px;
  font-weight: 800;
  color: #0f172a;
  letter-spacing: -0.02em;
}

.card-sub {
  margin: 10px 0 0;
  font-size: 14px;
  color: #64748b;
  line-height: 1.5;
}

.login-form :deep(.el-form-item) {
  margin-bottom: 20px;
}

.login-form :deep(.el-form-item__label) {
  color: #334155;
  font-weight: 600;
  font-size: 13px;
  margin-bottom: 8px;
}

.login-form :deep(.inp .el-input__wrapper) {
  border-radius: 8px;
  background-color: #f8fafc;
  box-shadow: 0 0 0 1px #e2e8f0 inset;
}

.login-form :deep(.inp .el-input__wrapper:hover) {
  box-shadow: 0 0 0 1px #cbd5e1 inset;
}

.login-form :deep(.inp .el-input__wrapper.is-focus) {
  box-shadow: 0 0 0 1px var(--el-color-primary) inset;
  background-color: #fff;
}

.form-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 22px;
  margin-top: -4px;
}

.login-form :deep(.el-checkbox__label) {
  color: #475569;
  font-size: 13px;
}

.link-forgot {
  border: none;
  background: none;
  padding: 0;
  font-size: 13px;
  color: var(--el-color-primary);
  cursor: pointer;
  font-family: inherit;
}

.link-forgot:hover {
  color: var(--el-color-primary-dark-2);
  text-decoration: underline;
}

.submit-btn {
  width: 100%;
  height: 46px;
  font-size: 16px;
  font-weight: 700;
  border-radius: 10px;
}

.hint {
  margin: 20px 0 0;
  font-size: 12px;
  color: #94a3b8;
  text-align: center;
  line-height: 1.5;
}

@media (max-width: 900px) {
  .login-wrap {
    flex-direction: column;
  }

  .login-hero {
    width: 100%;
    max-width: none;
    min-height: auto;
    padding: 28px 24px 20px;
  }

  .hero-mid {
    padding: 20px 0 12px;
  }

  .hero-title {
    font-size: 1.5rem;
  }

  .hero-foot {
    padding-top: 8px;
  }

  .login-main {
    padding: 24px 16px 40px;
  }

  .login-card {
    padding: 28px 24px 24px;
  }
}
</style>

<template>

  <div class="stats-page" v-loading="loading">
    <header class="stats-head">
      <h2 class="stats-head-title">运营看板 / Overview</h2>
      <div class="stats-head-meta">
        <span class="muted">系统时间：{{ nowText }}</span>
        <span class="vsep"/>
        <span class="ok-dot-wrap">
          <span class="ok-dot"/>
          系统运行正常
        </span>
      </div>
    </header>
    <!--今日订单统计、已完成订单数量、今日订单金额GMV、接单人员、总订单数量、成功接单率-->
    <div class="stats-body">
      <div class="kpi-grid">
        <div v-for="(c, i) in kpiCards" :key="i" class="kpi-card">
          <div class="kpi-top">
            <div>
              <p class="kpi-label">{{ c.label }}</p>
              <h3 class="kpi-value">
                {{ c.value }}
                <small v-if="c.extra" :class="c.extraClass">{{ c.extra }}</small>
              </h3>
            </div>
            <div class="kpi-ico" :class="c.icoClass" v-html="c.ico"></div>
          </div>
        </div>
      </div>


      <div class="mid-grid">
        <!--趋势图-->
        <div class="panel panel-chart">
          <h4 class="panel-title">业务趋势（近 7 日）</h4>
          <div ref="trendRef" class="chart-box"></div>
        </div>

        <!--待审核认证-->
        <div v-if="canProvider" class="panel panel-side">
          <h4 class="panel-title panel-title-row">
            <span>待审核认证</span>
            <router-link to="/providers" class="link-all">管理全部</router-link>
          </h4>
          <div v-if="!pendingProviders.length" class="empty-hint">暂无待审核</div>
          <div v-else class="pending-list">
            <div v-for="p in pendingProviders" :key="p.id" class="pending-row">
              <!-- 头像 -->
              <el-avatar :size="40" class="p-av" :src="providerAvatar(p)">{{ (p.realName || '?')[0] }}</el-avatar>
              <!-- 信息 -->
              <div class="p-meta">
                <p class="p-name">{{ p.realName || '未命名' }}</p>
                <p class="p-sub">手机号 {{ p.phone || '—' }} · {{ relTime(p.createTime) }}</p>
              </div>
              <!-- 审核按钮 -->
              <router-link to="/providers?certStatus=0" class="btn-audit">审核</router-link>
            </div>
          </div>
        </div>

        <div v-else class="panel panel-side panel-muted">
          <h4 class="panel-title">待审核认证</h4>
          <p class="empty-hint">当前账号无服务人员管理权限</p>
        </div>
      </div>

      <!--      最新订单实时监控-->
      <div v-if="canOrder" class="panel panel-table-wrap">
        <div class="panel-head-row">
          <h4 class="panel-title nomargin">最新订单实时监控</h4>
          <span class="refresh-pill">刷新：{{ refreshSec }} 秒后</span>
        </div>
        <el-table :data="recentOrders" stripe size="small" class="order-table">
          <el-table-column prop="orderNo" label="订单号" min-width="100" show-overflow-tooltip/>
          <el-table-column label="服务信息" min-width="120" show-overflow-tooltip>
            <template #default="{ row }">{{ row.hospitalName }}</template>
          </el-table-column>
          <el-table-column label="用户信息" min-width="100" show-overflow-tooltip>
            <template #default="{ row }">{{ userLine(row) }}</template>
          </el-table-column>
          <el-table-column prop="providerName" label="服务者" width="100" show-overflow-tooltip/>
          <el-table-column label="金额" width="100" align="left">
            <template #default="{ row }">¥ {{ money(row.payAmount) }}</template>
          </el-table-column>
          <el-table-column label="状态" width="80">
            <template #default="{ row }">
              <span class="st-dot" :class="'st-' + row.status"/>
              {{ statusLabel(row.status) }}
            </template>

          </el-table-column>
          <el-table-column label="创建时间" width="160" align="left">
            <template #default="{ row }"> {{ row.createTime }}</template>
          </el-table-column>
          <el-table-column label="操作" width="88" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="goOrder(row)">详情</el-button>
            </template>
          </el-table-column>
        </el-table>
      </div>
      <div v-else class="panel panel-table-wrap panel-muted">
        <div class="panel-head-row">
          <h4 class="panel-title nomargin">最新订单实时监控</h4>
        </div>
        <p class="empty-hint pad">当前账号无订单管理权限</p>
      </div>
    </div>
  </div>
</template>

<script setup>
import {ref, computed, onMounted, onBeforeUnmount} from 'vue'
import {useRouter} from 'vue-router'
import * as echarts from 'echarts/core'
import {LineChart} from 'echarts/charts'
import {GridComponent, TooltipComponent, LegendComponent} from 'echarts/components'
import {CanvasRenderer} from 'echarts/renderers'
import request from '../api/request'
import {ElMessage} from 'element-plus'
import {useUserStore} from '../stores/user'
import {hasPerm} from '../constants/admin-menu'
import {resolveFileUrl} from '../utils/files'

echarts.use([LineChart, GridComponent, TooltipComponent, LegendComponent, CanvasRenderer])

const ORDER_STATUS = {
  0: '待支付',
  1: '待抢单',
  2: '抢单中',
  3: '待服务',
  4: '服务中',
  5: '已完成',
  6: '已取消',
  7: '退款中'
}

const ICO = {
  plus: '<svg viewBox="0 0 24 24" fill="currentColor"><path d="M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm5 11h-4v4h-2v-4H7v-2h4V7h2v4h4v2z"/></svg>',
  user: '<svg viewBox="0 0 24 24" fill="currentColor"><path d="M12 12c2.21 0 4-1.79 4-4s-1.79-4-4-4-4 1.79-4 4 1.79 4 4 4zm0 2c-2.67 0-8 1.34-8 4v2h16v-2c0-2.66-5.33-4-8-4z"/></svg>',
  check: '<svg viewBox="0 0 24 24" fill="currentColor"><path d="M12 1L3 5v6c0 5.55 3.84 10.74 9 12 5.16-1.26 9-6.45 9-12V5l-9-4zm-1 16l-4-4 1.41-1.41L11 14.17l6.59-6.59L19 9l-8 8z"/></svg>',
  money: '<svg viewBox="0 0 24 24" fill="currentColor"><path d="M11.8 10.9c-2.27-.59-3-1.2-3-2.15 0-1.09 1.01-1.85 2.7-1.85 1.78 0 2.44.85 2.5 2.1h2.21c-.07-1.72-1.12-3.3-3.21-3.81V3h-3v2.16c-1.94.42-3.5 1.68-3.5 3.61 0 2.31 1.91 3.46 4.7 4.13 2.5.6 3 1.48 3 2.41 0 .69-.49 1.79-2.7 1.79-2.06 0-2.87-.92-2.98-2.1h-2.2c.12 2.19 1.76 3.42 3.68 3.83V21h3v-2.15c1.95-.37 3.5-1.5 3.5-3.55 0-2.84-2.43-3.81-4.7-4.4z"/></svg>'
}

const router = useRouter()

const store = useUserStore()
const loading = ref(true)// 页面默认开启加载动画
const stats = ref({})// 统计数据容器
const trendRef = ref()// 图表DOM绑定
const pendingProviders = ref([])
const recentOrders = ref([])
const refreshSec = ref(30)
const nowText = ref('')
// 判断有无服务人员权限
const canProvider = computed(() => hasPerm(store.permissions, 'admin:provider'))
// 判断有无订单权限
const canOrder = computed(() => hasPerm(store.permissions, 'admin:order'))


let trendChart = null
let removeResize = null
let clockTimer = null
let refreshTimer = null
let trendExtra = {yesterdayOrders: null, todayOrders: null}
// 今日订单统计、已完成订单数量、今日订单金额GMV、接单人员、总订单数量、成功接单率
const kpiCards = computed(() => {
  const s = stats.value || {}
  // 今日订单统计
  const today = s.todayOrderCount ?? 0
  // let extra = ''
  // let extraClass = 'kpi-extra kpi-extra--muted'
  // const y = trendExtra.yesterdayOrders
  // const t = trendExtra.todayOrders
  // if (y != null && y > 0 && t != null) {
  //   const pct = Math.round(((t - y) / y) * 1000) / 10
  //   extra = (pct >= 0 ? '+' : '') + pct + '%'
  //   extraClass = 'kpi-extra ' + (pct >= 0 ? 'kpi-extra--up' : 'kpi-extra--down')
  // } else if (y === 0 && t > 0) {
  //   extra = '新增'
  //   extraClass = 'kpi-extra kpi-extra--up'
  // }

  return [
    {
      label: '今日订单统计',
      value: fmtInt(today),
      // extra,
      // extraClass,
      ico: ICO.plus,
      icoClass: 'ico-blue'
    },
    {
      label: '可接单人员',
      value: fmtInt(s.activeProviderCount ?? 0),
      extra: '',
      extraClass: 'kpi-extra kpi-extra--tag',
      ico: ICO.user,
      icoClass: 'ico-green'
    },
    {
      label: '成功结单率',
      value: (s.orderCompletionRate != null ? Number(s.orderCompletionRate).toFixed(1) : '0.0') + '%',
      extra: '',
      extraClass: '',
      ico: ICO.check,
      icoClass: 'ico-orange'
    },
    {
      label: '今日流水 (GMV)',
      value: '¥ ' + money(s.todayPayAmount),
      extra: '',
      extraClass: '',
      ico: ICO.money,
      icoClass: 'ico-purple'
    }
  ]
})

function fmtInt(n) {
  return Number(n || 0).toLocaleString('zh-CN')
}

function money(v) {
  if (v == null || v === '') return '0.00'
  return Number(v).toFixed(2)
}

function statusLabel(c) {
  return ORDER_STATUS[c] ?? c
}

function userLine(row) {
  const nick = row.userNickname && String(row.userNickname).trim()
  const phone = row.userPhone && String(row.userPhone).trim()
  if (nick && phone) return `${nick}（${phone}）`
  return phone || nick || '—'
}

function serviceInfo(row) {
  return row.hospitalName || row.serviceCity || '陪诊服务'
}

function providerAvatar(p) {
  return resolveFileUrl(p?.avatar)
}

//几分钟前
function relTime(iso) {
  if (!iso) return '—'
  const t = new Date(iso.replace(/-/g, '/')).getTime()
  if (Number.isNaN(t)) return '—'
  const diff = Date.now() - t
  //计算两个时间点之间相差了多少分钟。
  const m = Math.floor(diff / 60000)
  if (m < 1) return '刚刚'
  if (m < 60) return `${m} 分钟前`
  const h = Math.floor(m / 60)
  if (h < 24) return `${h} 小时前`
  const d = Math.floor(h / 24)
  return `${d} 天前`
}

//获取当前时间
function tickClock() {
  const d = new Date()
  //时间保持显示2位
  const p = (n) => String(n).padStart(2, '0')
  nowText.value = `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())} ${p(d.getHours())}:${p(d.getMinutes())}:${p(d.getSeconds())}`
}

//七日趋势图
function setTrendChart(tr) {
  // 图表容器是否存在
  if (!trendRef.value) return
  if (!trendChart) trendChart = echarts.init(trendRef.value)
  // 配置ECharts 图表
  trendChart.setOption({
    color: ['#3b82f6', '#10b981', '#f59e0b'],
    //鼠标悬浮显示提示
    tooltip: {trigger: 'axis'},
    //底部图例
    legend: {data: ['新增订单', '新注册用户', '今日流水(元)'], bottom: 0},
    //X轴  日期  不留间隙
    xAxis: {type: 'category', data: tr.labels || [], boundaryGap: false},
    //Y轴   左边Y轴：订单/用户数量     右边Y轴：支付金额
    yAxis: [
      {type: 'value'},
      {
        type: 'value',
        splitLine: {show: false} //隐藏背景横线
      }
    ],
    series: [
      {name: '新增订单', type: 'line', smooth: true, data: tr.ordersPerDay || []},
      {name: '新注册用户', type: 'line', smooth: true, data: tr.newUsersPerDay || []},
      {
        name: '今日流水(元)',
        type: 'line',
        smooth: true,
        yAxisIndex: 1,
        data: (tr.payAmountPerDay || []).map((x) => Number(x))//字符串转数值型
      }
    ],
    grid: {left: 48, right: 52, bottom: 48, top: 16}
  })
}

async function loadPending() {
  if (!canProvider.value) return
  try {
    const d = await request.get('/admin/provider/page', {params: {certStatus: 0, page: 1, size: 5}})
    // ...p保留原有数据
    pendingProviders.value = (d.records || []).map(p => ({
      ...p,
      avatarUrl: p.avatar
    }))
  } catch {
    pendingProviders.value = []
  }
}

async function loadOrders() {
  if (!canOrder.value) return
  try {
    const d = await request.get('/admin/order/page', {params: {page: 1, size: 8}})
    recentOrders.value = d.records || []
  } catch {
    recentOrders.value = []
  }
}

function goOrder(row) {
  if (!canOrder.value) {
    ElMessage.warning('无订单管理权限')
    return
  }
  router.push({path: '/orders', query: {orderNo: row.orderNo || ''}})
}

//加载KPI统计数据、图表、趋势图
async function loadCore() {
  // 统计数据（今日订单统计、已完成订单数量、今日订单金额GMV、接单人员、总订单数量、成功接单率）
  const s = await request.get('/admin/dashboard/stats')
  stats.value = s
  //业务趋势（近 7 日）
  const tr = await request.get('/admin/dashboard/trends')
  const orders = tr.ordersPerDay || []
  if (orders.length >= 2) {
    trendExtra.yesterdayOrders = orders[orders.length - 2]
    trendExtra.todayOrders = orders[orders.length - 1]
  } else {
    trendExtra.yesterdayOrders = null
    trendExtra.todayOrders = orders.length ? orders[orders.length - 1] : null
  }
  setTrendChart(tr)
}

function onResize() {
  if (trendChart) trendChart.resize()
}

onMounted(async () => {
//获取当前时间
  tickClock()
  clockTimer = setInterval(tickClock, 1000)

  try {
    // 加载KPI、图表、趋势图
    await loadCore()
    // 并行同时加载 待审核人员 最新订单列表
    await Promise.all([loadPending(), loadOrders()])
  } catch {
    ElMessage.error('数据看板加载失败，请稍后重试')
  } finally {
    // 关闭页面loading转圈
    loading.value = false
  }
  //监听窗口缩放ECharts 图表自动适配缩放
  window.addEventListener('resize', onResize)
  removeResize = () => window.removeEventListener('resize', onResize)
  //订单30s自动刷新定时器
  refreshTimer = setInterval(() => {
    refreshSec.value -= 1
    if (refreshSec.value <= 0) {
      refreshSec.value = 30
      loadOrders()
    }
  }, 1000)
})

onBeforeUnmount(() => {
  if (clockTimer) clearInterval(clockTimer)
  if (refreshTimer) clearInterval(refreshTimer)
  if (removeResize) removeResize()
  if (trendChart) {
    trendChart.dispose()
    trendChart = null
  }
})
</script>

<style scoped lang="scss">
.stats-page {
  min-height: 100vh;
  background: #f1f5f9;
}

.stats-head {
  position: sticky;
  top: 0;
  z-index: 10;
  height: 64px;
  padding: 0 32px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  background: #fff;
  border-bottom: 1px solid #e2e8f0;
}

.stats-head-title {
  margin: 0;
  font-size: 18px;
  font-weight: 700;
  color: #1e293b;
}

.stats-head-meta {
  display: flex;
  align-items: center;
  gap: 16px;
  font-size: 14px;
}

.muted {
  color: #64748b;
}

.vsep {
  width: 1px;
  height: 16px;
  background: #e2e8f0;
}

.ok-dot-wrap {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  color: #16a34a;
  font-weight: 500;
}

.ok-dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: #22c55e;
}

.stats-body {
  padding: 32px;
}

.kpi-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 24px;
  margin-bottom: 32px;
}

@media (max-width: 1200px) {
  .kpi-grid {
    grid-template-columns: repeat(2, 1fr);
  }
}

@media (max-width: 640px) {
  .kpi-grid {
    grid-template-columns: 1fr;
  }
}

.kpi-card {
  background: #fff;
  border-radius: 12px;
  border: 1px solid #f1f5f9;
  box-shadow: 0 1px 2px rgba(15, 23, 42, 0.06);
  padding: 24px;
}

.kpi-top {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
}

.kpi-label {
  margin: 0;
  font-size: 11px;
  font-weight: 600;
  color: #94a3b8;
  text-transform: uppercase;
  letter-spacing: 0.06em;
}

.kpi-value {
  margin: 10px 0 0;
  font-size: 26px;
  font-weight: 800;
  color: #0f172a;
  line-height: 1.2;
}

.kpi-extra {
  font-size: 12px;
  font-weight: 600;
  margin-left: 6px;
  vertical-align: middle;
}

.kpi-extra--up {
  color: #16a34a;
}

.kpi-extra--down {
  color: #dc2626;
}

.kpi-extra--muted {
  color: #94a3b8;
  font-weight: 500;
  text-transform: none;
  letter-spacing: 0;
}

.kpi-extra--tag {
  color: #2563eb;
  font-weight: 600;
  text-transform: none;
  letter-spacing: 0;
}

.kpi-ico {
  width: 40px;
  height: 40px;
  border-radius: 10px;
  display: flex;
  align-items: center;
  justify-content: center;
}

.kpi-ico :deep(svg) {
  width: 22px;
  height: 22px;
}

.ico-blue {
  background: #eff6ff;
  color: #2563eb;
}

.ico-green {
  background: #ecfdf5;
  color: #059669;
}

.ico-orange {
  background: #fff7ed;
  color: #ea580c;
}

.ico-purple {
  background: #faf5ff;
  color: #9333ea;
}

.mid-grid {
  display: grid;
  grid-template-columns: 2fr 1fr;
  gap: 32px;
  margin-bottom: 32px;
}

@media (max-width: 1024px) {
  .mid-grid {
    grid-template-columns: 1fr;
  }
}

.panel {
  background: #fff;
  border-radius: 12px;
  border: 1px solid #f1f5f9;
  box-shadow: 0 1px 2px rgba(15, 23, 42, 0.06);
  padding: 24px;
}

.panel-muted {
  color: #64748b;
}

.panel-title {
  margin: 0 0 24px;
  font-size: 16px;
  font-weight: 700;
  color: #1e293b;
}

.panel-title.nomargin {
  margin: 0;
}

.panel-title-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 20px;
}

.link-all {
  font-size: 12px;
  font-weight: 500;
  color: #2563eb;
  text-decoration: none;
}

.link-all:hover {
  text-decoration: underline;
}

.chart-box {
  width: 100%;
  height: 320px;
}

.empty-hint {
  font-size: 13px;
  color: #94a3b8;
  text-align: center;
  padding: 24px 0;
}

.empty-hint.pad {
  padding: 32px;
}

.pending-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.pending-row {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px;
  background: #f8fafc;
  border-radius: 10px;
}

.p-av {
  background: #e2e8f0 !important;
  color: #475569 !important;
  font-weight: 700;
  flex-shrink: 0;
}

.p-meta {
  flex: 1;
  min-width: 0;
}

.p-name {
  margin: 0;
  font-size: 14px;
  font-weight: 700;
  color: #1e293b;
}

.p-sub {
  margin: 4px 0 0;
  font-size: 11px;
  color: #94a3b8;
}

.btn-audit {
  flex-shrink: 0;
  font-size: 11px;
  font-weight: 600;
  color: #fff;
  background: #2563eb;
  padding: 6px 12px;
  border-radius: 6px;
  text-decoration: none;
}

.btn-audit:hover {
  background: #1d4ed8;
}

.panel-table-wrap {
  padding: 0;
  overflow: hidden;
}

.panel-head-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 24px 24px 16px;
  border-bottom: 1px solid #f1f5f9;
}

.refresh-pill {
  font-size: 12px;
  color: #64748b;
  background: #f1f5f9;
  padding: 6px 14px;
  border-radius: 999px;
}

.order-table {
  padding: 0 8px 16px;
}

.st-dot {
  display: inline-block;
  width: 6px;
  height: 6px;
  border-radius: 50%;
  margin-right: 6px;
  vertical-align: middle;
}

.st-0,
.st-6 {
  background: #94a3b8;
}

.st-1,
.st-2,
.st-3 {
  background: #3b82f6;
}

.st-4 {
  background: #f59e0b;
}

.st-5 {
  background: #22c55e;
}
</style>

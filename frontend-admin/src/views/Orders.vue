<template>
  <el-card shadow="hover">
    <el-tabs v-model="mainTab" class="orders-tabs" @tab-change="onMainTab">
      <el-tab-pane label="订单列表" name="list">
        <el-form inline>
          <el-input v-model="q.orderNo" placeholder="订单号" clearable style="width:180px"/>
          <el-input v-model="q.userPhone" placeholder="用户手机号" clearable style="width:130px"/>
          <el-input v-model="q.serviceCity" placeholder="服务城市" clearable style="width:100px"/>
          <el-select v-model="q.status" clearable placeholder="状态" style="width:130px">
            <el-option v-for="s in statuses" :key="s.v" :value="s.v" :label="s.l"/>
          </el-select>
          <el-date-picker v-model="q.range" type="datetimerange" range-separator="至" start-placeholder="创建起"
                          end-placeholder="创建止" value-format="YYYY-MM-DD HH:mm:ss" style="width:360px"/>
          <el-button type="primary" :loading="loadingList" @click="load">查询</el-button>
          <el-button :loading="exporting" @click="exportCsv">导出 CSV</el-button>
        </el-form>

        <el-table :data="list" stripe v-loading="loadingList">
          <el-table-column prop="orderNo" label="订单号" width="200" show-overflow-tooltip/>
          <el-table-column prop="payAmount" label="实付" width="90"/>
          <el-table-column label="状态" width="100">
            <template #default="{ row }">{{ statusLabel(row.status) }}</template>
          </el-table-column>
          <el-table-column label="用户" min-width="200" show-overflow-tooltip>
            <template #default="{ row }">
              <span>{{ userDisplay(row) }}</span>
            </template>
          </el-table-column>
          <el-table-column prop="serviceCity" label="城市" width="140" show-overflow-tooltip/>
          <el-table-column prop="providerName" label="服务人员" width="110" show-overflow-tooltip/>
          <el-table-column prop="cancelReason" label="退款原因" min-width="100" show-overflow-tooltip/>
          <el-table-column label="创建时间" width="170">
            <template #default="{ row }">{{ formatDateTime(row.createTime) }}</template>
          </el-table-column>
          <el-table-column label="操作" width="450">
            <template #default="{ row }">
              <el-button link type="primary" @click="openDetail(row.id)">详情</el-button>

              <el-button link type="warning"
                         v-if="canWrite() && row.status !== 5 && row.status !== 6 && row.status !== 4"
                         @click="cancelOrder(row)">取消
              </el-button>
              <template v-if="canFinanceWrite() && row.status === 7">
                <el-button link type="success" @click="refundAudit(row, 1)">同意退款</el-button>
                <el-button link type="danger" @click="refundAudit(row, 2)">拒绝退款</el-button>
              </template>
              <el-select v-if="canWrite()" v-model="row._newStatus" placeholder="改状态" size="small"
                         style="width:110px;margin-left:8px" @change="(v) => changeStatus(row, v)">
                <el-option v-for="s in statuses2" :key="s.v" :value="s.v" :label="s.l"/>
              </el-select>
            </template>
          </el-table-column>
        </el-table>

        <el-pagination class="pg" v-model:current-page="page" :total="total" @current-change="load"
                       layout="total, prev, pager, next"/>
      </el-tab-pane>
      <el-tab-pane label="订单数据分析" name="analytics">
        <p class="ana-hint">统计时间窗内「创建」的订单；金额与笔数仅含已支付。地域按服务城市聚合。</p>
        <div class="ana-toolbar">
          <span class="ana-lab">统计周期</span>
          <el-select v-model="anaDays" style="width: 120px" @change="loadAnalytics">
            <el-option :value="7" label="近 7 天"/>
            <el-option :value="30" label="近 30 天"/>
            <el-option :value="90" label="近 90 天"/>
            <el-option :value="180" label="近 180 天"/>
          </el-select>
          <el-button size="small" class="ml" @click="loadAnalytics">刷新</el-button>
        </div>
        <el-row :gutter="12" class="ana-kpi" v-loading="loadingAna">
          <el-col :xs="24" :sm="6">
            <div class="kpi"><span class="kpi-t">订单总量</span><b>{{ ana?.totalOrders ?? '—' }}</b></div>
          </el-col>
          <el-col :xs="24" :sm="6">
            <div class="kpi"><span class="kpi-t">已支付笔数</span><b>{{ ana?.paidOrderCount ?? '—' }}</b></div>
          </el-col>
          <el-col :xs="24" :sm="6">
            <div class="kpi"><span class="kpi-t">实付金额合计</span><b>{{ fmtMoney(ana?.totalPayAmount) }}</b></div>
          </el-col>
          <el-col :xs="24" :sm="6">
            <div class="kpi"><span class="kpi-t">笔均实付</span><b>{{
                ana?.avgPayAmount != null ?
                    Number(ana.avgPayAmount).toFixed(2) : '—'
              }}</b></div>
          </el-col>
        </el-row>
        <el-row :gutter="16" class="ana-charts">
          <el-col :xs="24" :lg="10">
            <h4 class="sub-t">订单状态分布</h4>
            <div ref="anaStatusRef" class="chart-pie"/>
          </el-col>
          <el-col :xs="24" :lg="14">
            <h4 class="sub-t">地域分布（Top）</h4>
            <div ref="anaCityRef" class="chart-bar"/>
          </el-col>
        </el-row>
        <h4 class="sub-t mt">订单趋势（按日）</h4>
        <div ref="anaTrendRef" class="chart-trend"/>
      </el-tab-pane>
    </el-tabs>
    <el-dialog v-model="detailDlg" title="订单详情" width="720px" destroy-on-close class="order-detail-dlg">
      <div v-if="detail" class="detail-wrap">
        <el-descriptions :column="1" border size="small" class="desc-block">
          <el-descriptions-item label="订单号">{{ detail.orderNo }}</el-descriptions-item>
          <el-descriptions-item label="状态">{{ statusLabel(detail.status) }}</el-descriptions-item>
          <el-descriptions-item label="支付">{{
              detail.payStatus === 1 ? '已支付' : detail.payStatus === 2 ? '已退款' : '未支付'
            }}
          </el-descriptions-item>
          <el-descriptions-item label="实付">{{ detail.payAmount }}</el-descriptions-item>
          <el-descriptions-item label="加购加价">{{ detail.serviceAddonAmount ?? 0 }}</el-descriptions-item>
          <el-descriptions-item label="用户">{{ userDetailDisplay(detail) }}</el-descriptions-item>
          <el-descriptions-item label="服务人员">{{ detail.providerName || '—' }}</el-descriptions-item>
          <el-descriptions-item label="城市">{{ detail.serviceCity || '—' }}</el-descriptions-item>
          <el-descriptions-item label="详细地址">
            <span class="break-all">{{ detail.serviceAddressDetail || '—' }}</span>
          </el-descriptions-item>
          <el-descriptions-item label="医院">
            <span class="break-all">{{ detail.hospitalName || '—' }}</span>
          </el-descriptions-item>
          <el-descriptions-item label="加购快照">
            <span class="break-all pre-wrap">{{ formatAddonSnapshot(detail.serviceAddonSnapshot) }}</span>
          </el-descriptions-item>
          <el-descriptions-item label="服务备注">
            <span class="break-all pre-wrap">{{ detail.serviceProgressNote || '—' }}</span>
          </el-descriptions-item>
          <el-descriptions-item label="服务凭证">
            <div v-if="(detail.serviceProofList || []).length" class="proof-grid">
              <el-image v-for="(u, i) in detail.serviceProofList" :key="i" class="proof-img" :src="u"
                        :preview-src-list="imageProofList" :initial-index="imageProofIndex(u)" fit="cover"
                        preview-teleported/>
            </div>
            <span v-else>—</span>
          </el-descriptions-item>
          <el-descriptions-item label="取消原因">
            <span class="break-all">{{ detail.cancelReason || '—' }}</span>
          </el-descriptions-item>
          <el-descriptions-item label="创建时间">{{ formatDateTime(detail.createTime) }}</el-descriptions-item>
        </el-descriptions>
      </div>
    </el-dialog>
  </el-card>
</template>

<script setup>
import {ref, reactive, onMounted, onBeforeUnmount, computed, nextTick} from 'vue'
import {useRoute} from 'vue-router'
import * as echarts from 'echarts/core'
import {PieChart, LineChart, BarChart} from 'echarts/charts'
import {GridComponent, TooltipComponent, LegendComponent} from 'echarts/components'
import {CanvasRenderer} from 'echarts/renderers'
import request from '../api/request'
import {ElMessage} from 'element-plus'
import {useUserStore} from '../stores/user'
import {hasPerm} from '../constants/admin-menu'
import {formatDateTime} from '../utils/datetime'
import {confirmInBody, promptInBody, isMessageBoxCancel} from '../utils/dialog'
import {resolveFileUrl, isVideoUrl} from '../utils/files'

echarts.use([PieChart, LineChart, BarChart, GridComponent, TooltipComponent, LegendComponent, CanvasRenderer])

const statuses = [
  {v: 0, l: '待支付'}, {v: 1, l: '待抢单'}, {v: 2, l: '派单中'}, {v: 3, l: '待服务'},
  {v: 4, l: '服务中'}, {v: 5, l: '已完成'}, {v: 6, l: '已取消'}, {v: 7, l: '退款中'}
]
const statuses2 = [
  {v: 3, l: '待服务'},
  {v: 4, l: '服务中'}
]

const route = useRoute()
const q = reactive({orderNo: '', userPhone: '', serviceCity: '', status: null, range: null})
const list = ref([])
const total = ref(0)
const page = ref(1)
const detailDlg = ref(false)
const detail = ref(null)
const loadingList = ref(false)
const exporting = ref(false)
const store = useUserStore()

const mainTab = ref('list')
const anaDays = ref(30)
const ana = ref(null)
const loadingAna = ref(false)
const anaStatusRef = ref(null)
const anaCityRef = ref(null)
const anaTrendRef = ref(null)
let chartStatus = null
let chartCity = null
let chartTrend = null

const imageProofList = computed(() =>
    (detail.value?.serviceProofList || []).filter((u) => !isVideoUrl(u)).map((u) => fileUrl(u))
)

function canWrite() {
  return hasPerm(store.permissions, 'admin:order:write')
}

function canFinanceWrite() {
  return hasPerm(store.permissions, 'admin:finance:write')
}

function fileUrl(p) {
  return resolveFileUrl(p)
}

function imageProofIndex(raw) {
  const list = detail.value?.serviceProofList || []
  const imgs = list.filter((u) => !isVideoUrl(u))
  const idx = imgs.indexOf(raw)
  return idx >= 0 ? idx : 0
}

function userDisplay(row) {
  const nick = row.userNickname && String(row.userNickname).trim()
  const phone = row.userPhone && String(row.userPhone).trim()
  if (nick && phone) return `${nick}（${phone}）`
  if (phone) return phone
  if (nick) return nick
  return '—'
}

function userDetailDisplay(d) {
  return userDisplay(d)
}

function statusLabel(c) {
  const x = statuses.find(s => s.v === c)
  return x ? x.l : c
}

function formatAddonSnapshot(snapshot) {
  if (!snapshot) return '—';
  try {
    const data = JSON.parse(snapshot);
    if (!data.items || data.items.length === 0) return '—';
    return data.items.map(item => {
      const name = item.name || '未知项目';
      const price = item.extraPrice != null ? `+${item.extraPrice}` : '';
      return `${name}${price}`;
    }).join(', ');
  } catch {
    return snapshot;
  }
}

function fmtMoney(v) {
  if (v == null || v === '') return '—'
  const n = Number(v)
  return Number.isFinite(n) ? n.toFixed(2) : '—'
}

function dayLabelStr(row) {
  const d = row.dayLabel
  if (d == null) return ''
  if (typeof d === 'string') return d.slice(0, 10)
  if (Array.isArray(d) && d.length >= 3) {
    return `${d[0]}-${String(d[1]).padStart(2, '0')}-${String(d[2]).padStart(2, '0')}`
  }
  return String(d)
}

// 切换tab标签
function onMainTab(name) {
  // 订单数据分析Tab时
  if (name === 'analytics') loadAnalytics()
}

// 响应式窗口大小
function onAnaResize() {
  chartStatus?.resize()
  chartCity?.resize()
  chartTrend?.resize()
}

async function loadAnalytics() {
  loadingAna.value = true
  try {
    ana.value = await request.get('/admin/order/analytics', {params: {days: anaDays.value}})
    // 拿到数据后在渲染图表
    await nextTick()
    renderAnaCharts()
  } catch (_) {
    ana.value = null
  } finally {
    loadingAna.value = false
  }
}

function renderAnaCharts() {
  const a = ana.value
  if (!a) return
//获取订单状态分布数据（状态：数量）
  const dist = a.statusDistribution || {}
//1\订单状态分布饼状图   （状态：数量）
  const pieData = statuses.map((s) => ({
    name: s.l,
    value: Number(dist[String(s.v)]) || 0
  })).filter((x) => x.value > 0)
  //判断是否有容器存在
  if (anaStatusRef.value) {
    //初始化创建图表实例
    if (!chartStatus) chartStatus = echarts.init(anaStatusRef.value)
    chartStatus.setOption({
      // 鼠标悬浮时显示提示框
      tooltip: {trigger: 'item'},
      // 图表系列配置
      series: [{
        type: 'pie',
        // 圆环大小：内圈36%，外圈68%
        radius: ['36%', '68%'],
        data: pieData.length ? pieData : [{name: '无数据', value: 1}],
        // 标签显示格式：{b}=状态名 {c}=数量
        label: {formatter: '{b} {c}'}
      }]
    })
  }
//2\地域分布柱状图   按城市分组订单数量，取前16
  const cities = a.ordersByCity || []
  const cityLabels = cities.map((r) => r.city || r.CITY || '—')
  const cityCnts = cities.map((r) => Number(r.cnt || r.CNT) || 0)

  if (anaCityRef.value) {
    if (!chartCity) chartCity = echarts.init(anaCityRef.value)
    chartCity.setOption({
      // 鼠标悬浮时，显示整行提示
      tooltip: {trigger: 'axis'},
      // 图表边距
      grid: {left: 8, right: 24, top: 8, bottom: 8, containLabel: true},
      // X轴 → 数值（订单数量）
      xAxis: {type: 'value', minInterval: 1},
      // Y轴 → 城市名称（分类轴）
      yAxis: {type: 'category', data: cityLabels, inverse: true},
      // 图表系列：柱状图
      series: [{type: 'bar', data: cityCnts, itemStyle: {color: '#6366f1'}}]
    })
  }

//3\订单趋势折线图
  //按天分组    每天的总订单数、已支付订单数和已支付金额，并按日期排序返回。
  const vol = a.volumeByDay || []
  //对应日期map
  const labels = vol.map(dayLabelStr)
  //每日总订单数量map
  const orderCnt = vol.map((r) => Number(r.orderCount ?? r.ordercount) || 0)
  //已支付金额map
  const paidAmt = vol.map((r) => Number(r.paidAmount ?? r.paidamount) || 0)

  if (anaTrendRef.value) {
    if (!chartTrend) chartTrend = echarts.init(anaTrendRef.value)
    chartTrend.setOption({
      // 悬浮提示
      tooltip: {trigger: 'axis'},
      //顶部文字图列
      legend: {
        data: ['新建订单数', '实付金额(元)']
      },
      // 图表内边距
      grid: {left: 48, right: 56, top: 40, bottom: 32},
      //X轴
      xAxis: {
        type: 'category',// 类型：分类（这里是日期）
        data: labels,
        axisLabel: {
          rotate: labels.length > 14 ? 28 : 0 // 日期太多就旋转28度，防止重叠
        }
      },
      yAxis: [
        //左Y：订单数量
        {type: 'value', name: '笔数', minInterval: 1},
        //右Y：金额
        {type: 'value', name: '金额(元)'}
      ],
      // 折线数据
      series: [
        // a\蓝色   新建订单数
        {name: '新建订单数', type: 'line', data: orderCnt, smooth: true, itemStyle: {color: '#0ea5e9'}},
        // b\绿色   实付金额
        {name: '实付金额(元)', type: 'line', yAxisIndex: 1, data: paidAmt, smooth: true, itemStyle: {color: '#10b981'}}
      ]
    })
  }
  // 响应窗口大小
  onAnaResize()
}

function pageParams() {
  const p = {
    orderNo: q.orderNo,
    userPhone: q.userPhone || undefined,
    status: q.status,
    page: page.value,
    size: 14
  }
  if (q.range && q.range.length === 2) {
    p.beginTime = q.range[0]
    p.endTime = q.range[1]
  }
  if (q.serviceCity) p.serviceCity = q.serviceCity
  return p
}

async function openDetail(id) {
  detail.value = await request.get('/admin/order/' + id)
  detailDlg.value = true
}

async function cancelOrder(row) {
  try {
    const {value} = await promptInBody('取消原因（可选）', '平台取消订单', {
      confirmButtonText: '确定',
      cancelButtonText: '关闭',
      inputPlaceholder: '平台取消'
    })
    await request.post('/admin/order/' + row.id + '/cancel', null, {params: {reason: value || '平台取消'}})
    ElMessage.success('已取消')
    load()
  } catch (e) {
    if (!isMessageBoxCancel(e)) ElMessage.error(e?.message || '取消失败')
  }
}

async function load() {
  loadingList.value = true
  try {
    const d = await request.get('/admin/order/page', {params: pageParams()})
    list.value = (d.records || []).map((r) => ({...r, _newStatus: null}))
    total.value = d.total
  } finally {
    loadingList.value = false
  }
}

async function changeStatus(row, v) {
  if (v === null || v === undefined) return
  try {
    await confirmInBody(`确认将订单「${row.orderNo}」状态改为「${statusLabel(v)}」？`, '确认改状态', {type: 'warning'})
    await request.post('/admin/order/' + row.id + '/status', null, {params: {status: v}})
    ElMessage.success('状态已更新')
    load()
  } catch {
    row._newStatus = null
  }
}

async function toPool(id) {
  await request.post('/admin/order/' + id + '/to-pool')
  ElMessage.success('已入池，陪诊师可抢单')
  load()
}

//退款的操作
async function refundAudit(row, action) {
  try {
    const title = action === 1 ? '同意退款' : '拒绝退款'
    let remark = ''
    // 1、拒绝退款
    if (action === 2) {
      const {value} = await promptInBody('拒绝原因（可选）', title, {
        confirmButtonText: '确定',
        cancelButtonText: '关闭',
        inputPlaceholder: '请输入拒绝原因'
      })
      remark = value || ''
    } else {
      //2、同意退款
      await confirmInBody(`确认同意订单「${row.orderNo}」的退款申请？`, title, {type: 'warning'})
    }
    // 查询待审核的退款申请
    const refundRes = await request.get('/admin/finance/refunds', {params: {orderId: row.id, status: 0}})
    const refundList = refundRes.records || []
    if (refundList.length === 0) {
      ElMessage.error('未找到待审核的退款申请')
      return
    }
    //3、获取退款单 ID接口 执行审核
    const refundId = refundList[0].id
    await request.post(`/admin/finance/refund/audit/${refundId}`, null, {params: {status: action, remark}})
    ElMessage.success(action === 1 ? '退款已处理' : '已拒绝退款')
    load()
  } catch (e) {
    if (!isMessageBoxCancel(e)) ElMessage.error(e?.message || '操作失败')
  }
}

async function exportCsv() {
  exporting.value = true
  try {
    const t = localStorage.getItem('admin_token')
    // 拼接筛选参数
    const params = new URLSearchParams()
    if (q.orderNo) params.set('orderNo', q.orderNo)
    if (q.userPhone) params.set('userPhone', q.userPhone)
    if (q.serviceCity) params.set('serviceCity', q.serviceCity)
    if (q.status !== null && q.status !== undefined && q.status !== '') params.set('status', String(q.status))
    if (q.range && q.range.length === 2) {
      params.set('beginTime', q.range[0])
      params.set('endTime', q.range[1])
    }
    // params.set('limit', '5000')
    const res = await fetch('/api/admin/order/export?' + params.toString(), {
      headers: {Authorization: t ? 'Bearer ' + t : ''}
    })
    if (!res.ok) {
      ElMessage.error('导出失败')
      return
    }
    // 把后端返回的 CSV 文件，转成前端能识别的文件格式（blob）
    const blob = await res.blob()
    // 创建临时下载链接
    const url = URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = url
    // 文件名称
    a.download = 'orders-export.csv'
    a.click()
    URL.revokeObjectURL(url)
  } finally {
    exporting.value = false
  }
}

onMounted(() => {
  const on = route.query.orderNo
  if (on != null && String(on).trim()) q.orderNo = String(on).trim()
  load()
  //监听浏览器窗口大小变化
  window.addEventListener('resize', onAnaResize)
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', onAnaResize)
  chartStatus?.dispose()
  chartCity?.dispose()
  chartTrend?.dispose()
  chartStatus = chartCity = chartTrend = null

})
</script>
<style scoped>
.orders-tabs :deep(.el-tabs__content) {
  padding-top: 4px;
}

.ana-hint {
  color: #64748b;
  font-size: 13px;
  margin: 0 0 12px;
  line-height: 1.5;
}

.ana-toolbar {
  display: flex;
  align-items: center;
  margin-bottom: 16px;
}

.ana-lab {
  margin-right: 10px;
  font-size: 14px;
  color: #64748b;
}

.ml {
  margin-left: 12px;
}

.ana-kpi {
  margin-bottom: 16px;
}

.kpi {
  background: linear-gradient(135deg, #f8fafc, #f1f5f9);
  border-radius: 12px;
  padding: 14px 16px;
  text-align: center;
}

.kpi-t {
  display: block;
  font-size: 12px;
  color: #64748b;
  margin-bottom: 6px;
}

.kpi b {
  font-size: 1.35rem;
  color: #0f172a;
}

.ana-charts {
  margin-bottom: 8px;
}

.sub-t {
  font-size: 13px;
  font-weight: 600;
  color: #334155;
  margin: 0 0 8px;
}

.sub-t.mt {
  margin-top: 8px;
}

.chart-pie {
  width: 100%;
  height: 280px;
}

.chart-bar {
  width: 100%;
  height: 280px;
}

.chart-trend {
  width: 100%;
  height: 320px;
  margin-bottom: 8px;
}

.pg {
  margin-top: 16px;
  justify-content: flex-end;
}

.detail-wrap :deep(.el-descriptions__label) {
  width: 120px;
  vertical-align: top;
}

.break-all {
  word-break: break-word;
  overflow-wrap: anywhere;
}

.pre-wrap {
  white-space: pre-wrap;
}

.proof-grid {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  max-width: 100%;
}

.proof-img {
  width: 120px;
  height: 120px;
  border-radius: 8px;
}

.proof-vid {
  width: 100%;
  max-width: 420px;
  height: 236px;
  border-radius: 8px;
  background: #000;
}
</style>
<style>
.order-detail-dlg .el-dialog__body {
  padding-top: 8px;
}
</style>

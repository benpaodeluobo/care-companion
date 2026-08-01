<template>
  <el-card shadow="hover">
    <el-tabs v-model="tab" @tab-change="onTab">

      <el-tab-pane label="支付汇总" name="summary" lazy>
        <el-form inline class="mb finance-summary-form">
          <el-radio-group v-model="summaryGranularity" class="gran-radio" @change="onSummaryGranularityChange">
            <el-radio-button value="daily">按日</el-radio-button>
            <el-radio-button value="monthly">按月</el-radio-button>
            <el-radio-button value="yearly">按年</el-radio-button>
          </el-radio-group>
          <el-date-picker
              v-model="summaryRange"
              type="daterange"
              range-separator="至"
              start-placeholder="统计起"
              end-placeholder="统计止"
              value-format="YYYY-MM-DD"
              class="finance-daterange"
          />
          <el-button type="primary" :loading="loadingSummary" class="ml" @click="loadSummary">查询</el-button>
        </el-form>
        <p v-if="summaryTotal != null" class="summary-total">
          区间成功收款合计：<strong>{{ summaryTotal }}</strong> 元<span
            v-if="summaryGranularity === 'daily'">（不含待支付/失败）</span>
        </p>
        <!--        柱状图-->
        <div ref="summaryChartRef" class="finance-chart"/>

        <!--        表格区域-->
        <el-table :data="summaryRows" stripe class="mt summary-table" v-loading="loadingSummary">
          <el-table-column :label="summaryTimeColumnLabel" min-width="140">
            <template #default="{ row }">{{ rowLabel(row) }}</template>
          </el-table-column>
          <el-table-column prop="payAmount" label="金额(元)" min-width="120" align="right"/>
          <el-table-column prop="payCount" label="笔数" width="100" align="right"/>
        </el-table>
      </el-tab-pane>
      <el-tab-pane label="支付记录" name="pay">
        <el-form inline>
          <el-select v-model="payQ.status" clearable placeholder="状态" style="width:110px">
            <el-option :value="0" label="待支付"/>
            <el-option :value="1" label="成功"/>
            <el-option :value="2" label="失败"/>
          </el-select>
          <el-input v-model="payQ.orderNo" placeholder="订单号" clearable style="width:160px"/>
          <el-date-picker
              v-model="payTimeRange"
              type="daterange"
              range-separator="至"
              start-placeholder="支付起"
              end-placeholder="支付止"
              value-format="YYYY-MM-DD"
              class="finance-daterange-pay"
              clearable
          />
          <el-button type="primary" :loading="loadingPay" @click="loadPay">查询</el-button>
          <el-button :loading="exportingPay" @click="exportPay">导出 CSV</el-button>
        </el-form>
        <el-table :data="pay" stripe class="mt" v-loading="loadingPay">
          <el-table-column prop="orderNo" label="订单号" min-width="168" show-overflow-tooltip/>
          <el-table-column label="头像" width="72" align="center">
            <template #default="{ row }">
              <el-avatar v-if="resolveFileUrl(row.payerAvatar)" :size="36" :src="resolveFileUrl(row.payerAvatar)"/>
              <el-avatar v-else :size="36">{{ payerInitial(row) }}</el-avatar>
            </template>
          </el-table-column>
          <el-table-column label="支付人" min-width="120" show-overflow-tooltip>
            <template #default="{ row }">{{ row.payerNickname || '—' }}</template>
          </el-table-column>
          <el-table-column prop="amount" label="金额" width="100" align="right"/>
          <el-table-column prop="channel" label="渠道" width="120"/>
          <el-table-column label="状态" width="88">
            <template #default="{ row }">
              <span v-if="row.status===0">待支付</span>
              <span v-else-if="row.status===1">成功</span>
              <span v-else>失败</span>
            </template>
          </el-table-column>
          <el-table-column label="时间" width="170">
            <template #default="{ row }">{{ formatDateTime(row.createTime) }}</template>
          </el-table-column>
        </el-table>
        <el-pagination v-model:current-page="payPage" :total="payTotal" class="pg" layout="total, prev, pager, next"
                       @current-change="loadPay"/>
      </el-tab-pane>
      <el-tab-pane label="退款管理" name="refund">
        <el-alert type="info" show-icon :closable="false"
                  title="申请列表、审核与退款执行（同意时自动关单、退券；支付宝单将调沙箱退款）。退款失败可重试。"
                  style="margin-bottom:12px"/>
        <el-form inline>
          <el-select v-model="refundQ.status" clearable placeholder="状态" style="width:110px">
            <el-option :value="0" label="待审"/>
            <el-option :value="1" label="通过"/>
            <el-option :value="2" label="拒绝"/>
            <el-option :value="3" label="已完成"/>
            <el-option :value="4" label="退款失败"/>
          </el-select>
          <el-input v-model="refundQ.orderNo" placeholder="订单号" clearable style="width:180px"/>
          <el-button type="primary" :loading="loadingRefund" @click="loadRefund">查询</el-button>
          <el-button :loading="exportingRefund" @click="exportRefund">导出 CSV</el-button>
        </el-form>
        <el-table :data="refunds" stripe class="mt" v-loading="loadingRefund">
          <el-table-column prop="orderNo" label="订单号" width="180" show-overflow-tooltip/>
          <el-table-column prop="amount" label="金额" width="100"/>
          <el-table-column prop="reason" label="原因" min-width="140" show-overflow-tooltip/>
          <el-table-column label="状态" width="100">
            <template #default="{ row }">
              <span v-if="row.status===0">待审</span>
              <span v-else-if="row.status===1">已通过</span>
              <span v-else-if="row.status===2" style="color:#f56c6c">已拒绝</span>
              <span v-else-if="row.status===3" style="color:#67c23a">已完成</span>
              <span v-else-if="row.status===4" style="color:#e6a23c">退款失败</span>
              <span v-else>—</span>
            </template>
          </el-table-column>
          <el-table-column label="申请时间" width="170">
            <template #default="{ row }">{{ formatDateTime(row.createTime) }}</template>
          </el-table-column>
          <el-table-column label="操作" width="260">
            <template #default="{ row }">
              <el-button link type="primary" @click="openRefundDetail(row)">详情</el-button>
              <!--              <template v-if="canFinanceWrite() && (row.status===0 || row.status===4)">-->
              <!--                <el-button link type="success" @click="auditR(row.id, 1)">{{ row.status === 4 ? '重试退款' : '同意退款' }}</el-button>-->
              <!--                <el-button v-if="row.status===0" link type="danger" @click="auditR(row.id, 2)">拒绝</el-button>-->
              <!--              </template>-->
            </template>
          </el-table-column>
        </el-table>
        <el-pagination v-model:current-page="refundPage" :total="refundTotal" class="pg"
                       layout="total, prev, pager, next" @current-change="loadRefund"/>
        <el-dialog v-model="refundDetailDlg" title="退款详情" width="520px" destroy-on-close>
          <template v-if="refundDetailRow">
            <el-descriptions :column="1" border size="small">
              <el-descriptions-item label="退款单ID">{{ refundDetailRow.id }}</el-descriptions-item>
              <el-descriptions-item label="订单号">{{ refundDetailRow.orderNo || '—' }}</el-descriptions-item>
              <el-descriptions-item label="订单ID">{{ refundDetailRow.orderId }}</el-descriptions-item>
              <el-descriptions-item label="退款金额">{{ refundDetailRow.amount }}</el-descriptions-item>
              <el-descriptions-item label="申请原因">{{ refundDetailRow.reason || '—' }}</el-descriptions-item>
              <el-descriptions-item label="状态">{{ refundStatusText(refundDetailRow.status) }}</el-descriptions-item>
              <el-descriptions-item label="审核/处理备注">{{
                  refundDetailRow.auditRemark || '—'
                }}
              </el-descriptions-item>
              <el-descriptions-item label="申请时间">{{
                  formatDateTime(refundDetailRow.createTime)
                }}
              </el-descriptions-item>
              <el-descriptions-item label="更新时间">{{
                  formatDateTime(refundDetailRow.updateTime)
                }}
              </el-descriptions-item>
            </el-descriptions>
            <div class="dlg-actions">
              <el-button type="primary" link @click="goOrderFromRefund">查看关联订单</el-button>
            </div>
          </template>
        </el-dialog>
      </el-tab-pane>
      <el-tab-pane label="提现审核" name="wd">
        <el-form inline>
          <el-input v-model="wdQ.providerKeyword" placeholder="服务者手机/姓名" clearable style="width:160px"/>
          <el-select v-model="wdQ.status" clearable placeholder="状态" style="width:120px">
            <el-option :value="0" label="待审"/>
            <el-option :value="1" label="通过"/>
            <el-option :value="2" label="拒绝"/>
            <el-option :value="3" label="已打款"/>
          </el-select>
          <el-button type="primary" :loading="loadingWd" @click="loadWd">查询</el-button>
          <el-button :loading="exportingWd" @click="exportWd">导出CSV</el-button>
        </el-form>
        <el-table :data="wd" stripe class="mt" v-loading="loadingWd">
          <el-table-column prop="id" label="ID" width="72"/>
          <el-table-column prop="providerName" label="服务者" width="110" show-overflow-tooltip/>
          <el-table-column prop="providerPhone" label="手机号" width="120" show-overflow-tooltip/>
          <el-table-column prop="amount" label="金额"/>
          <el-table-column prop="accountName" label="户名"/>
          <el-table-column prop="accountNo" label="账号"/>
          <el-table-column label="状态" width="88">
            <template #default="{ row }">
              <span v-if="row.status===0">待审</span>
              <span v-else-if="row.status===1">通过</span>
              <span v-else-if="row.status===2">拒绝</span>
              <span v-else-if="row.status===3">已打款</span>
              <span v-else>—</span>
            </template>
          </el-table-column>
          <el-table-column prop="remark" label="备注" min-width="100" show-overflow-tooltip/>
          <el-table-column label="申请时间" width="170">
            <template #default="{ row }">{{ formatDateTime(row.createTime) }}</template>
          </el-table-column>
          <el-table-column label="操作" width="160">
            <template #default="{ row }">
              <template v-if="canFinanceWrite() && row.status === 0">
                <el-button link type="success" @click="auditW(row.id, 3)">已打款</el-button>
                <el-button link type="danger" @click="auditW(row.id, 2)">拒绝</el-button>
              </template>
              <span v-else class="muted">—</span>
            </template>
          </el-table-column>
        </el-table>
        <el-pagination v-model:current-page="wdPage" :total="wdTotal" class="pg" layout="total, prev, pager, next"
                       @current-change="loadWd"/>
      </el-tab-pane>
    </el-tabs>
  </el-card>
</template>

<script setup>
import {ref, reactive, computed, onMounted, onBeforeUnmount, nextTick} from 'vue'
import {useRouter} from 'vue-router'
import * as echarts from 'echarts/core'
import {BarChart} from 'echarts/charts'
import {GridComponent, TooltipComponent} from 'echarts/components'
import {CanvasRenderer} from 'echarts/renderers'
import request from '../api/request'
import {ElMessage} from 'element-plus'
import {useUserStore} from '../stores/user'
import {hasPerm} from '../constants/admin-menu'
import {formatDateTime, formatDate} from '../utils/datetime'
import {confirmInBody, promptInBody, isMessageBoxCancel} from '../utils/dialog'
import {resolveFileUrl} from '../utils/files'

echarts.use([BarChart, GridComponent, TooltipComponent, CanvasRenderer])

const tab = ref('summary')
const summaryGranularity = ref('monthly')
const summaryRange = ref(defaultMonthlyRange())
const summaryRows = ref([])
const summaryTotal = ref(null)
const loadingSummary = ref(false)
const summaryChartRef = ref(null)
let summaryChart = null

function toYmd(d) {
  const y = d.getFullYear()
  const m = String(d.getMonth() + 1).padStart(2, '0')
  const day = String(d.getDate()).padStart(2, '0')
  return `${y}-${m}-${day}`
}

function defaultDailyRange() {
  const end = new Date()
  const start = new Date()
  start.setDate(start.getDate() - 29)
  return [toYmd(start), toYmd(end)]
}

function defaultMonthlyRange() {
  const end = new Date()
  const start = new Date(end.getFullYear(), end.getMonth() - 23, 1)
  return [toYmd(start), toYmd(end)]
}

function defaultYearlyRange() {
  const end = new Date()
  const start = new Date(end.getFullYear() - 4, 0, 1)
  return [toYmd(start), toYmd(end)]
}

function defaultRangeForGranularity(g) {
  if (g === 'daily') return defaultDailyRange()
  if (g === 'yearly') return defaultYearlyRange()
  return defaultMonthlyRange()
}

function onSummaryGranularityChange() {
  summaryRange.value = defaultRangeForGranularity(summaryGranularity.value)
  loadSummary()
}

const summaryTimeColumnLabel = computed(() => {
  if (summaryGranularity.value === 'daily') return '日期'
  if (summaryGranularity.value === 'yearly') return '年份'
  return '月份'
})

const pay = ref([])
const payTotal = ref(0)
const payPage = ref(1)
const payQ = reactive({status: null, orderNo: ''})
const payTimeRange = ref(null)

const refunds = ref([])
const refundTotal = ref(0)
const refundPage = ref(1)
const refundQ = reactive({status: null, orderNo: ''})
const refundDetailDlg = ref(false)
const refundDetailRow = ref(null)
const router = useRouter()

const wd = ref([])
const wdTotal = ref(0)
const wdPage = ref(1)
const wdQ = reactive({status: null, providerKeyword: ''})
const loadingPay = ref(false)
const loadingRefund = ref(false)
const loadingWd = ref(false)
const exportingPay = ref(false)
const exportingRefund = ref(false)
const exportingWd = ref(false)
const store = useUserStore()

function canFinanceWrite() {
  return hasPerm(store.permissions, 'admin:finance:write')
}

function refundStatusText(s) {
  if (s === 0) return '待审'
  if (s === 1) return '已通过'
  if (s === 2) return '已拒绝'
  if (s === 3) return '已完成'
  if (s === 4) return '退款失败'
  return '—'
}

function openRefundDetail(row) {
  refundDetailRow.value = {...row}
  refundDetailDlg.value = true
}

function goOrderFromRefund() {
  const r = refundDetailRow.value
  if (!r?.orderNo) return
  router.push({path: '/orders', query: {orderNo: r.orderNo}})
  refundDetailDlg.value = false
}

function payerInitial(row) {
  const n = row.payerNickname
  if (n && String(n).trim()) return String(n).trim()[0]
  return '?'
}

async function loadPay() {
  loadingPay.value = true
  try {
    const pr = rangeParams(payTimeRange.value)
    const d = await request.get('/admin/finance/payments', {
      params: {
        page: payPage.value,
        size: 9,
        status: payQ.status,
        orderNo: payQ.orderNo || undefined,
        beginDate: pr?.beginDate,
        endDate: pr?.endDate
      }
    })
    pay.value = d.records
    payTotal.value = d.total
  } finally {
    loadingPay.value = false
  }
}

/**
 * 退款管理
 * @returns {Promise<void>}
 */
async function loadRefund() {
  loadingRefund.value = true
  try {
    const d = await request.get('/admin/finance/refunds', {
      params: {
        page: refundPage.value,
        size: 13,
        status: refundQ.status,
        orderNo: refundQ.orderNo || undefined
      }
    })
    refunds.value = d.records
    refundTotal.value = d.total
  } finally {
    loadingRefund.value = false
  }
}

/**
 * 提现审核
 * @returns {Promise<void>}
 */
async function loadWd() {
  loadingWd.value = true
  try {
    const d = await request.get('/admin/finance/withdrawals', {
      params: {
        page: wdPage.value,
        size: 15,
        status: wdQ.status,
        providerKeyword: wdQ.providerKeyword || undefined
      }
    })
    wd.value = d.records
    wdTotal.value = d.total
  } finally {
    loadingWd.value = false
  }
}

function fmtDay(v) {
  return formatDate(v)
}


function rangeParams(range) {
  // 格式检查
  if (!range || !Array.isArray(range) || range.length !== 2 || !range[0] || !range[1]) {
    return null
  }
  return {beginDate: range[0], endDate: range[1]}
}

function rowLabel(row) {
  const g = summaryGranularity.value
  if (g === 'daily') return fmtDay(row.statDate || row.STATDATE)
  if (g === 'monthly') return row.statMonth || row.STATMONTH || '—'
  return String(row.statYear ?? row.STATYEAR ?? '—')
}

// 柱状图
function renderSummaryChart() {
  if (!summaryChartRef.value) return
  if (!summaryChart) summaryChart = echarts.init(summaryChartRef.value)
  // 获取后端传入的rows
  const rows = summaryRows.value || []
  // X 轴坐标 时间 labels = ['2025-05-01', '2025-05-02', '2025-05-03' ... ]
  const labels = rows.map((r) => rowLabel(r))
  //  Y 轴数值  金额
  const values = rows.map((r) => {
    const a = r.payAmount ?? r.PAYAMOUNT
    return a != null ? Number(a) : 0
  })
  summaryChart.setOption(
      {
        color: ['#409eff'],
        tooltip: {trigger: 'axis'},
        xAxis: {
          type: 'category',
          data: labels,
          axisLabel: {interval: 0, rotate: labels.length > 14 ? 28 : 0}
        },
        yAxis: {type: 'value', name: '金额(元)'},
        series: [{name: '成功收款(元)', type: 'bar', data: values, barMaxWidth: 44}],
        grid: {left: 56, right: 24, bottom: labels.length > 14 ? 72 : 40, top: 28}
      },
      true
  )
}

function onSummaryResize() {
  if (summaryChart) summaryChart.resize()
}

async function loadSummary() {
  // 1. 把选中的日期范围 转成后台需要的格式
  // p：beginDate: range[0], endDate: range[1]
  const p = rangeParams(summaryRange.value)
  if (!p) {
    ElMessage.warning('请选择统计日期范围')
    return
  }
  loadingSummary.value = true
  try {
    // 按月
    let path = '/admin/finance/summary/monthly'
    //按日
    if (summaryGranularity.value === 'daily') path = '/admin/finance/summary/daily'
    //按年
    else if (summaryGranularity.value === 'yearly') path = '/admin/finance/summary/yearly'

    const d = await request.get(path, {params: p})
    summaryRows.value = d.rows || []
    summaryTotal.value = d.totalPayAmount != null ? Number(d.totalPayAmount).toFixed(2) : '0.00'
    await nextTick()
    // 创建柱状图
    renderSummaryChart()
  } finally {
    loadingSummary.value = false
  }
}

function onTab() {
  if (tab.value === 'summary') loadSummary()
  if (tab.value === 'pay') loadPay()
  if (tab.value === 'refund') loadRefund()
  if (tab.value === 'wd') loadWd()
}

async function auditR(id, status) {
  try {
    if (status === 2) {
      const {value} = await promptInBody('拒绝原因', '拒绝退款', {
        inputPlaceholder: '选填'
      })
      await request.post('/admin/finance/refund/audit/' + id, null, {params: {status, remark: value || ''}})
    } else {
      await confirmInBody('确认同意该退款申请？', '确认退款', {type: 'warning'})
      await request.post('/admin/finance/refund/audit/' + id, null, {params: {status}})
    }
    ElMessage.success('已处理')
    loadRefund()
  } catch (e) {
    if (!isMessageBoxCancel(e)) throw e
  }
}

async function auditW(id, status) {
  try {
    await confirmInBody(status === 3 ? '确认标记为已打款？' : '确认拒绝提现吗？', '确认操作', {type: 'warning'})
    await request.post('/admin/finance/withdrawal/audit/' + id, null, {params: {status}})
    ElMessage.success('操作成功')
    loadWd()
  } catch (e) {
    if (!isMessageBoxCancel(e)) throw e
  }
}

async function downloadCsv(path, params, filename) {
  const t = localStorage.getItem('admin_token')
  const res = await fetch('/api' + path + '?' + params.toString(), {
    headers: {Authorization: t ? 'Bearer ' + t : ''}
  })
  if (!res.ok) {
    ElMessage.error('导出失败')
    return
  }
  const blob = await res.blob()
  const url = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = url
  a.download = filename
  a.click()
  URL.revokeObjectURL(url)
}

async function exportPay() {
  exportingPay.value = true
  try {
    const params = new URLSearchParams()
    if (payQ.status !== null && payQ.status !== undefined && payQ.status !== '') params.set('status', String(payQ.status))
    if (payQ.orderNo) params.set('orderNo', payQ.orderNo)
    const pr = rangeParams(payTimeRange.value)
    if (pr) {
      params.set('beginDate', pr.beginDate)
      params.set('endDate', pr.endDate)
    }
    params.set('limit', '8000')
    await downloadCsv('/admin/finance/payments/export', params, 'payments-export.csv')
  } finally {
    exportingPay.value = false
  }
}

async function exportRefund() {
  exportingRefund.value = true
  try {
    const params = new URLSearchParams()
    if (refundQ.status !== null && refundQ.status !== undefined && refundQ.status !== '') params.set('status', String(refundQ.status))
    if (refundQ.orderNo) params.set('orderNo', refundQ.orderNo)
    params.set('limit', '8000')
    await downloadCsv('/admin/finance/refunds/export', params, 'refunds-export.csv')
  } finally {
    exportingRefund.value = false
  }
}

async function exportWd() {
  exportingWd.value = true
  try {
    const params = new URLSearchParams()
    if (wdQ.status !== null && wdQ.status !== undefined && wdQ.status !== '') params.set('status', String(wdQ.status))
    if (wdQ.providerKeyword) params.set('providerKeyword', wdQ.providerKeyword)
    params.set('limit', '8000')
    await downloadCsv('/admin/finance/withdrawals/export', params, 'withdrawals-export.csv')
  } finally {
    exportingWd.value = false
  }
}

onMounted(() => {
  window.addEventListener('resize', onSummaryResize)
  // 加载支付汇总
  loadSummary()
  // 支付记录
  loadPay()
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', onSummaryResize)
  if (summaryChart) {
    summaryChart.dispose()
    summaryChart = null
  }
})
</script>

<style scoped>
.mt {
  margin-top: 12px;
}

.pg {
  margin-top: 16px;
  justify-content: flex-end;
}

.muted {
  color: #94a3b8;
  font-size: 13px;
}

.mb {
  margin-bottom: 8px;
}

.ml {
  margin-left: 8px;
}

.finance-daterange {
  width: 360px;
}

.finance-daterange-pay {
  width: 280px;
}

.finance-summary-form {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px 0;
}

.gran-radio {
  margin-right: 4px;
}

.summary-total {
  margin: 4px 0 0;
  color: #64748b;
  font-size: 14px;
}

.finance-chart {
  width: 100%;
  height: 320px;
  margin-top: 12px;
}

.summary-table {
  margin-top: 16px;
}

.dlg-actions {
  margin-top: 12px;
}
</style>

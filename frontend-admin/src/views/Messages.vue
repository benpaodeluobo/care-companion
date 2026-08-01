<template>
  <el-card shadow="never" class="msg-card">
    <!--    头部提示-->
    <el-alert v-if="msgStats && tab !== 'analytics'" type="info" show-icon :closable="false" class="stat-alert"
              :title="msgStatsTitle"/>
    <!--    模板编码   发送条数   成功数量   失败数量 显示-->
    <el-table v-if="msgStats && msgStats.byTemplate && msgStats.byTemplate.length && tab !== 'analytics'"
              :data="msgStats.byTemplate" stripe size="small" class="mb mt tpl-table">
      <el-table-column label="模板编码" min-width="140">
        <template #default="{ row }">{{ row.templateCode || row.TEMPLATECODE || '—' }}</template>
      </el-table-column>
      <el-table-column prop="cnt" label="条数" width="72" align="right"/>
      <el-table-column prop="okCount" label="成功" width="72" align="right"/>
      <el-table-column prop="failCount" label="失败" width="72" align="right"/>
    </el-table>

    <el-tabs v-model="tab" @tab-change="onTabChange">
      <el-tab-pane label="消息模板" name="tpl">
        <div class="card-hd">
          <el-button type="primary" size="small" @click="open({})">新增模板</el-button>
        </div>
        <el-table :data="list" stripe class="cc-table" v-loading="loadingTpl">
          <el-table-column prop="code" label="编码" width="160"/>
          <el-table-column prop="name" label="名称" width="160"/>
          <el-table-column prop="content" label="内容" min-width="280" show-overflow-tooltip/>
          <el-table-column label="操作" width="140" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="open(row)">编辑</el-button>
              <el-button link type="danger" @click="del(row.id)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
        <el-pagination v-model:current-page="page" :total="total" layout="total, prev, pager, next" class="pg"
                       @current-change="load"/>
        <el-dialog v-model="dlg" :title="form.id ? '编辑模板' : '新增模板'" width="560px" destroy-on-close>
          <el-form label-width="72px">
            <el-form-item label="编码">
              <el-input v-model="form.code" :disabled="!!form.id" placeholder="唯一编码"/>
            </el-form-item>
            <el-form-item label="名称">
              <el-input v-model="form.name" placeholder="显示名称"/>
            </el-form-item>
            <el-form-item label="内容">
              <el-input v-model="form.content" type="textarea" :rows="6" placeholder="支持占位符，按业务约定填写"/>
            </el-form-item>
          </el-form>
          <template #footer>
            <el-button @click="dlg = false">取消</el-button>
            <el-button type="primary" :loading="savingTpl" @click="save">保存</el-button>
          </template>
        </el-dialog>
      </el-tab-pane>
      <el-tab-pane label="演示发送" name="send">
        <p class="hint">通过 SMTP 发送邮件通知，并写入发送记录。</p>
        <el-form label-width="100px" style="max-width:520px">
          <el-form-item label="收件邮箱">
            <el-input v-model="sendForm.email" placeholder="用户或测试邮箱"/>
          </el-form-item>
          <el-form-item label="模板编码">
            <el-input v-model="sendForm.templateCode" placeholder="可选，如 order_paid"/>
          </el-form-item>
          <el-form-item label="自定义正文">
            <el-input v-model="sendForm.content" type="textarea" :rows="4" placeholder="未填模板编码时必填"/>
          </el-form-item>
          <el-form-item>
            <el-button type="primary" :loading="sending" @click="doSend">发送</el-button>
          </el-form-item>
        </el-form>
      </el-tab-pane>
      <el-tab-pane label="发送记录" name="log">
        <el-table :data="logs" stripe class="cc-table" v-loading="loadingLogs">
          <el-table-column prop="channel" label="渠道" width="72"/>
          <el-table-column prop="templateCode" label="模板" width="100" show-overflow-tooltip/>
          <el-table-column prop="target" label="目标" width="120" show-overflow-tooltip/>
          <el-table-column prop="content" label="内容" min-width="160" show-overflow-tooltip/>
          <el-table-column label="结果" width="64">
            <template #default="{ row }">{{ row.status === 0 ? '成功' : '失败' }}</template>
          </el-table-column>
          <el-table-column label="送达" width="150">
            <template #default="{ row }">{{ formatDateTime(row.deliveredAt) }}</template>
          </el-table-column>
          <el-table-column label="点击" width="150">
            <template #default="{ row }">{{ formatDateTime(row.clickedAt) }}</template>
          </el-table-column>
          <el-table-column label="操作" width="108" fixed="right">
            <template #default="{ row }">
              <el-button
                  v-if="row.status === 0 && !row.clickedAt"
                  link
                  type="primary"
                  size="small"
                  @click="recordClick(row)"
              >标记点击
              </el-button>
              <span v-else class="muted">—</span>
            </template>
          </el-table-column>
          <el-table-column label="发送时间" width="158">
            <template #default="{ row }">{{ formatDateTime(row.createTime) }}</template>
          </el-table-column>
        </el-table>
        <el-pagination v-model:current-page="logPage" :total="logTotal" layout="total, prev, pager, next" class="pg"
                       @current-change="loadLogs"/>
      </el-tab-pane>
      <el-tab-pane label="统计分析" name="analytics">

        <div class="ana-toolbar">
          <span class="ana-label">统计周期</span>
          <el-select v-model="analyticsDays" style="width: 120px" @change="loadAnalytics">
            <el-option :value="7" label="近 7 天"/>
            <el-option :value="30" label="近 30 天"/>
            <el-option :value="90" label="近 90 天"/>
          </el-select>
          <el-button size="small" class="ml" @click="loadAnalytics">刷新</el-button>
        </div>
        <el-row :gutter="16" class="stat-cards" v-loading="loadingAnalytics">
          <el-col :xs="24" :sm="8">
            <el-card shadow="hover" class="kpi">
              <div class="kpi-t">发送量</div>
              <div class="kpi-v">{{ analytics?.sendTotal ?? '—' }}</div>
              <div class="kpi-s">成功 {{ analytics?.sendSuccess ?? 0 }} / 失败 {{ analytics?.sendFailed ?? 0 }}</div>
            </el-card>
          </el-col>
          <el-col :xs="24" :sm="8">
            <el-card shadow="hover" class="kpi">
              <div class="kpi-t">送达率</div>
              <div class="kpi-v">{{ analytics?.deliveryRatePct != null ? analytics.deliveryRatePct + '%' : '—' }}</div>
              <div class="kpi-s">已送达 {{ analytics?.deliveredCount ?? 0 }} / 尝试 {{
                  analytics?.sendTotal ?? 0
                }}
              </div>
            </el-card>
          </el-col>
          <el-col :xs="24" :sm="8">
            <el-card shadow="hover" class="kpi">
              <div class="kpi-t">点击率</div>
              <div class="kpi-v">{{ analytics?.clickRatePct != null ? analytics.clickRatePct + '%' : '—' }}</div>
              <div class="kpi-s">已点击 {{ analytics?.clickedCount ?? 0 }} / 成功发送 {{
                  analytics?.sendSuccess ?? 0
                }}
              </div>
            </el-card>
          </el-col>
        </el-row>
        <!--柱状图-->
        <div ref="volChartRef" class="vol-chart" v-show="analytics?.volumeByDay?.length"/>
        <el-empty v-if="analytics && !analytics.volumeByDay?.length && !loadingAnalytics"
                  description="该周期暂无发送数据"/>


<!--        按模板汇总（周期内）-->
        <div class="sub-hd">按模板汇总（周期内）</div>
        <el-table :data="analytics?.byTemplate || []" stripe size="small" class="cc-table">
          <el-table-column label="模板编码" min-width="140">
            <template #default="{ row }">{{ row.templateCode || row.TEMPLATECODE || '—' }}</template>
          </el-table-column>
          <el-table-column prop="cnt" label="发送次数" width="100" align="right"/>
          <el-table-column prop="okCount" label="成功" width="80" align="right"/>
          <el-table-column prop="failCount" label="失败" width="80" align="right"/>
        </el-table>
      </el-tab-pane>
    </el-tabs>
  </el-card>
</template>

<script setup>
import {ref, reactive, onMounted, onBeforeUnmount, computed, nextTick} from 'vue'
import * as echarts from 'echarts/core'
import {BarChart} from 'echarts/charts'
import {GridComponent, TooltipComponent, LegendComponent} from 'echarts/components'
import {CanvasRenderer} from 'echarts/renderers'
import request from '../api/request'
import {ElMessage} from 'element-plus'
import {formatDateTime} from '../utils/datetime'

echarts.use([BarChart, GridComponent, TooltipComponent, LegendComponent, CanvasRenderer])

const tab = ref('tpl')
const list = ref([])
const total = ref(0)
const page = ref(1)
const dlg = ref(false)
const form = reactive({})

const logs = ref([])
const logTotal = ref(0)
const logPage = ref(1)

const sendForm = reactive({email: '', templateCode: '', content: ''})
const loadingTpl = ref(false)
const loadingLogs = ref(false)
const savingTpl = ref(false)
const sending = ref(false)
const msgStats = ref(null)

const analyticsDays = ref(30)
const analytics = ref(null)
const loadingAnalytics = ref(false)
const volChartRef = ref(null)
let volChart = null

const msgStatsTitle = computed(() => {
  const s = msgStats.value
  if (!s) return ''
  const rate = s.successRate != null ? `，通道成功率 ${s.successRate}%` : ''
  const cr = s.clickRate != null ? `；点击率 ${s.clickRate}%（${s.last30dClicked || 0}/${s.last30dSuccess || 0}）` : ''
  return `近30天发送：成功 ${s.last30dSuccess} 条，失败 ${s.last30dFailed} 条${rate}${cr}`
})


function onTabChange(name) {
  if (name === 'analytics') {
    loadAnalytics()
  }
}

async function loadStats() {
  try {
    msgStats.value = await request.get('/admin/message/stats')
  } catch (_) {
    msgStats.value = null
  }
}

async function loadAnalytics() {
  loadingAnalytics.value = true
  try {
    analytics.value = await request.get('/admin/message/analytics', {params: {days: analyticsDays.value}})
    await nextTick()
    // 发送量柱状图
    renderVolChart()
  } catch (_) {
    analytics.value = null
  } finally {
    loadingAnalytics.value = false
  }
}

//日期转成标准格式
function dayLabelStr(row) {
  const d = row.dayLabel
  if (d == null) return ''
  if (typeof d === 'string') return d.slice(0, 10)
  if (Array.isArray(d) && d.length >= 3) {
    return `${d[0]}-${String(d[1]).padStart(2, '0')}-${String(d[2]).padStart(2, '0')}`
  }
  return String(d)
}

function renderVolChart() {
  const rows = analytics.value?.volumeByDay || []
  if (!volChartRef.value) return
  if (!rows.length) {
    if (volChart) {
      volChart.dispose()
      volChart = null
    }
    return
  }
  if (!volChart) volChart = echarts.init(volChartRef.value)

  const cats = rows.map(dayLabelStr)//每日日期格式化成 2025-06-20
  const totals = rows.map((r) => Number(r.total) || 0)//发送数量
  const oks = rows.map((r) => Number(r.successTotal) || 0)//成功数量
  const fails = rows.map((r) => Number(r.failTotal) || 0)//失败数量
  volChart.setOption({
    //悬浮显示
    tooltip: {trigger: 'axis'},
    // 顶部图例
    legend: {data: ['发送总量', '成功', '失败']},
    grid: {left: 48, right: 24, top: 40, bottom: 32},
    //X轴日期
    xAxis: {type: 'category', data: cats, axisLabel: {rotate: cats.length > 14 ? 40 : 0}},
    //Y轴数量
    yAxis: {type: 'value', minInterval: 1},
    series: [
      {name: '发送总量', type: 'bar', data: totals, itemStyle: {color: '#94a3b8'}},
      {name: '成功', type: 'bar', data: oks, itemStyle: {color: '#10b981'}},
      {name: '失败', type: 'bar', data: fails, itemStyle: {color: '#f87171'}}
    ]
  })
  volChart.resize()
}

async function load() {
  loadingTpl.value = true
  try {
    const d = await request.get('/admin/message/template/page', {params: {page: page.value, size: 20}})
    list.value = d.records
    total.value = d.total
  } finally {
    loadingTpl.value = false
  }
}

async function loadLogs() {
  loadingLogs.value = true
  try {
    const d = await request.get('/admin/message/send-log/page', {params: {page: logPage.value, size: 20}})
    logs.value = d.records
    logTotal.value = d.total
  } finally {
    loadingLogs.value = false
  }
}

function open(row) {
  Object.assign(form, {code: '', name: '', content: '', ...row})
  dlg.value = true
}

async function save() {
  savingTpl.value = true
  try {
    await request.post('/admin/message/template', form)
    dlg.value = false
    load()
  } finally {
    savingTpl.value = false
  }
}

async function del(id) {
  await request.delete('/admin/message/template/' + id)
  load()
}

async function doSend() {
  sending.value = true
  try {
    await request.post('/admin/message/send-email-demo', {...sendForm})
    ElMessage.success('已提交')
    loadLogs()
    loadStats()
    if (tab.value === 'analytics') loadAnalytics()
  } finally {
    sending.value = false
  }
}

async function recordClick(row) {
  try {
    await request.post(`/admin/message/send-log/${row.id}/record-click`)
    ElMessage.success('已记录点击')
    loadLogs()
    loadStats()
    if (tab.value === 'analytics') loadAnalytics()
  } catch (_) {
  }
}

onMounted(() => {
  // 顶部统计条
  loadStats()
  // 模板列表
  load()
  // 发送记录
  loadLogs()
  window.addEventListener('resize', onWinResize)
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', onWinResize)
  if (volChart) {
    volChart.dispose()
    volChart = null
  }
})

function onWinResize() {
  volChart?.resize()
}
</script>

<style scoped>
.msg-card {
  border-radius: 16px;
  border: none;
}

.card-hd {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  margin-bottom: 12px;
}

.pg {
  margin-top: 16px;
  justify-content: flex-end;
}

.hint {
  color: #64748b;
  font-size: 13px;
  margin-bottom: 16px;
  line-height: 1.55;
}

.stat-alert {
  margin-bottom: 12px;
}

.tpl-table {
  margin-top: 0;
}

.mt {
  margin-top: 12px;
}

.mb {
  margin-bottom: 12px;
}

.ml {
  margin-left: 12px;
}

.muted {
  color: #94a3b8;
  font-size: 12px;
}

.ana-toolbar {
  display: flex;
  align-items: center;
  margin-bottom: 16px;
}

.ana-label {
  margin-right: 10px;
  font-size: 14px;
  color: #64748b;
}

.stat-cards {
  margin-bottom: 20px;
}

.kpi {
  border-radius: 12px;
}

.kpi-t {
  font-size: 13px;
  color: #64748b;
}

.kpi-v {
  font-size: 26px;
  font-weight: 700;
  color: #0f172a;
  margin: 8px 0 4px;
}

.kpi-s {
  font-size: 12px;
  color: #94a3b8;
}

.vol-chart {
  width: 100%;
  height: 320px;
  margin-bottom: 24px;
}

.sub-hd {
  font-weight: 600;
  margin: 8px 0 12px;
  color: #334155;
}
</style>

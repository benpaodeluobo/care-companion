<template>
  <el-card shadow="hover">
    <el-tabs v-model="tab">
      <el-tab-pane label="优惠券" name="list">
        <el-row :gutter="12" class="stat-row" v-if="stats">
          <el-col :xs="12" :sm="6">
            <div class="stat"><b>{{ stats.templateCount }}</b><span>券模板</span></div>
          </el-col>
          <el-col :xs="12" :sm="6">
            <div class="stat"><b>{{ stats.userCouponTotal }}</b><span>用户持有记录</span></div>
          </el-col>
          <el-col :xs="12" :sm="6">
            <div class="stat"><b>{{ stats.used }}</b><span>已使用</span></div>
          </el-col>
          <el-col :xs="12" :sm="6">
            <div class="stat"><b>{{ stats.grabbedUnused }}</b><span>未使用</span></div>
          </el-col>
        </el-row>
        <el-form inline style="margin-top:12px">
          <el-select v-model="cq.discountType" clearable placeholder="类型" style="width:100px">
            <el-option :value="1" label="满减"/>
            <el-option :value="2" label="折扣"/>
          </el-select>
          <el-select v-model="cq.status" clearable placeholder="状态" style="width:100px">
            <el-option :value="1" label="启用"/>
            <el-option :value="0" label="停用"/>
          </el-select>
          <el-button type="primary" :loading="loadingList" @click="load">查询</el-button>
          <el-button :loading="exporting" @click="exportCoupons">导出CSV</el-button>
          <el-button type="success"
                     @click="open({ discountType: 1, grabMode: 1, totalCount: 100, remainCount: 100, status: 1 })">新建优惠券
          </el-button>
        </el-form>

        <el-table :data="list" stripe style="margin-top:16px" v-loading="loadingList">
          <el-table-column prop="name" label="名称" min-width="120" show-overflow-tooltip/>
          <el-table-column label="类型">
            <template #default="{ row }">{{ row.discountType === 1 ? '满减' : '折扣' }}</template>
          </el-table-column>
          <el-table-column prop="discountValue" label="面值/折扣" width="100"/>
          <el-table-column label="是否可抢" width="100">
            <template #default="{ row }">
              <el-tag v-if="row.grabMode === 1" type="success" size="small">可抢</el-tag>
              <el-tag v-else type="info" size="small">不可抢</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="开始" width="170">
            <template #default="{ row }">{{ formatDateTime(row.startTime) }}</template>
          </el-table-column>
          <el-table-column label="结束" width="170">
            <template #default="{ row }">{{ formatDateTime(row.endTime) }}</template>
          </el-table-column>
          <el-table-column prop="remainCount" label="剩余" width="72"/>
          <el-table-column label="操作" width="160">
            <template #default="{ row }">
              <el-button link type="primary" :disabled="isNearStart(row)" @click="open(row)">编辑</el-button>
              <el-button link type="danger" @click="delCoupon(row.id)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
        <el-pagination v-model:current-page="page" :total="total" @current-change="load"
                       layout="total, prev, pager, next" class="pg"/>
        <el-dialog v-model="dlg" title="优惠券" width="500px">
          <el-form :model="form" label-width="100px">
            <el-form-item label="名称">
              <el-input v-model="form.name"/>
            </el-form-item>
            <el-form-item label="类型">
              <el-radio-group v-model="form.discountType">
                <el-radio :label="1">满减</el-radio>
                <el-radio :label="2">折扣</el-radio>
              </el-radio-group>
            </el-form-item>
            <el-form-item :label="form.discountType===1?'减免金额':'折扣(如0.9)'">
              <el-input-number v-model="form.discountValue" :min="0.01" :step="1"/>
            </el-form-item>
            <el-form-item label="门槛金额">
              <el-input-number v-model="form.minAmount" :min="0"/>
            </el-form-item>
            <el-form-item label="总库存">
              <el-input-number v-model="form.totalCount" :min="1" @change="onTotalCountChange"/>
            </el-form-item>
            <el-form-item label="剩余" v-if="form.id"><span>{{ form.remainCount }}</span></el-form-item>
            <el-form-item label="开始">
              <el-date-picker v-model="form.startTime" type="datetime" value-format="YYYY-MM-DD HH:mm:00"
                              format="YYYY-MM-DD HH:mm"
                              :disabled-date="disabledDate"
                              @change="onStartTimeChange"/>
            </el-form-item>
            <el-form-item label="结束">
              <el-date-picker v-model="form.endTime" type="datetime" value-format="YYYY-MM-DD HH:mm:00"
                              format="YYYY-MM-DD HH:mm"
                              :disabled-date="disabledDate"/>
            </el-form-item>
            <el-form-item label="可抢">
              <el-switch v-model="form.grabMode" :active-value="1" :inactive-value="0"/>
            </el-form-item>
          </el-form>
          <template #footer>
            <el-button @click="dlg=false">取消</el-button>
            <el-button type="primary" :loading="saving" @click="save">保存</el-button>
          </template>
        </el-dialog>
      </el-tab-pane>
      <el-tab-pane label="核销记录" name="verify">
        <p class="hint">查询优惠券在订单支付成功后的核销记录；支持按订单号、券名、核销时间筛选。</p>
        <el-form inline>
          <el-input v-model="vq.phone" placeholder="用户手机号" clearable style="width:140px"/>
          <el-input v-model="vq.orderNo" placeholder="订单号" clearable style="width:160px"/>
          <el-input v-model="vq.couponName" placeholder="券名称" clearable style="width:140px"/>
          <el-date-picker
              v-model="vq.usedRange"
              type="datetimerange"
              range-separator="至"
              start-placeholder="核销起"
              end-placeholder="核销止"
              value-format="YYYY-MM-DD HH:mm:ss"
              style="width:360px"
              clearable
          />
          <el-button type="primary" :loading="loadingVerify" @click="loadVerify">查询</el-button>
        </el-form>
        <el-table :data="verifyList" stripe style="margin-top:12px" v-loading="loadingVerify">
          <el-table-column prop="id" label="记录ID" width="88"/>
          <el-table-column prop="userPhone" label="用户手机" width="120"/>
          <el-table-column prop="couponName" label="优惠券" min-width="140" show-overflow-tooltip/>
          <el-table-column prop="orderNo" label="关联订单" width="168" show-overflow-tooltip/>
          <el-table-column label="核销时间" width="170">
            <template #default="{ row }">{{ formatDateTime(row.usedTime) }}</template>
          </el-table-column>
          <el-table-column label="操作" width="100" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" size="small" @click="openVerifyDetail(row.id)">详情</el-button>
            </template>
          </el-table-column>
        </el-table>
        <el-pagination v-model:current-page="vpage" :total="vtotal" @current-change="loadVerify"
                       layout="total, prev, pager, next" class="pg"/>
        <el-dialog v-model="verifyDlg" title="核销详情" width="560px" destroy-on-close>
          <template v-if="verifyDetail">
            <el-descriptions :column="1" border size="small">
              <el-descriptions-item label="核销方式">{{ verifyDetail.verifyTypeLabel }}</el-descriptions-item>
              <el-descriptions-item label="说明">{{ verifyDetail.verifyRemark }}</el-descriptions-item>
              <el-descriptions-item label="优惠券">{{ verifyDetail.coupon?.name || '—' }}</el-descriptions-item>
              <el-descriptions-item label="用户券ID">{{ verifyDetail.userCoupon?.id }}</el-descriptions-item>
              <el-descriptions-item label="核销时间">{{
                  formatDateTime(verifyDetail.userCoupon?.usedTime)
                }}
              </el-descriptions-item>
              <el-descriptions-item label="订单号">{{ verifyDetail.order?.orderNo || '—' }}</el-descriptions-item>
              <el-descriptions-item label="订单状态">{{ verifyDetail.orderStatusLabel || '—' }}</el-descriptions-item>
              <el-descriptions-item label="实付金额">{{ verifyDetail.order?.payAmount ?? '—' }}</el-descriptions-item>
            </el-descriptions>
          </template>
        </el-dialog>
      </el-tab-pane>
      <el-tab-pane label="领取与使用" name="usage">
        <el-form inline>
          <el-input v-model="uq.phone" placeholder="用户手机号" clearable style="width:140px"/>
          <el-select v-model="uq.status" clearable placeholder="券状态" style="width:120px">
            <el-option :value="0" label="未使用"/>
            <el-option :value="1" label="已使用"/>
            <el-option :value="2" label="已过期"/>
          </el-select>
          <el-button type="primary" :loading="loadingUsage" @click="loadUsage">查询</el-button>
        </el-form>
        <el-table :data="usageList" stripe style="margin-top:12px" v-loading="loadingUsage">
          <el-table-column prop="userPhone" label="用户手机" width="120"/>
          <el-table-column prop="couponName" label="优惠券" min-width="140" show-overflow-tooltip/>
          <el-table-column label="状态" width="88">
            <template #default="{ row }">
              <span v-if="row.status===0">未使用</span>
              <span v-else-if="row.status===1">已使用</span>
              <span v-else>已过期</span>
            </template>
          </el-table-column>
          <el-table-column prop="orderNo" label="订单号" width="160" show-overflow-tooltip/>
          <el-table-column label="领取时间" width="170">
            <template #default="{ row }">{{ formatDateTime(row.grabTime) }}</template>
          </el-table-column>
          <el-table-column label="使用时间" width="170">
            <template #default="{ row }">{{ formatDateTime(row.usedTime) }}</template>
          </el-table-column>
        </el-table>
        <el-pagination v-model:current-page="upage" :total="utotal" @current-change="loadUsage"
                       layout="total, prev, pager, next" class="pg"/>
      </el-tab-pane>
    </el-tabs>
  </el-card>
</template>

<script setup>
import {ref, reactive, onMounted, onBeforeUnmount} from 'vue'
import request from '../api/request'
import {ElMessage} from 'element-plus'
import {formatDateTime} from '../utils/datetime'
import {confirmInBody, isMessageBoxCancel} from '../utils/dialog'

const tab = ref('list')
const list = ref([])
const total = ref(0)
const page = ref(1)
const dlg = ref(false)
const form = reactive({})
const stats = ref(null)
const cq = reactive({discountType: null, status: null})
const loadingList = ref(false)
const loadingUsage = ref(false)
const saving = ref(false)
const exporting = ref(false)

const uq = reactive({phone: '', status: null})
const usageList = ref([])
const utotal = ref(0)
const upage = ref(1)

const vq = reactive({phone: '', orderNo: '', couponName: '', usedRange: null})
const verifyList = ref([])
const vtotal = ref(0)
const vpage = ref(1)
const loadingVerify = ref(false)
const verifyDlg = ref(false)
const verifyDetail = ref(null)

let editBtnTimer = null
const refreshFlag = ref(0)

/**
 * 加载优惠券列表 + 统计数据
 * @returns {Promise<void>}
 */
async function load() {
  loadingList.value = true
  try {
    // 加载优惠券状态卡片
    stats.value = await request.get('/admin/coupon/stats')
    // 优惠卷列表
    const d = await request.get('/admin/coupon/page', {
      params: {page: page.value, size: 14, discountType: cq.discountType, status: cq.status}
    })
    list.value = d.records
    total.value = d.total
  } finally {
    loadingList.value = false
  }
}

async function loadUsage() {
  loadingUsage.value = true
  try {
    const d = await request.get('/admin/coupon/usage/page', {
      params: {phone: uq.phone || undefined, status: uq.status, page: upage.value, size: 10}
    })
    usageList.value = d.records
    utotal.value = d.total
  } finally {
    loadingUsage.value = false
  }
}

async function loadVerify() {
  loadingVerify.value = true
  try {
    const p = {
      phone: vq.phone || undefined,
      orderNo: vq.orderNo || undefined,
      couponName: vq.couponName || undefined,
      page: vpage.value,
      size: 10
    }
    if (vq.usedRange && vq.usedRange.length === 2) {
      p.usedBegin = vq.usedRange[0]
      p.usedEnd = vq.usedRange[1]
    }
    const d = await request.get('/admin/coupon/verify/page', {params: p})
    verifyList.value = d.records
    vtotal.value = d.total
  } finally {
    loadingVerify.value = false
  }
}

async function openVerifyDetail(id) {
  verifyDetail.value = await request.get('/admin/coupon/verify/' + id)
  verifyDlg.value = true
}

async function exportCoupons() {
  exporting.value = true
  try {
    const params = new URLSearchParams()
    if (cq.discountType !== null && cq.discountType !== undefined && cq.discountType !== '') {
      params.set('discountType', String(cq.discountType))
    }
    if (cq.status !== null && cq.status !== undefined && cq.status !== '') {
      params.set('status', String(cq.status))
    }
    params.set('limit', '8000')
    const t = localStorage.getItem('admin_token')
    const res = await fetch('/api/admin/coupon/export?' + params.toString(), {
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
    a.download = 'coupons-export.csv'
    a.click()
    URL.revokeObjectURL(url)
  } finally {
    exporting.value = false
  }
}

function localYmdHm(d) {
  const p = (n) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())} ${p(d.getHours())}:${p(d.getMinutes())}:00`
}

function open(row) {
  Object.assign(form, {
    id: null, name: '', discountType: 1, discountValue: 10, minAmount: 100, totalCount: 100, remainCount: 100,
    grabMode: 1, startTime: '', endTime: '', status: 1, ...row
  })
  if (!form.id) {
    form.remainCount = form.totalCount
  }
  if (!form.startTime) form.startTime = localYmdHm(new Date())
  // 30 天后的今天此时
  if (!form.endTime) form.endTime = localYmdHm(new Date(Date.now() + 864e5 * 30))
  dlg.value = true
}

function onTotalCountChange(val) {
  if (!form.id) {
    form.remainCount = val
  }
}

async function save() {
  saving.value = true
  try {
    await request.post('/admin/coupon', form)
    dlg.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function delCoupon(id) {
  try {
    await confirmInBody('确定删除该优惠券？', '确认', {type: 'warning'})
    await request.delete('/admin/coupon/' + id)
    load()
  } catch (e) {
    if (!isMessageBoxCancel(e)) throw e
  }
}

// 缓存预热前一分钟停止编辑
function isNearStart(row) {
  // 强制触发视图刷新
  const _ = refreshFlag.value
  if (!row.startTime) return false
  //字符串时间转成 JS 日期对象
  const start = new Date(row.startTime.replace(/-/g, '/'))
  const now = new Date()
  const diffMs = start.getTime() - now.getTime()
  return diffMs <= 60000
}

function disabledDate(time) {
  const today = new Date()
  today.setHours(0, 0, 0, 0)
  return time.getTime() < today.getTime()
}

function onStartTimeChange(val) {
  if (!val) return
  const picked = new Date(val.replace(/-/g, '/'))
  const now = new Date()
  if (picked.getTime() <= now.getTime()) {
    form.startTime = localYmdHm(new Date())
  }
}

onMounted(() => {
  // 加载优惠券列表 + 统计数据
  load()
  // 加载领取使用记录
  loadUsage()
  // 加载核销记录
  loadVerify()
  // 60秒检测一次编辑按钮状态
  editBtnTimer = setInterval(() => {
    refreshFlag.value++
  }, 60000)
})

onBeforeUnmount(() => {
  if (editBtnTimer) {
    clearInterval(editBtnTimer)
    editBtnTimer = null
  }
})
</script>
<style scoped>
.pg {
  margin-top: 16px;
  justify-content: flex-end;
}

.stat-row {
  margin-bottom: 8px;
}

.stat {
  background: linear-gradient(135deg, #f0fdfa, #ecfeff);
  border-radius: 12px;
  padding: 12px 16px;
  text-align: center;
}

.stat b {
  display: block;
  font-size: 1.35rem;
  color: #0f766e;
}

.stat span {
  font-size: 12px;
  color: #64748b;
}

.hint {
  color: #64748b;
  font-size: 13px;
  margin-bottom: 12px;
  line-height: 1.5;
}
</style>

<style>
.no-seconds-popper .el-time-spinner__wrapper:last-child {
  display: none;
}
</style>

<template>
  <el-card shadow="hover">
    <el-form inline>
      <el-input v-model="q.providerKeyword" placeholder="服务人员手机/姓名" clearable style="width:160px" />
      <el-input v-model="q.orderNo" placeholder="订单号" clearable style="width:180px" />
      <el-select v-model="q.minScore" clearable placeholder="最低星级" style="width:140px">
        <el-option :value="5" label="仅5星" /><el-option :value="4" label="4星及以上" />
        <el-option :value="3" label="3星及以上" />
      </el-select>
      <el-date-picker
        v-model="q.range"
        type="datetimerange"
        range-separator="至"
        start-placeholder="评价时间起"
        end-placeholder="评价时间止"
        value-format="YYYY-MM-DD HH:mm:ss"
        style="width:360px"
      />
      <el-button type="primary" :loading="loadingList" @click="load">查询</el-button>
      <el-button :loading="exporting" @click="exportCsv">导出 CSV</el-button>
    </el-form>
    <el-table :data="list" stripe class="mt" v-loading="loadingList">
      <el-table-column prop="orderId" label="订单ID" width="96" />
      <el-table-column prop="orderNo" label="订单号" min-width="160" show-overflow-tooltip />
      <el-table-column label="用户" min-width="140" show-overflow-tooltip>
        <template #default="{ row }">{{ userDisplay(row) }}</template>
      </el-table-column>
      <el-table-column label="服务者" min-width="160" show-overflow-tooltip>
        <template #default="{ row }">{{ providerDisplay(row) }}</template>
      </el-table-column>
      <el-table-column prop="score" label="评分" width="72" />
      <el-table-column prop="content" label="内容" min-width="200" show-overflow-tooltip />
      <el-table-column label="时间" width="170">
        <template #default="{ row }">{{ formatDateTime(row.createTime) }}</template>
      </el-table-column>
    </el-table>
    <el-pagination v-model:current-page="page" :total="total" class="pg" layout="total, prev, pager, next" @current-change="load" />
  </el-card>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import request from '../api/request'
import { ElMessage } from 'element-plus'
import { formatDateTime } from '../utils/datetime'

const q = reactive({ providerKeyword: '', orderNo: '', minScore: null, range: null })
const list = ref([])
const total = ref(0)
const page = ref(1)
const loadingList = ref(false)
const exporting = ref(false)

function userDisplay(row) {
  const nick = row.userNickname && String(row.userNickname).trim()
  const phone = row.userPhone && String(row.userPhone).trim()
  if (nick && phone) return `${nick}（${phone}）`
  if (phone) return phone
  if (nick) return nick
  return '—'
}

function providerDisplay(row) {
  const name = row.providerName && String(row.providerName).trim()
  const phone = row.providerPhone && String(row.providerPhone).trim()
  if (name && phone) return `${name}（${phone}）`
  if (phone) return phone
  if (name) return name
  return row.providerId != null ? `ID ${row.providerId}` : '—'
}

function params() {
  const p = { page: page.value, size: 14 }
  if (q.providerKeyword) p.providerKeyword = q.providerKeyword.trim()
  if (q.orderNo) p.orderNo = q.orderNo.trim()
  if (q.minScore != null && q.minScore !== '') p.minScore = q.minScore
  if (q.range && q.range.length === 2) {
    p.beginTime = q.range[0]
    p.endTime = q.range[1]
  }
  return p
}

async function load() {
  loadingList.value = true
  try {
    const d = await request.get('/admin/review/page', { params: params() })
    list.value = d.records
    total.value = d.total
  } finally {
    loadingList.value = false
  }
}

function exportSearchParams() {
  const params = new URLSearchParams()
  if (q.providerKeyword) params.set('providerKeyword', q.providerKeyword.trim())
  if (q.orderNo) params.set('orderNo', q.orderNo.trim())
  if (q.minScore != null && q.minScore !== '') params.set('minScore', String(q.minScore))
  if (q.range && q.range.length === 2) {
    params.set('beginTime', q.range[0])
    params.set('endTime', q.range[1])
  }
  // params.set('limit', '8000')
  return params
}

async function exportCsv() {
  exporting.value = true
  try {
    const t = localStorage.getItem('admin_token')
    const res = await fetch('/api/admin/review/export?' + exportSearchParams().toString(), {
      headers: { Authorization: t ? 'Bearer ' + t : '' }
    })
    if (!res.ok) {
      ElMessage.error('导出失败')
      return
    }
    const blob = await res.blob()
    const url = URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = url
    a.download = 'reviews-export.csv'
    a.click()
    URL.revokeObjectURL(url)
  } finally {
    exporting.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.mt { margin-top: 12px; }
.pg { margin-top: 16px; justify-content: flex-end; }
</style>

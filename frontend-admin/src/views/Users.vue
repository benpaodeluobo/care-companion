<template>
  <el-card shadow="hover">
    <el-form inline>
      <el-input v-model="q.phone" placeholder="手机号" clearable style="width:160px" />
      <el-select v-model="q.status" placeholder="状态" clearable style="width:100px">
        <el-option :value="1" label="正常" /><el-option :value="0" label="禁用" />
      </el-select>
      <el-date-picker
        v-model="q.registerRange"
        type="datetimerange"
        range-separator="至"
        start-placeholder="注册起"
        end-placeholder="注册止"
        value-format="YYYY-MM-DD HH:mm:ss"
        style="width:360px"
      />
      <el-button type="primary" :loading="loadingList" @click="load">查询</el-button>
      <el-button :loading="exporting" @click="exportCsv">导出 CSV</el-button>
      <el-button type="success" @click="openCreate">新增用户</el-button>
    </el-form>

    <el-table :data="list" stripe v-loading="loadingList">
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column prop="phone" label="手机号" width="120" />
      <el-table-column prop="email" label="邮箱" min-width="180" show-overflow-tooltip />
      <el-table-column prop="nickname" label="昵称" width="120" show-overflow-tooltip />
      <el-table-column label="头像" width="76" align="center">
        <template #default="{ row }">
          <el-avatar v-if="fileUrl(row.avatar)" :size="40" :src="fileUrl(row.avatar)" />
          <span v-else class="muted">—</span>
        </template>
      </el-table-column>
      <el-table-column prop="status" label="状态">
        <template #default="{ row }">{{ row.status === 1 ? '正常' : '禁用' }}</template>
      </el-table-column>
      <el-table-column label="注册时间" width="170">
        <template #default="{ row }">{{ formatDateTime(row.createTime) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="260">
        <template #default="{ row }">
          <el-button link type="primary" @click="showDetail(row.id)">详情</el-button>
          <el-button link type="primary" @click="edit(row)">编辑</el-button>
          <el-button link type="danger" @click="remove(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>
    <el-pagination class="pg" v-model:current-page="page" :total="total" @current-change="load" layout="total, prev, pager, next" />

    <el-dialog v-model="dlg" :title="form.id ? '编辑用户' : '新增用户'">
      <el-form :model="form" label-width="80px">
        <el-form-item v-if="!form.id" label="手机号"><el-input v-model="form.phone" maxlength="11" /></el-form-item>
        <el-form-item v-if="!form.id" label="邮箱"><el-input v-model="form.email" placeholder="唯一，用于验证码" /></el-form-item>
        <el-form-item v-if="!form.id" label="初始密码"><el-input v-model="form.password" type="password" placeholder="默认 123456" /></el-form-item>
        <el-form-item v-if="form.id" label="邮箱"><el-input v-model="form.email" placeholder="修改绑定邮箱" /></el-form-item>
        <el-form-item label="昵称"><el-input v-model="form.nickname" /></el-form-item>
        <el-form-item label="头像">
          <div class="avatar-field">
            <el-avatar v-if="fileUrl(form.avatar)" :size="48" :src="fileUrl(form.avatar)" />
            <el-avatar v-else :size="48">{{ (form.nickname || '?')[0] }}</el-avatar>
            <el-upload
              :show-file-list="false"
              accept="image/jpeg,image/png,image/webp,image/gif"
              :http-request="onUserAvatarUpload"
            >
              <el-button size="small">上传到 OSS</el-button>
            </el-upload>
            <el-input v-model="form.avatar" placeholder="或粘贴图片 URL" clearable class="avatar-url" />
          </div>
        </el-form-item>
        <el-form-item label="状态">
          <el-radio-group v-model="form.status"><el-radio :label="1">正常</el-radio><el-radio :label="0">禁用</el-radio></el-radio-group>
        </el-form-item>
        <el-form-item label="新密码"><el-input v-model="form.password" type="password" placeholder="不填不改" /></el-form-item>
      </el-form>
      <template #footer><el-button @click="dlg=false">取消</el-button><el-button type="primary" @click="save">保存</el-button></template>
    </el-dialog>
    <el-dialog v-model="detailDlg" title="用户详情" width="480px" destroy-on-close>
      <el-descriptions v-if="detail" :column="1" border size="small">
        <el-descriptions-item label="ID">{{ detail.id }}</el-descriptions-item>
        <el-descriptions-item label="手机">{{ detail.phone }}</el-descriptions-item>
        <el-descriptions-item label="邮箱">{{ detail.email || '—' }}</el-descriptions-item>
        <el-descriptions-item label="昵称">{{ detail.nickname }}</el-descriptions-item>
        <el-descriptions-item label="状态">{{ detail.status === 1 ? '正常' : '禁用' }}</el-descriptions-item>
        <el-descriptions-item label="头像">
          <el-avatar v-if="fileUrl(detail.avatar)" :size="56" :src="fileUrl(detail.avatar)" />
          <span v-else>—</span>
        </el-descriptions-item>
        <el-descriptions-item label="注册时间">{{ formatDateTime(detail.createTime) }}</el-descriptions-item>
      </el-descriptions>
    </el-dialog>
  </el-card>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import request from '../api/request'
import { ElMessage } from 'element-plus'
import { formatDateTime } from '../utils/datetime'
import { confirmInBody, isMessageBoxCancel } from '../utils/dialog'
import { resolveFileUrl } from '../utils/files'
import { postAdminFile } from '../utils/adminUpload'

const q = reactive({ phone: '', status: null, registerRange: null })
const list = ref([])
const total = ref(0)
const page = ref(1)
const dlg = ref(false)
const form = reactive({ id: null, phone: '', email: '', nickname: '', avatar: '', status: 1, password: '' })
const detailDlg = ref(false)
const detail = ref(null)
const loadingList = ref(false)
const exporting = ref(false)

function fileUrl(p) {
  return resolveFileUrl(p)
}

async function onUserAvatarUpload({ file }) {
  try {
    form.avatar = await postAdminFile('/admin/user/upload-avatar', file)
  } catch {
    /* 全局提示 */
  }
}

function userListParams() {
  const p = { phone: q.phone, status: q.status, page: page.value, size: 16 }
  if (q.registerRange && q.registerRange.length === 2) {
    p.registerBegin = q.registerRange[0]
    p.registerEnd = q.registerRange[1]
  }
  return p
}
async function load() {
  loadingList.value = true
  try {
    const d = await request.get('/admin/user/page', { params: userListParams() })
    list.value = d.records
    total.value = d.total
  } finally {
    loadingList.value = false
  }
}
function openCreate() {
  Object.assign(form, { id: null, phone: '', email: '', password: '123456', nickname: '', avatar: '', status: 1 })
  dlg.value = true
}
function edit(row) {
  // 批量赋值
  Object.assign(form, {
    id: row.id,
    email: row.email || '',
    nickname: row.nickname,
    avatar: row.avatar || '',
    status: row.status,
    password: ''
  })
  dlg.value = true
}
async function remove(row) {
  try {
    await confirmInBody('确定删除用户「' + row.phone + '」？', '确认', { type: 'warning' })
    await request.delete('/admin/user/' + row.id)
    load()
  } catch (e) {
    if (!isMessageBoxCancel(e)) throw e
  }
}
async function save() {
  await request.post('/admin/user', form)
  dlg.value = false
  load()
}
async function showDetail(id) {
  detail.value = await request.get('/admin/user/detail/' + id)
  detailDlg.value = true
}
function exportQueryParams() {
  const params = new URLSearchParams()
  if (q.phone) params.set('phone', q.phone)
  if (q.status !== null && q.status !== undefined && q.status !== '') params.set('status', String(q.status))
  if (q.registerRange && q.registerRange.length === 2) {
    params.set('registerBegin', q.registerRange[0])
    params.set('registerEnd', q.registerRange[1])
  }
  // params.set('limit', '8000')
  return params
}
async function exportCsv() {
  exporting.value = true
  try {
    const t = localStorage.getItem('admin_token')
    const res = await fetch('/api/admin/user/export?' + exportQueryParams().toString(), {
      headers: { Authorization: t ? 'Bearer ' + t : '' }
    })
    if (!res.ok) {
      ElMessage.error('导出失败')
      return
    }
    // 获取后端CSV BLOB接受收，让浏览器下载
    const blob = await res.blob()
    const url = URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = url
    a.download = 'users-export.csv'
    a.click()
    URL.revokeObjectURL(url)
  } finally {
    exporting.value = false
  }
}
onMounted(load)
</script>

<style scoped>
.pg {
  margin-top: 16px;
  justify-content: flex-end;
}
.avatar-field {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
}
.avatar-url {
  flex: 1;
  min-width: 200px;
}
.muted {
  color: #94a3b8;
}
</style>

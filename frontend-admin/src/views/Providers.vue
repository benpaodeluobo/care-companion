<template>
  <el-card shadow="hover">
    <el-tabs v-model="tab" @tab-change="onTab">
      <el-tab-pane label="列表管理" name="list">
        <el-form inline>
          <el-input v-model="q.realName" placeholder="姓名" clearable style="width:120px"/>
          <el-input v-model="q.phone" placeholder="手机号" clearable style="width:140px"/>
          <el-select v-model="q.certStatus" clearable placeholder="认证" style="width:120px">
            <el-option :value="0" label="待审"/>
            <el-option :value="1" label="通过"/>
            <el-option :value="2" label="拒绝"/>
          </el-select>
          <el-select v-model="q.status" clearable placeholder="账号状态" style="width:120px">
            <el-option :value="1" label="正常"/>
            <el-option :value="0" label="禁用"/>
          </el-select>

          <el-button type="primary" :loading="loadingList" @click="load">查询</el-button>
          <el-button type="success" @click="openForm(null)">新增陪诊师</el-button>
        </el-form>

        <el-table :data="list" stripe v-loading="loadingList">
          <el-table-column prop="realName" label="姓名" width="100"/>
          <el-table-column label="头像" width="72" align="center">
            <template #default="{ row }">
              <el-avatar v-if="imgUrl(row.avatar)" :size="40" :src="imgUrl(row.avatar)"/>
              <span v-else class="muted">—</span>
            </template>
          </el-table-column>
          <el-table-column prop="phone" label="手机" width="120"/>
          <el-table-column prop="email" label="邮箱" min-width="180" show-overflow-tooltip/>
          <el-table-column label="身份证" width="180">
            <template #default="{ row }">
              <span v-if="row.idCard">{{ maskIdCard(row.idCard) }}</span>
              <span v-else class="muted">—</span>
            </template>
          </el-table-column>
          <el-table-column label="凭证" width="100">
            <template #default="{ row }">
              <el-image v-if="row.certPhotoUrl" :src="imgUrl(row.certPhotoUrl)" style="width:48px;height:48px"
                        fit="cover" preview-teleported/>
              <span v-else class="muted">—</span>
            </template>
          </el-table-column>
          <el-table-column label="认证">
            <template #default="{ row }">
              <el-tag v-if="row.certStatus===0" type="warning">待审</el-tag>
              <el-tag v-else-if="row.certStatus===1" type="success">通过</el-tag>
              <el-tag v-else type="danger">拒绝</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="等级" width="110">
            <template #default="{ row }">{{ levelText(row.level) }}</template>
          </el-table-column>
          <el-table-column label="操作" width="280">
            <template #default="{ row }">
              <el-button link type="primary" @click="openForm(row)">编辑</el-button>
              <el-button link type="success" v-if="row.certStatus===0" @click="cert(row.id,1)">通过</el-button>
              <el-button link type="danger" v-if="row.certStatus===0" @click="cert(row.id,2)">拒绝</el-button>
              <el-button link type="danger" @click="remove(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>

        <el-pagination class="pg" v-model:current-page="page" :total="total" @current-change="load"
                       layout="total, prev, pager, next"/>
      </el-tab-pane>
      <el-tab-pane label="绩效统计" name="perf">
        <el-table :data="perfList" stripe v-loading="loadingPerf" class="cc-table" style="width: 100%;">
          <el-table-column prop="realName" label="姓名" flex="1"/>
          <el-table-column label="等级" flex="1">
            <template #default="{ row }">
              {{ levelText(row.level) }}
            </template>
          </el-table-column>
          <el-table-column prop="phone" label="手机" flex="1"/>
          <el-table-column prop="completedOrders" label="完成单量" flex="1" align="right"/>
          <el-table-column label="评价均分" flex="1" align="right">
            <template #default="{ row }">{{ scoreText(row.avgScore) }}</template>
          </el-table-column>
          <el-table-column label="账面收益" flex="1" align="right">
            <template #default="{ row }">{{ money(row.totalEarning) }}</template>
          </el-table-column>
        </el-table>

        <el-pagination class="pg" v-model:current-page="perfPage" :total="perfTotal" @current-change="loadPerf"
                       layout="total, prev, pager, next"/>
      </el-tab-pane>
    </el-tabs>
    <el-dialog v-model="dlg" :title="form.id ? '编辑陪诊师' : '新增陪诊师'" width="520px" destroy-on-close>
      <el-form :model="form" label-width="96px">
        <el-form-item v-if="!form.id" label="手机号">
          <el-input v-model="form.phone" maxlength="11"/>
        </el-form-item>
        <el-form-item v-if="!form.id" label="邮箱">
          <el-input v-model="form.email" placeholder="唯一，用于验证码"/>
        </el-form-item>
        <el-form-item v-if="!form.id" label="初始密码">
          <el-input v-model="form.password" type="password" placeholder="默认 123456"/>
        </el-form-item>
        <el-form-item v-if="form.id" label="邮箱">
          <el-input v-model="form.email"/>
        </el-form-item>
        <el-form-item label="姓名">
          <el-input v-model="form.realName"/>
        </el-form-item>
        <el-form-item label="头像">
          <div class="img-field">
            <el-avatar v-if="imgUrl(form.avatar)" :size="48" :src="imgUrl(form.avatar)"/>
            <el-avatar v-else :size="48">{{ (form.realName || '?')[0] }}</el-avatar>
            <el-upload
                :show-file-list="false"
                accept="image/jpeg,image/png,image/webp,image/gif"
                :http-request="onProviderAvatarUpload"
            >
              <el-button size="small">上传头像</el-button>
            </el-upload>
            <el-input v-model="form.avatar" placeholder="或粘贴 URL" clearable class="img-url"/>
          </div>
        </el-form-item>
        <el-form-item label="认证凭证">
          <div class="img-field">
            <el-image
                v-if="imgUrl(form.certPhotoUrl)"
                :src="imgUrl(form.certPhotoUrl)"
                style="width:56px;height:56px;border-radius:8px"
                fit="cover"
                preview-teleported
            />
            <el-upload
                :show-file-list="false"
                accept="image/jpeg,image/png,image/webp,image/gif"
                :http-request="onProviderCertUpload"
            >
              <el-button size="small">上传凭证</el-button>
            </el-upload>
            <el-input v-model="form.certPhotoUrl" placeholder="或粘贴 URL" clearable class="img-url"/>
          </div>
        </el-form-item>
        <el-form-item label="等级">
          <el-select v-model="form.level" style="width:100%" disabled>
            <el-option v-for="o in levelOptions" :key="o.value" :label="o.label" :value="o.value"/>
          </el-select>

        </el-form-item>
        <el-form-item label="状态">
          <el-radio-group v-model="form.status">
            <el-radio :label="1">正常</el-radio>
            <el-radio :label="0">禁用</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item v-if="form.id" label="认证状态">
          <el-select v-model="form.certStatus" style="width:100%">
            <el-option :value="0" label="待审"/>
            <el-option :value="1" label="通过"/>
            <el-option :value="2" label="拒绝"/>
          </el-select>
        </el-form-item>
        <el-form-item v-if="form.id" label="新密码">
          <el-input v-model="form.password" type="password" placeholder="不填不改"/>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dlg=false">取消</el-button>
        <el-button type="primary" @click="saveForm">保存</el-button>
      </template>
    </el-dialog>
  </el-card>
</template>

<script setup>
import {ref, reactive, onMounted} from 'vue'
import {useRoute} from 'vue-router'
import request from '../api/request'
import {confirmInBody, promptInBody, isMessageBoxCancel} from '../utils/dialog'
import {resolveFileUrl} from '../utils/files'
import {postAdminFile} from '../utils/adminUpload'


const tab = ref('list')
const route = useRoute()
const q = reactive({phone: '', realName: '', certStatus: null, status: null})
const list = ref([])
const total = ref(0)
const page = ref(1)
const dlg = ref(false)
const form = reactive({})

const perfList = ref([])
const perfTotal = ref(0)
const perfPage = ref(1)
const loadingList = ref(false)
const loadingPerf = ref(false)
const levelOptions = [
  {value: 1, label: '新手'},
  {value: 2, label: '中级陪诊师'},
  {value: 3, label: '高级陪诊师'}
]

function imgUrl(path) {
  return resolveFileUrl(path)
}

async function onProviderAvatarUpload({file}) {
  try {
    form.avatar = await postAdminFile('/admin/provider/upload-avatar', file)
  } catch {
    /* 全局提示 */
  }
}

async function onProviderCertUpload({file}) {
  try {
    form.certPhotoUrl = await postAdminFile('/admin/provider/upload-cert', file)
  } catch {
    /* 全局提示 */
  }
}

function scoreText(v) {
  if (v == null || v === '') return '—'
  return Number(v).toFixed(1)
}

function money(v) {
  if (v == null || v === '') return '0.00'
  return Number(v).toFixed(2)
}

function levelText(v) {
  const hit = levelOptions.find((x) => x.value === Number(v))
  return hit ? hit.label : '新手'
}

function maskIdCard(idCard) {
  if (!idCard || typeof idCard !== 'string') return ''
  const str = idCard.trim()
  if (str.length <= 6) return str
  if (str.length <= 10) {
    return str.substring(0, 3) + '***' + str.substring(str.length - 2)
  }
  return str.substring(0, 3) + '****' + str.substring(str.length - 4)
}

async function load() {
  loadingList.value = true
  try {
    const d = await request.get('/admin/provider/page', {params: {...q, page: page.value, size: 9}})
    list.value = d.records
    total.value = d.total
  } finally {
    loadingList.value = false
  }
}

async function loadPerf() {
  loadingPerf.value = true
  try {
    const d = await request.get('/admin/provider/performance/page', {params: {page: perfPage.value, size: 15}})
    perfList.value = d.records
    perfTotal.value = d.total
  } finally {
    loadingPerf.value = false
  }
}

function onTab(name) {
  if (name === 'perf') loadPerf()
}

function openForm(row) {
  if (row) {
    Object.assign(form, {
      id: row.id,
      phone: row.phone,
      email: row.email || '',
      realName: row.realName,
      avatar: row.avatar || '',
      certPhotoUrl: row.certPhotoUrl || '',
      level: row.level,
      status: row.status,
      certStatus: row.certStatus,
      password: ''
    })
  } else {
    Object.assign(form, {
      id: null,
      phone: '',
      email: '',
      password: '123456',
      realName: '',
      avatar: '',
      certPhotoUrl: '',
      level: 1,
      status: 1,
      certStatus: 0
    })
  }
  dlg.value = true
}

async function saveForm() {
  await request.post('/admin/provider', form)
  dlg.value = false
  load()
}

async function cert(id, status) {
  try {
    const {value} = await promptInBody('备注', status === 1 ? '审核通过' : '拒绝', {
      inputPlaceholder: '选填'
    })
    await request.post(`/admin/provider/cert/${id}`, null, {params: {status, remark: value || ''}})
    load()
  } catch (e) {
    if (!isMessageBoxCancel(e)) throw e
  }
}

async function remove(row) {
  try {
    await confirmInBody('确定删除陪诊师「' + row.realName + '」？', '确认', {type: 'warning'})
    await request.delete('/admin/provider/' + row.id)
    load()
  } catch (e) {
    if (!isMessageBoxCancel(e)) throw e
  }
}

onMounted(() => {
  // 读取路由里的 certStatus 参数
  const raw = route.query.certStatus
  if (raw !== undefined && raw !== null && raw !== '') {
    const n = Number(raw)
    // 把值赋值给查询条件
    if (!Number.isNaN(n)) q.certStatus = n
  }
  load()
})
</script>
<style scoped>
.pg {
  margin-top: 16px;
  justify-content: flex-end;
}

.muted {
  color: #94a3b8;
  font-size: 13px;
}

.hint {
  font-size: 13px;
  color: #64748b;
  margin-bottom: 12px;
  line-height: 1.5;
}

.level-tip {
  font-size: 12px;
  color: #64748b;
  margin-top: 6px;
  line-height: 1.4;
}

.img-field {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
}

.img-url {
  flex: 1;
  min-width: 180px;
}
</style>

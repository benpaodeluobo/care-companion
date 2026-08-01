<template>
  <el-card shadow="hover">
    <el-form inline>
      <el-input v-model="sq.name" placeholder="名称" clearable style="width:140px"/>
      <el-select v-model="sq.status" clearable placeholder="状态" style="width:100px">
        <el-option :value="1" label="上架"/>
        <el-option :value="0" label="下架"/>
      </el-select>
      <el-button type="primary" :loading="loadingList" @click="load">查询</el-button>
      <el-button type="primary" @click="open({})">新增服务</el-button>
    </el-form>


    <el-table :data="list" stripe style="margin-top:16px" v-loading="loadingList">
      <el-table-column prop="name" label="名称"/>
      <el-table-column label="服务照片" width="88" align="center">
        <template #default="{ row }">
          <el-image
              v-if="row.coverUrl"
              :src="row.coverUrl"
              style="width:52px;height:52px;border-radius:8px"
              fit="cover"
              preview-teleported
          />
          <span v-else class="muted">—</span>
        </template>
      </el-table-column>
      <el-table-column prop="subtitle" label="副标题"/>
      <el-table-column prop="price" label="基础价"/>
      <el-table-column prop="durationHours" label="时长(小时)" width="110"/>
      <el-table-column prop="sortOrder" label="排序序号" width="100" align="center"/>
      <el-table-column label="状态" width="100" align="center">
        <template #default="{ row }">
          <el-tag v-if="row.status === 1" type="success" size="small">上架</el-tag>
          <el-tag v-else type="danger" size="small">下架</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="createTime" label="创建时间" width="170" align="center"/>
      <el-table-column label="操作" width="220">
        <template #default="{ row }">
          <el-button link type="primary" @click="open(row)">编辑</el-button>
          <el-button link type="primary" @click="openItems(row)">加购子项</el-button>
          <el-button link type="danger" @click="del(row.id)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>


    <el-pagination v-model:current-page="page" :total="total" @current-change="load" class="pg"
                   layout="total, prev, pager, next"/>
    <el-dialog v-model="dlg" :title="form.id ? '编辑' : '新增'" width="520px">
      <el-form :model="form" label-width="100px">
        <el-form-item label="名称">
          <el-input v-model="form.name"/>
        </el-form-item>
        <el-form-item label="副标题">
          <el-input v-model="form.subtitle"/>
        </el-form-item>
        <el-form-item label="封面图">
          <div class="cover-field">
            <el-image
                v-if="form.coverUrl"
                :src="form.coverUrl"
                style="width:64px;height:64px;border-radius:8px"
                fit="cover"
                preview-teleported
            />
            <el-upload
                :show-file-list="false"
                accept="image/jpeg,image/png,image/webp,image/gif"
                :http-request="onCoverUpload"
            >
              <el-button size="small">上传到 OSS</el-button>
            </el-upload>
            <el-input v-model="form.coverUrl" placeholder="或粘贴封面 URL" clearable class="cover-url-inp"/>
          </div>
        </el-form-item>
        <el-form-item label="基础价">
          <el-input-number v-model="form.price" :min="0" :step="10"/>
        </el-form-item>
        <el-form-item label="时长(小时)">
          <el-input-number v-model="form.durationHours" :min="1"/>
        </el-form-item>
        <el-form-item label="说明">
          <el-input v-model="form.description" type="textarea" rows="3"/>
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="form.sortOrder"/>
        </el-form-item>
        <el-form-item label="状态">
          <el-radio-group v-model="form.status">
            <el-radio :label="1">上架</el-radio>
            <el-radio :label="0">下架</el-radio>
          </el-radio-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dlg=false">取消</el-button>
        <el-button type="primary" @click="save">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="itemDlg" :title="'加购子项 — ' + (itemTypeName || '')" width="820px" destroy-on-close>
      <el-button type="primary" size="small" @click="addItemRow" style="margin-bottom:12px">新增一行</el-button>
      <el-table :data="itemRows" stripe size="small" v-loading="loadingItems">
        <el-table-column label="名称" min-width="180">
          <template #default="{ row }">
            <el-input v-model="row.name" size="small" placeholder="名称"/>
          </template>
        </el-table-column>
        <el-table-column label="加价" width="140">
          <template #default="{ row }">
            <el-input-number v-model="row.extraPrice" :min="0" :step="5" size="small"/>
          </template>
        </el-table-column>
        <el-table-column label="排序" width="130">
          <template #default="{ row }">
            <el-input-number v-model="row.sortOrder" :min="0" size="small"/>
          </template>
        </el-table-column>
        <el-table-column label="上架" width="100">
          <template #default="{ row }">
            <el-switch v-model="row.status" :active-value="1" :inactive-value="0"/>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="100">
          <template #default="{ row }">
            <el-button link type="danger" size="small" @click="removeItemRow(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <template #footer>
        <el-button @click="itemDlg = false">关闭</el-button>
        <el-button type="primary" :loading="savingItems" @click="saveAllItems">保存全部</el-button>
      </template>
    </el-dialog>
  </el-card>
</template>

<script setup>
import {ref, reactive, onMounted} from 'vue'
import request from '../api/request'
import {ElMessage} from 'element-plus'
import {postAdminFile} from '../utils/adminUpload'

const sq = reactive({name: '', status: null})
const list = ref([])
const total = ref(0)
const page = ref(1)
const dlg = ref(false)
const form = reactive({
  id: null,
  name: '',
  subtitle: '',
  coverUrl: '',
  price: 99,
  durationHours: 2,
  description: '',
  sortOrder: 0,
  status: 1
})
const loadingList = ref(false)

const itemDlg = ref(false)
const itemTypeId = ref(null)
const itemTypeName = ref('')
const itemRows = ref([])
const loadingItems = ref(false)
const savingItems = ref(false)

async function load() {
  loadingList.value = true
  try {
    const d = await request.get('/admin/service-type/page', {
      params: {page: page.value, size: 8, name: sq.name || undefined, status: sq.status}
    })
    list.value = d.records
    total.value = d.total
  } finally {
    loadingList.value = false
  }
}

async function onCoverUpload({file}) {
  try {
    form.coverUrl = await postAdminFile('/admin/service-type/upload-cover', file)
  } catch {
    /* 全局提示 */
  }
}

function open(row) {
  Object.assign(form, {
    id: null,
    name: '',
    subtitle: '',
    coverUrl: '',
    price: 99,
    durationHours: 2,
    description: '',
    sortOrder: 0,
    status: 1,
    ...row
  })
  dlg.value = true
}

async function save() {
  await request.post('/admin/service-type', form)
  dlg.value = false
  load()
}

async function del(id) {
  await request.delete('/admin/service-type/' + id)
  load()
}

async function openItems(row) {
  itemTypeId.value = row.id
  itemTypeName.value = row.name
  itemDlg.value = true
  loadingItems.value = true
  try {
    const rows = await request.get('/admin/service-type/item/list', {params: {serviceTypeId: row.id}})
    itemRows.value = (rows || []).map((r) => ({
      id: r.id,
      serviceTypeId: row.id,
      name: r.name,
      extraPrice: Number(r.extraPrice || 0),
      sortOrder: r.sortOrder ?? 0,
      status: r.status ?? 1
    }))
  } finally {
    loadingItems.value = false
  }
}

function addItemRow() {
  itemRows.value.push({
    id: null,
    serviceTypeId: itemTypeId.value,
    name: '',
    extraPrice: 0,
    sortOrder: itemRows.value.length,
    status: 1
  })
}

async function removeItemRow(row) {
  if (row.id) {
    try {
      await request.delete('/admin/service-type/item/' + row.id)
    } catch (_) {
      return
    }
  }
  const i = itemRows.value.indexOf(row)
  if (i >= 0) itemRows.value.splice(i, 1)
}

async function saveAllItems() {
  savingItems.value = true
  try {
    for (const r of itemRows.value) {
      if (!r.name || !String(r.name).trim()) continue
      await request.post('/admin/service-type/item', {
        id: r.id,
        serviceTypeId: itemTypeId.value,
        name: String(r.name).trim(),
        extraPrice: r.extraPrice,
        sortOrder: r.sortOrder,
        status: r.status
      })
    }
    ElMessage.success('已保存')
    await openItems({id: itemTypeId.value, name: itemTypeName.value})
  } finally {
    savingItems.value = false
  }
}

onMounted(load)
</script>
<style scoped>
.pg {
  margin-top: 16px;
  justify-content: flex-end;
}

.cover-field {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
}

.cover-url-inp {
  flex: 1;
  min-width: 200px;
}

.muted {
  color: #94a3b8;
  font-size: 13px;
}
</style>

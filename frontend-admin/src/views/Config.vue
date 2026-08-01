<template>
  <el-card class="config-card" shadow="never">
    <el-table :data="list" stripe class="cc-table" v-loading="loading">
      <el-table-column prop="configKey" label="键" width="250" />
      <el-table-column prop="configValue" label="值" min-width="50">
        <template #default="{ row }"><el-input v-model="row.configValue" size="small" /></template>
      </el-table-column>
      <el-table-column prop="remark" label="说明" min-width="160" show-overflow-tooltip />
      <el-table-column label="操作" width="100" fixed="right">
        <template #default="{ row }">
          <el-button type="primary" size="small"  @click="save(row)">保存</el-button>
        </template>
      </el-table-column>
    </el-table>
    <el-pagination
      v-model:current-page="page"
      :total="total"
      :page-size="size"
      layout="total, prev, pager, next"
      class="pg"
      @current-change="load"
    />
  </el-card>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import request from '../api/request'
import { ElMessage } from 'element-plus'
const list = ref([])
const page = ref(1)
const size = 10
const total = ref(0)
const loading = ref(false)
// const savingKey = ref('')

async function load() {
  loading.value = true
  try {
    const d = await request.get('/admin/config/list', { params: { page: page.value, size } })
    list.value = d.records
    total.value = d.total
  } finally {
    loading.value = false
  }
}

onMounted(() => load())

async function save(row) {

  try {
    await request.post('/admin/config', row)
    ElMessage.success('保存成功')
  } catch (err) {
    ElMessage.error('保存失败：' + err.message)
  }
}
</script>

<style scoped>
.config-card { border-radius: 16px; border: none; }
.pg { margin-top: 12px; justify-content: flex-end; }
</style>

<template>
  <el-card class="content-card" shadow="never">
    <el-tabs v-model="active">
      <!-- ========== 公告管理 ========== -->
      <el-tab-pane label="公告管理" name="announcement">
        <div>
          <el-button type="primary" @click="ann_open({})">新增公告</el-button>
          <el-table :data="ann_list" stripe style="margin-top:12px" class="cc-table" v-loading="ann_loading">
            <el-table-column prop="title" label="标题" min-width="50"/>
            <el-table-column prop="content" label="内容" min-width="200" show-overflow-tooltip/>
            <el-table-column prop="status" label="状态" width="88">
              <template #default="{ row }">
                <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">{{
                    row.status === 1 ? '发布' : '下架'
                  }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="140" fixed="right">
              <template #default="{ row }">
                <el-button link type="primary" @click="ann_open(row)">编辑</el-button>
                <el-button link type="danger" @click="ann_del(row.id)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
          <el-pagination v-model:current-page="ann_page" :total="ann_total" layout="total, prev, pager, next"
                         @current-change="loadAnn" class="pg"/>
          <el-dialog v-model="ann_dlg" title="公告" width="520px" destroy-on-close>
            <el-form label-width="72px">
              <el-form-item label="标题">
                <el-input v-model="ann_form.title" placeholder="标题"/>
              </el-form-item>
              <el-form-item label="内容">
                <el-input v-model="ann_form.content" type="textarea" :rows="4" placeholder="内容"/>
              </el-form-item>
              <el-form-item label="状态">
                <el-radio-group v-model="ann_form.status">
                  <el-radio :label="1">发布</el-radio>
                  <el-radio :label="0">下架</el-radio>
                </el-radio-group>
              </el-form-item>
            </el-form>
            <template #footer>
              <el-button @click="ann_dlg = false">取消</el-button>
              <el-button type="primary" :loading="ann_saving" @click="ann_save">保存</el-button>
            </template>
          </el-dialog>
        </div>
      </el-tab-pane>

      <!-- ========== 常见问题 ========== -->
      <el-tab-pane label="常见问题" name="faq">
        <div>
          <el-button type="primary" @click="faq_open({})">新增问题</el-button>
          <el-table :data="faq_list" stripe style="margin-top:12px" class="cc-table" v-loading="faq_loading">
            <el-table-column prop="question" label="问题" min-width="50" show-overflow-tooltip/>
            <el-table-column prop="category" label="分类" width="150"/>
            <el-table-column prop="answer" label="内容" min-width="200" show-overflow-tooltip/>
            <el-table-column label="操作" width="140" fixed="right">
              <template #default="{ row }">
                <el-button link type="primary" @click="faq_open(row)">编辑</el-button>
                <el-button link type="danger" @click="faq_del(row.id)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
          <el-pagination v-model:current-page="faq_page" :total="faq_total" layout="total, prev, pager, next"
                         @current-change="loadFaq" class="pg"/>
          <el-dialog v-model="faq_dlg" title="常见问题" width="520px" destroy-on-close>
            <el-form label-width="72px">
              <el-form-item label="问题">
                <el-input v-model="faq_form.question" placeholder="问题"/>
              </el-form-item>
              <el-form-item label="回答">
                <el-input v-model="faq_form.answer" type="textarea" :rows="4"/>
              </el-form-item>
              <el-form-item label="分类">
                <el-input v-model="faq_form.category" placeholder="如：通用"/>
              </el-form-item>
            </el-form>
            <template #footer>
              <el-button @click="faq_dlg = false">取消</el-button>
              <el-button type="primary" :loading="faq_saving" @click="faq_save">保存</el-button>
            </template>
          </el-dialog>
        </div>
      </el-tab-pane>

      <!-- ========== 帮助文档 ========== -->
      <el-tab-pane label="帮助文档" name="help">
        <div>
          <el-button type="primary" @click="hlp_open({ status: 1, sortOrder: 0, category: '指南' })">新增文档
          </el-button>
          <el-table :data="hlp_list" stripe style="margin-top:12px" class="cc-table" v-loading="hlp_loading">
            <el-table-column prop="title" label="标题" min-width="50" show-overflow-tooltip/>
            <el-table-column prop="category" label="分类" width="150"/>
            <el-table-column prop="content" label="内容" min-width="200" show-overflow-tooltip/>
            <el-table-column label="状态" width="88">
              <template #default="{ row }">
                <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">{{
                    row.status === 1 ? '上架' : '下架'
                  }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="sortOrder" label="排序" width="72"/>
            <el-table-column label="操作" width="140" fixed="right">
              <template #default="{ row }">
                <el-button link type="primary" @click="hlp_open(row)">编辑</el-button>
                <el-button link type="danger" @click="hlp_del(row.id)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
          <el-pagination v-model:current-page="hlp_page" :total="hlp_total" layout="total, prev, pager, next"
                         @current-change="loadHlp" class="pg"/>
          <el-dialog v-model="hlp_dlg" title="帮助文档" width="640px" destroy-on-close>
            <el-form label-width="72px">
              <el-form-item label="标题">
                <el-input v-model="hlp_form.title"/>
              </el-form-item>
              <el-form-item label="分类">
                <el-input v-model="hlp_form.category"/>
              </el-form-item>
              <el-form-item label="排序">
                <el-input-number v-model="hlp_form.sortOrder" :min="0"/>
              </el-form-item>
              <el-form-item label="状态">
                <el-radio-group v-model="hlp_form.status">
                  <el-radio :label="1">上架</el-radio>
                  <el-radio :label="0">下架</el-radio>
                </el-radio-group>
              </el-form-item>
              <el-form-item label="正文">
                <el-input v-model="hlp_form.content" type="textarea" :rows="10" placeholder="支持较长说明"/>
              </el-form-item>
            </el-form>
            <template #footer>
              <el-button @click="hlp_dlg = false">取消</el-button>
              <el-button type="primary" :loading="hlp_saving" @click="hlp_save">保存</el-button>
            </template>
          </el-dialog>
        </div>
      </el-tab-pane>
    </el-tabs>
  </el-card>
</template>

<script setup>
import {ref, reactive, onMounted} from 'vue'
import request from '../api/request'

const active = ref('announcement')

// ===== 公告 =====
const ann_list = ref([])
const ann_total = ref(0)
const ann_page = ref(1)
const ann_dlg = ref(false)
const ann_form = reactive({})
const ann_loading = ref(false)
const ann_saving = ref(false)

async function loadAnn() {
  ann_loading.value = true
  try {
    const d = await request.get('/admin/content/announcement/page', {params: {page: ann_page.value, size: 14}})
    ann_list.value = d.records;
    ann_total.value = d.total
  } finally {
    ann_loading.value = false
  }
}

function ann_open(row) {
  Object.assign(ann_form, {title: '', content: '', status: 1, ...row});
  ann_dlg.value = true
}

async function ann_save() {
  ann_saving.value = true
  try {
    await request.post('/admin/content/announcement', ann_form);
    ann_dlg.value = false;
    loadAnn()
  } finally {
    ann_saving.value = false
  }
}

async function ann_del(id) {
  await request.delete('/admin/content/announcement/' + id);
  loadAnn()
}

// ===== 常见问题 =====
const faq_list = ref([])
const faq_total = ref(0)
const faq_page = ref(1)
const faq_dlg = ref(false)
const faq_form = reactive({})
const faq_loading = ref(false)
const faq_saving = ref(false)

async function loadFaq() {
  faq_loading.value = true
  try {
    const d = await request.get('/admin/content/faq/page', {params: {page: faq_page.value, size: 14}})
    faq_list.value = d.records;
    faq_total.value = d.total
  } finally {
    faq_loading.value = false
  }
}

function faq_open(row) {
  Object.assign(faq_form, {question: '', answer: '', category: '通用', sortOrder: 0, ...row});
  faq_dlg.value = true
}

async function faq_save() {
  faq_saving.value = true
  try {
    await request.post('/admin/content/faq', faq_form);
    faq_dlg.value = false;
    loadFaq()
  } finally {
    faq_saving.value = false
  }
}

async function faq_del(id) {
  await request.delete('/admin/content/faq/' + id);
  loadFaq()
}

// ===== 帮助文档 =====
const hlp_list = ref([])
const hlp_total = ref(0)
const hlp_page = ref(1)
const hlp_dlg = ref(false)
const hlp_form = reactive({})
const hlp_loading = ref(false)
const hlp_saving = ref(false)

async function loadHlp() {
  hlp_loading.value = true
  try {
    const d = await request.get('/admin/content/help/page', {params: {page: hlp_page.value, size: 14}})
    hlp_list.value = d.records;
    hlp_total.value = d.total
  } finally {
    hlp_loading.value = false
  }
}

function hlp_open(row) {
  Object.assign(hlp_form, {title: '', content: '', category: '指南', sortOrder: 0, status: 1, ...row});
  hlp_dlg.value = true
}

async function hlp_save() {
  hlp_saving.value = true
  try {
    await request.post('/admin/content/help', hlp_form);
    hlp_dlg.value = false;
    loadHlp()
  } finally {
    hlp_saving.value = false
  }
}

async function hlp_del(id) {
  await request.delete('/admin/content/help/' + id);
  loadHlp()
}

onMounted(() => {
  loadAnn();// 加载公告列表
  loadFaq();// 加载常见问题列表
  loadHlp()// 加载帮助文档列表
})
</script>

<style scoped>
.content-card {
  border-radius: 16px;
  border: none;
}

.content-card :deep(.el-tabs__header) {
  margin-bottom: 16px;
}

.pg {
  margin-top: 16px;
  justify-content: flex-end;
}
</style>

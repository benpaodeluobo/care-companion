<template>
  <el-card shadow="hover" class="wrap">

    <div class="toolbar">
      <el-button type="primary" @click="openCreate">新增管理员</el-button>
    </div>
    <el-table :data="admins" stripe class="cc-table" v-loading="loadingAdm">
      <el-table-column prop="username" label="账号" width="140"/>
      <el-table-column prop="nickname" label="昵称" width="120"/>
      <el-table-column prop="roleNames" label="角色" min-width="100" show-overflow-tooltip/>
      <el-table-column label="权限" min-width="200">
        <template #default="{ row }">
          <template v-if="row.permissions && row.permissions.includes('*')">
            <el-tag type="danger" size="small">全部权限</el-tag>
          </template>
          <template v-else-if="row.permissions && row.permissions.length > 0">
            <el-tag v-for="code in row.permissions" :key="code" size="small" class="perm-tag">{{
                permLabel(code)
              }}
            </el-tag>
          </template>
          <template v-else>
            <el-tag type="info" size="small">无权限</el-tag>
          </template>
        </template>
      </el-table-column>
      <el-table-column prop="status" label="状态" width="88">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'danger'" size="small">{{
              row.status === 1 ? '正常' : '禁用'
            }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="创建时间" width="170">
        <template #default="{ row }">{{ formatDateTime(row.createTime) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="260" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openPerm(row)">设置权限</el-button>
          <el-button link type="warning" @click="openPwd(row)">重置密码</el-button>
          <el-button link type="danger" @click="removeAdmin(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>
    <el-pagination
        v-model:current-page="admPage"
        :total="admTotal"
        layout="total, prev, pager, next"
        class="pg"
        @current-change="loadAdmins"
    />

    <el-dialog v-model="dlgCreate" title="新增管理员" width="520px" destroy-on-close>
      <el-form label-width="88px">
        <el-form-item label="登录账号">
          <el-input v-model="createForm.username" autocomplete="off"/>
        </el-form-item>
        <el-form-item label="密码">
          <el-input v-model="createForm.password" type="password" show-password autocomplete="new-password"/>
        </el-form-item>
        <el-form-item label="昵称">
          <el-input v-model="createForm.nickname"/>
        </el-form-item>
        <el-form-item label="角色">
          <el-select v-model="createForm.roleIds" placeholder="选择角色" style="width:100%"
                     @change="onCreateRoleChange">
            <el-option v-for="r in assignableRoles" :key="r.id" :label="r.name" :value="r.id"/>
          </el-select>
        </el-form-item>
        <el-form-item v-if="!isCreateSuper" label="权限设置">
          <div class="perm-check-group">
            <el-checkbox v-model="createPermCheckAll" :indeterminate="createPermIndeterminate"
                         @change="onCreatePermCheckAll">全选
            </el-checkbox>
            <el-divider style="margin:8px 0"/>
            <el-checkbox-group v-model="createForm.permissionIds">
              <el-checkbox v-for="p in availablePermissions" :key="p.id" :label="p.name" :value="p.id"/>
            </el-checkbox-group>
          </div>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dlgCreate = false">取消</el-button>
        <el-button type="primary" :loading="savingCreate" @click="doCreate">创建</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="dlgPerm" title="设置权限" width="520px" destroy-on-close>
      <template v-if="permIsSuper">
        <el-alert title="超级管理员拥有全部权限，无需单独设置" type="info" :closable="false" show-icon/>
      </template>
      <template v-else>
        <div class="perm-check-group">
          <el-checkbox v-model="permCheckAll" :indeterminate="permIndeterminate" @change="onPermCheckAll">全选
          </el-checkbox>
          <el-divider style="margin:8px 0"/>
          <el-checkbox-group v-model="permPick">
            <el-checkbox v-for="p in availablePermissions" :key="p.id" :label="p.name" :value="p.id"/>
          </el-checkbox-group>
        </div>
      </template>
      <template #footer>
        <el-button @click="dlgPerm = false">取消</el-button>
        <el-button v-if="!permIsSuper" type="primary" :loading="savingPerm" @click="savePerm">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="dlgPwd" title="重置密码" width="400px" destroy-on-close>
      <el-form label-width="88px">
        <el-form-item label="新密码">
          <el-input v-model="pwdForm.newPassword" type="password" show-password placeholder="至少6位"/>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dlgPwd = false">取消</el-button>
        <el-button type="primary" :loading="savingPwd" @click="savePwd">保存</el-button>
      </template>
    </el-dialog>
  </el-card>
</template>

<script setup>
import {ref, reactive, computed, onMounted} from 'vue'
import request from '../api/request'
import {ElMessage} from 'element-plus'
import {formatDateTime} from '../utils/datetime'
import {confirmInBody, isMessageBoxCancel} from '../utils/dialog'

const PERM_LABEL_MAP = {
  'admin:dashboard': '数据统计',
  'admin:user': '用户管理',
  'admin:provider': '服务人员管理',
  'admin:service': '服务类型管理',
  'admin:order': '订单管理',
  'admin:review': '评价管理',
  'admin:coupon': '优惠券管理',
  'admin:finance': '财务统计',
  'admin:config': '系统配置',
  'admin:message': '消息管理',
  'admin:log': '操作日志',
  'admin:permission': '权限与管理员',
  'admin:order:write': '订单写操作',
  'admin:finance:write': '财务写操作',
  'admin:permission:write': '权限管理写操作',
  'admin:admin_manage': '管理员管理'
}

function permLabel(code) {
  return PERM_LABEL_MAP[code] || code
}

const admins = ref([])
const admPage = ref(1)
const admTotal = ref(0)
const loadingAdm = ref(false)
const savingCreate = ref(false)
const savingPwd = ref(false)
const savingPerm = ref(false)
const assignableRoles = ref([])// 管理员、超级管理员
const availablePermissions = ref([])//权限列表

const dlgCreate = ref(false)
const createForm = reactive({username: '', password: '', nickname: '', roleIds: [2], permissionIds: []})
const isCreateSuper = computed(() => createForm.roleIds === 1)
const createPermCheckAll = ref(false)
const createPermIndeterminate = computed(() => {
  const total = availablePermissions.value.length
  const checked = createForm.permissionIds.length
  return checked > 0 && checked < total
})

const dlgPerm = ref(false)
const permPick = ref([])
const permEditingId = ref(null)
const permIsSuper = ref(false)
const permCheckAll = ref(false)
const permIndeterminate = computed(() => {
  const total = availablePermissions.value.length
  const checked = permPick.value.length
  return checked > 0 && checked < total
})

const dlgPwd = ref(false)
const pwdForm = reactive({adminId: null, newPassword: ''})

//可分配列表   管理员、超级管理员
async function loadAssignableRoles() {
  assignableRoles.value = await request.get('/admin/admin-account/roles')
}

//所有权限列表
async function loadPermissions() {
  availablePermissions.value = await request.get('/admin/admin-account/permissions')
}

//管理员列表
async function loadAdmins() {
  loadingAdm.value = true
  try {
    const d = await request.get('/admin/admin-account/page', {params: {page: admPage.value, size: 14}})
    admins.value = d.records
    admTotal.value = d.total
  } finally {
    loadingAdm.value = false
  }
}

function onCreateRoleChange(val) {
  if (val === 1) {
    createForm.permissionIds = []
  }
}

function onCreatePermCheckAll(val) {
  if (val) {
    createForm.permissionIds = availablePermissions.value.map((p) => p.id)
  } else {
    createForm.permissionIds = []
  }
}

function onPermCheckAll(val) {
  if (val) {
    permPick.value = availablePermissions.value.map((p) => p.id)
  } else {
    permPick.value = []
  }
}

function openCreate() {
  Object.assign(createForm, {username: '', password: '', nickname: '', roleIds: [2], permissionIds: []})
  createPermCheckAll.value = false//全部勾选框设置为不选
  dlgCreate.value = true
}

async function doCreate() {
  savingCreate.value = true
  try {
    // 转成数组
    const roleIds = Array.isArray(createForm.roleIds) ? createForm.roleIds : [createForm.roleIds]
    await request.post('/admin/admin-account', {...createForm, roleIds})
    dlgCreate.value = false
    loadAdmins()
    ElMessage.success('已创建')
  } finally {
    savingCreate.value = false
  }
}

async function openPerm(row) {
  permEditingId.value = row.id
  // 判断是否是超级管理员
  permIsSuper.value = row.permissions && row.permissions.includes('*')
  if (permIsSuper.value) {
    permPick.value = []
    dlgPerm.value = true
    return
  }
  try {
    // 后端加载已有权限
    const ids = await request.get('/admin/admin-account/' + row.id + '/permissions')
    permPick.value = ids || []
    //判断是否“全选”了所有权限
    permCheckAll.value = availablePermissions.value.length > 0 && ids.length === availablePermissions.value.length
  } catch {
    permPick.value = []
  }
  dlgPerm.value = true
}

async function savePerm() {
  savingPerm.value = true
  try {
    await request.put('/admin/admin-account/' + permEditingId.value + '/permissions', {permissionIds: permPick.value})
    dlgPerm.value = false
    loadAdmins()
    ElMessage.success('权限已更新')
  } finally {
    savingPerm.value = false
  }
}

function openPwd(row) {
  pwdForm.adminId = row.id
  pwdForm.newPassword = ''//清空密码
  dlgPwd.value = true
}

async function savePwd() {
  savingPwd.value = true
  try {
    await request.put('/admin/admin-account/' + pwdForm.adminId + '/password', {newPassword: pwdForm.newPassword})
    dlgPwd.value = false
    ElMessage.success('密码已更新')
  } finally {
    savingPwd.value = false
  }
}

async function removeAdmin(row) {
  try {
    await confirmInBody('确定删除管理员「' + row.username + '」？', '确认', {type: 'warning'})
    await request.delete('/admin/admin-account/' + row.id)
    loadAdmins()
    ElMessage.success('已删除')
  } catch (e) {
    if (!isMessageBoxCancel(e)) throw e
  }
}

onMounted(async () => {
  // 并行加载
  await Promise.all([
    //可分配列表  管理员、超级管理员
    loadAssignableRoles(),
    //所有权限列表
    loadPermissions()
  ])
  // 管理员列表
  loadAdmins()
})
</script>

<style scoped>
.wrap {
  border-radius: 14px;
}

.hint {
  margin: 0 0 12px;
  font-size: 13px;
  color: #64748b;
  line-height: 1.5;
}

.toolbar {
  margin-bottom: 12px;
}

.pg {
  margin-top: 16px;
  justify-content: flex-end;
}

.perm-tag {
  margin: 2px 4px 2px 0;
}

.perm-check-group {
  width: 100%;
}

.perm-check-group .el-checkbox {
  margin-right: 16px;
}
</style>

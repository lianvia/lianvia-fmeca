<template>
  <div class="route-tab">
    <div class="filters">
      <el-select v-model="statusFilter" placeholder="全部状态" clearable style="width: 130px" @change="load">
        <el-option v-for="(label, key) in STATUS_TEXT" :key="key" :label="label" :value="key" />
      </el-select>
      <el-input v-model="keyword" placeholder="路线名称/编号" clearable style="width: 200px" @change="load" />
      <el-button type="primary" :icon="Plus" @click="openCreate">新建路线</el-button>
    </div>

    <el-table :data="routes" v-loading="loading" stripe>
      <el-table-column prop="docNo" label="路线编号" width="100" />
      <el-table-column prop="routeName" label="名称" min-width="180" show-overflow-tooltip />
      <el-table-column prop="area" label="区域" width="90" />
      <el-table-column prop="shiftCode" label="班次" width="70" align="center" />
      <el-table-column prop="version" label="版本" width="70" align="center" />
      <el-table-column prop="itemCount" label="检查点" width="80" align="center" />
      <el-table-column label="状态" width="90" align="center">
        <template #default="{ row }">
          <el-tag size="small" :type="statusTag(row.status)">{{ STATUS_TEXT[row.status] ?? row.status }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="360" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" size="small" @click="openEdit(row)">编排（{{ row.itemCount }}）</el-button>
          <el-button link type="success" size="small" :disabled="!editable(row)" @click="doFinish(row)">一键完成</el-button>
          <el-button link type="warning" size="small" :disabled="row.status !== 'PENDING'" @click="doReject(row)">退回</el-button>
          <el-button link type="success" size="small" :disabled="row.status !== 'PENDING'" @click="doApprove(row)">发布</el-button>
          <el-button link size="small" :disabled="row.status !== 'PUBLISHED'" @click="doRevise(row)">修订</el-button>
          <el-button link type="danger" size="small" :disabled="row.status !== 'PUBLISHED'" @click="doObsolete(row)">作废</el-button>
        </template>
      </el-table-column>
    </el-table>

    <!-- 编排抽屉 -->
    <el-drawer v-model="drawer" :title="`${current?.docNo ?? '新建'} · 路线编排`" size="860px" destroy-on-close>
      <template v-if="current">
        <div class="drawer-bar">
          <span class="muted">版本 {{ current.version }} · {{ STATUS_TEXT[current.status] }} · 共 {{ items.length }} 项</span>
          <el-button type="primary" size="small" :disabled="!editable(current)" @click="openAddItem">添加标准项</el-button>
        </div>
        <el-table :data="items" size="small" border stripe>
          <el-table-column prop="seqNo" label="顺序" width="60" align="center" />
          <el-table-column prop="stdDocNo" label="标准编号" width="120" />
          <el-table-column label="类型" width="80" align="center">
            <template #default="{ row }">{{ row.stdType === 'INSPECT' ? '点检' : '巡检' }}</template>
          </el-table-column>
          <el-table-column prop="equipmentId" label="设备" width="80" align="center" />
          <el-table-column prop="dwellNote" label="驻留说明" min-width="140" show-overflow-tooltip />
          <el-table-column label="操作" width="160" fixed="right">
            <template #default="{ row, $index }">
              <el-button link size="small" :disabled="$index === 0 || !editable(current)" @click="doMove(row, 'UP')">上移</el-button>
              <el-button link size="small" :disabled="$index === items.length - 1 || !editable(current)" @click="doMove(row, 'DOWN')">下移</el-button>
              <el-button link type="danger" size="small" :disabled="!editable(current)" @click="doRemoveItem(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
      </template>
    </el-drawer>

    <!-- 新建/编辑路线头 -->
    <el-dialog v-model="headDialog" :title="editing ? '编辑路线' : '新建路线'" width="560px" destroy-on-close>
      <el-form label-width="100px" label-position="left">
        <el-form-item label="路线名称" required><el-input v-model="headForm.routeName" /></el-form-item>
        <el-form-item label="区域"><el-input v-model="headForm.area" /></el-form-item>
        <el-form-item label="班次"><el-input v-model="headForm.shiftCode" placeholder="如 A/B/白班" /></el-form-item>
        <el-form-item label="岗位 ID"><el-input-number v-model="headForm.postId" :controls="false" style="width: 100%" /></el-form-item>
        <el-form-item label="预计时长"><el-input-number v-model="headForm.estMinutes" :controls="false" style="width: 100%" /><span class="hint">分钟</span></el-form-item>
        <el-form-item label="范围说明"><el-input v-model="headForm.scopeDesc" type="textarea" :rows="2" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="headDialog = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveHead">保存</el-button>
      </template>
    </el-dialog>

    <!-- 添加标准项 -->
    <el-dialog v-model="itemDialog" title="添加标准项" width="620px" destroy-on-close>
      <el-form label-width="100px" label-position="left">
        <el-form-item label="标准类型" required>
          <el-select v-model="itemForm.stdType" style="width: 100%">
            <el-option label="点检（INSPECT）" value="INSPECT" />
            <el-option label="巡检（PATROL）" value="PATROL" />
          </el-select>
        </el-form-item>
        <el-form-item label="设备" required>
          <el-select v-model="itemEquipmentId" filterable style="width: 100%" placeholder="选择设备后加载标准" @change="loadStdOptions">
            <el-option v-for="eq in equipments" :key="eq.id" :label="`${eq.eqNo} ${eq.eqName}`" :value="eq.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="引用标准" required>
          <el-select v-model="itemForm.stdDocNo" filterable style="width: 100%" :disabled="!itemEquipmentId">
            <el-option v-for="s in stdOptions" :key="s.docNo" :label="`${s.docNo} ${s.title}`" :value="s.docNo" />
          </el-select>
          <div class="hint">仅列出该设备下已发布的{{ itemForm.stdType === 'INSPECT' ? '点检' : '巡检' }}标准</div>
        </el-form-item>
        <el-form-item label="驻留说明"><el-input v-model="itemForm.dwellNote" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="itemDialog = false">取消</el-button>
        <el-button type="primary" :loading="saving" :disabled="!itemForm.stdDocNo" @click="saveItem">添加</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import { pageEquipment } from '@/api/md'
import { listStdDocs, type StdDoc } from '@/api/std'
import type { Equipment } from '@/api/md'
import {
  addRouteItem, approveRoute, createRoute, finishRoute, listRoutes, moveRouteItem,
  obsoleteRoute, rejectRoute, removeRouteItem, reviseRoute, routeDetail,
  updateRouteHead, type PtRoute, type PtRouteItem,
} from '@/api/route'

const STATUS_TEXT: Record<string, string> = {
  DRAFT: '草稿', PENDING: '待评审', PUBLISHED: '已发布', RETURNED: '已退回', OBSOLETE: '已作废'
}

const loading = ref(false)
const routes = ref<PtRoute[]>([])
const statusFilter = ref('')
const keyword = ref('')

const drawer = ref(false)
const current = ref<PtRoute | null>(null)
const items = ref<PtRouteItem[]>([])

const headDialog = ref(false)
const editing = ref(false)
const headForm = ref<Partial<PtRoute>>({})
const saving = ref(false)

const itemDialog = ref(false)
const itemForm = ref<Partial<PtRouteItem>>({})
const itemEquipmentId = ref<number | null>(null)
const equipments = ref<Equipment[]>([])
const stdOptions = ref<StdDoc[]>([])

function statusTag(status: string) {
  return status === 'PUBLISHED' ? 'success' : status === 'PENDING' ? 'warning' : status === 'RETURNED' ? 'danger' : status === 'OBSOLETE' ? 'info' : ''
}

function editable(route: PtRoute | null) {
  return !!route && (route.status === 'DRAFT' || route.status === 'RETURNED')
}

async function load() {
  loading.value = true
  try {
    routes.value = await listRoutes({ status: statusFilter.value || undefined, keyword: keyword.value || undefined })
  } finally {
    loading.value = false
  }
}

async function openCreate() {
  editing.value = false
  headForm.value = { routeName: '', area: '', shiftCode: '', postId: 1, estMinutes: undefined, scopeDesc: '' }
  headDialog.value = true
}

async function openEdit(route: PtRoute) {
  current.value = route
  drawer.value = true
  const data = await routeDetail(route.id)
  items.value = data.items
}

async function saveHead() {
  saving.value = true
  try {
    const saved = editing.value
      ? await updateRouteHead(current.value!.id, headForm.value)
      : await createRoute(headForm.value)
    ElMessage.success('已保存')
    headDialog.value = false
    if (!editing.value) {
      current.value = saved
      drawer.value = true
    } else {
      current.value = saved
    }
    await load()
  } catch (e: any) {
    ElMessage.error(e?.message ?? '保存失败')
  } finally {
    saving.value = false
  }
}

function openAddItem() {
  itemForm.value = { stdType: 'INSPECT', stdDocNo: '', dwellNote: '' }
  itemEquipmentId.value = null
  stdOptions.value = []
  itemDialog.value = true
}

async function loadStdOptions() {
  if (!itemEquipmentId.value) return
  stdOptions.value = await listStdDocs({ equipmentId: itemEquipmentId.value, docType: itemForm.value.stdType, status: 'PUBLISHED' })
  if (stdOptions.value.length === 0) {
    ElMessage.warning('该设备下暂无已发布的此类标准')
  }
}

async function saveItem() {
  saving.value = true
  try {
    await addRouteItem(current.value!.id, itemForm.value)
    ElMessage.success('已添加')
    itemDialog.value = false
    const data = await routeDetail(current.value!.id)
    items.value = data.items
    await load()
  } catch (e: any) {
    ElMessage.error(e?.message ?? '添加失败')
  } finally {
    saving.value = false
  }
}

async function doMove(row: PtRouteItem, direction: 'UP' | 'DOWN') {
  items.value = await moveRouteItem(current.value!.id, row.id!, direction)
  await load()
}

async function doRemoveItem(row: PtRouteItem) {
  await ElMessageBox.confirm(`确认移除 ${row.stdDocNo}？`, '删除路线项', { type: 'warning' })
  await removeRouteItem(current.value!.id, row.id!)
  const data = await routeDetail(current.value!.id)
  items.value = data.items
  await load()
}

async function doFinish(route: PtRoute) {
  try {
    await finishRoute(route.id)
    ElMessage.success('路线已完成并生效（快照已锁定）')
    await load()
    if (current.value?.id === route.id) current.value = await routeDetail(route.id).then((d) => d.route)
  } catch (e: any) {
    ElMessage.error(e?.message ?? '完成失败')
  }
}

async function doReject(route: PtRoute) {
  const { value } = await ElMessageBox.prompt('退回理由', '退回路线', { inputPattern: /\S+/, inputErrorMessage: '请填写理由' })
  await rejectRoute(route.id, value)
  ElMessage.success('已退回')
  await load()
}

async function doApprove(route: PtRoute) {
  await ElMessageBox.confirm(`确认发布 ${route.docNo}？发布后将冻结快照。`, '发布路线', { type: 'warning' })
  try {
    await approveRoute(route.id, 1)
    ElMessage.success('已发布')
    await load()
    if (current.value?.id === route.id) current.value = await routeDetail(route.id).then((d) => d.route)
  } catch (e: any) {
    ElMessage.error(e?.message ?? '发布失败')
  }
}

async function doRevise(route: PtRoute) {
  await ElMessageBox.confirm(`将基于 ${route.version} 生成新草稿版本并复制检查点。`, '发起修订', { type: 'warning' })
  await reviseRoute(route.id)
  ElMessage.success('已生成新草稿版本')
  await load()
}

async function doObsolete(route: PtRoute) {
  await ElMessageBox.confirm(`确认作废 ${route.docNo}？`, '作废路线', { type: 'warning' })
  await obsoleteRoute(route.id)
  ElMessage.success('已作废')
  await load()
}

onMounted(async () => {
  await load()
  const page = await pageEquipment({ current: 1, size: 200 })
  equipments.value = page.records
})
</script>

<style scoped>
.route-tab { display: flex; flex-direction: column; gap: 10px; }
.filters { display: flex; gap: 8px; margin-bottom: 10px; }
.drawer-bar { display: flex; align-items: center; justify-content: space-between; margin-bottom: 10px; }
.muted { color: #6b7787; font-size: 12px; }
.hint { margin-left: 8px; color: #98a1ad; font-size: 12px; }
</style>

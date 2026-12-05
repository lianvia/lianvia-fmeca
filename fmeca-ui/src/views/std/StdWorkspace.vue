<template>
  <div class="std-page">
    <header class="page-head">
      <div>
        <h2>维护标准</h2>
        <p class="sub">从已批准策略派生 → 四类正文编排 → 一键完成即生效（自动生成版本快照）；已生效版本只能修订，不能直接改。</p>
      </div>
      <div class="head-actions">
        <el-button type="primary" :icon="Plus" @click="openDerive">从策略派生标准</el-button>
        <el-button :icon="Refresh" circle @click="loadAll" />
      </div>
    </header>

    <el-tabs v-model="tab" class="std-tabs">
      <el-tab-pane label="标准文档" name="docs">
        <div class="filters">
          <el-select v-model="docTypeFilter" placeholder="全部类型" clearable style="width: 130px" @change="loadDocs">
            <el-option v-for="(label, key) in DOC_TYPE_TEXT" :key="key" :label="label" :value="key" />
          </el-select>
          <el-select v-model="statusFilter" placeholder="全部状态" clearable style="width: 130px" @change="loadDocs">
            <el-option v-for="(label, key) in STD_STATUS_TEXT" :key="key" :label="label" :value="key" />
          </el-select>
        </div>

        <el-table :data="docs" v-loading="loading" stripe size="default">
          <el-table-column prop="docNo" label="标准编号" width="110" />
          <el-table-column label="类型" width="80" align="center">
            <template #default="{ row }">
              <el-tag size="small">{{ DOC_TYPE_TEXT[row.docType] ?? row.docType }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="title" label="标题" min-width="180" show-overflow-tooltip />
          <el-table-column prop="currentVersion" label="版本" width="70" align="center" />
          <el-table-column label="状态" width="90" align="center">
            <template #default="{ row }">
              <el-tag size="small" :type="statusTag(row.status)">{{ STD_STATUS_TEXT[row.status] ?? row.status }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="equipmentId" label="设备 ID" width="90" align="center" />
          <el-table-column label="操作" width="330" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" size="small" @click="openDoc(row)">正文（{{ row.count ?? 0 }}）</el-button>
              <el-button link type="success" size="small" :disabled="!editable(row)" @click="finishDoc(row)">一键完成</el-button>
              <el-button link type="warning" size="small" :disabled="row.status !== 'PENDING'" @click="rejectDoc(row)">退回</el-button>
              <el-button link size="small" :disabled="row.status !== 'PUBLISHED'" @click="reviseDoc(row)">修订</el-button>
              <el-button link type="danger" size="small" :disabled="row.status !== 'PUBLISHED'" @click="obsoleteDoc(row)">作废</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>

      <el-tab-pane label="SOP" name="sop">        <div class="filters">
          <el-select v-model="selectedPmDocNo" placeholder="选择需 SOP 的保养标准" filterable style="width: 280px">
            <el-option v-for="pm in pmDocs" :key="pm.docNo" :label="`${pm.docNo} ${pm.title}`" :value="pm.docNo" />
          </el-select>
          <el-button type="primary" :disabled="!selectedPmDocNo" @click="createSop">生成 SOP 草稿</el-button>
        </div>
        <el-table :data="sops" v-loading="sopLoading" stripe>
          <el-table-column prop="docNo" label="SOP 编号" width="120" />
          <el-table-column prop="sopTitle" label="标题" min-width="200" />
          <el-table-column prop="pmDocNo" label="关联保养标准" width="140" />
          <el-table-column prop="version" label="版本" width="70" />
          <el-table-column label="状态" width="100">
            <template #default="{ row }">
              <el-tag size="small" :type="statusTag(row.status)">{{ STD_STATUS_TEXT[row.status] ?? row.status }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="220">
            <template #default="{ row }">
              <el-button link type="primary" size="small" @click="openSop(row)">步骤（{{ row.stepCount ?? 0 }}）</el-button>
              <el-button link type="success" size="small" :disabled="!editable(row)" @click="finishSopRow(row)">一键完成</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>

      <el-tab-pane label="巡检路线" name="route">
        <RouteTab />
      </el-tab-pane>

      <el-tab-pane label="试运行" name="loop">
        <LoopTab />
      </el-tab-pane>

      <el-tab-pane label="模板套用" name="tpl">
        <TplApplyTab />
      </el-tab-pane>
    </el-tabs>

    <!-- 正文抽屉 -->
    <el-drawer v-model="docDrawer" :title="`${currentDoc?.docNo ?? ''} · 标准正文`" size="980px" destroy-on-close>
      <div class="drawer-bar">
        <span class="muted">版本 {{ currentDoc?.currentVersion }} · {{ STD_STATUS_TEXT[currentDoc?.status ?? ''] }}</span>
        <el-button type="primary" size="small" :disabled="!currentDoc || !editable(currentDoc)" @click="newRow">新增标准项</el-button>
      </div>
      <el-table :data="items" size="small" border stripe>
        <el-table-column prop="seqNo" label="序号" width="60" align="center" />
        <el-table-column label="检查/任务项" min-width="180" show-overflow-tooltip>
          <template #default="{ row }">{{ row.itemName ?? row.taskName ?? row.lubePoint ?? '—' }}</template>
        </el-table-column>
        <el-table-column label="周期" width="120">
          <template #default="{ row }">{{ row.cycleDesc ?? row.refillCycle ?? row.triggerValue ?? '—' }}</template>
        </el-table-column>
        <el-table-column v-if="currentDoc?.docType === 'LUBE'" label="完整性" width="90" align="center">
          <template #default="{ row }">
            <el-tag size="small" :type="row.completeness === 'COMPLETE' ? 'success' : 'warning'">{{ row.completeness ?? '—' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="140" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" size="small" :disabled="!currentDoc || !editable(currentDoc)" @click="editRow(row)">编辑</el-button>
            <el-button link type="danger" size="small" :disabled="!currentDoc || !editable(currentDoc)" @click="removeRow(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-drawer>

    <!-- 正文行编辑 -->
    <el-dialog v-model="rowDialog" :title="`${currentDoc?.docType ?? ''}标准项`" width="760px" destroy-on-close>
      <el-alert v-if="prefillHint" type="info" :closable="false" show-icon class="std-prefill-hint">
        <template #title>{{ prefillHint }}</template>
      </el-alert>
      <el-form label-width="120px" label-position="left">
        <el-row :gutter="12">
          <el-col v-for="field in currentFields" :key="field.key" :span="field.span === 2 ? 24 : 12">
            <el-form-item :label="field.label" :required="field.required">
              <el-select v-if="field.type === 'select'" v-model="form[field.key]" style="width: 100%" clearable>
                <el-option v-for="opt in field.options" :key="opt.value" :label="opt.label" :value="opt.value" />
              </el-select>
              <el-input-number v-else-if="field.type === 'number'" v-model="form[field.key]" :controls="false" style="width: 100%" />
              <el-input v-else-if="field.type === 'textarea'" v-model="form[field.key]" type="textarea" :rows="2" />
              <el-input v-else v-model="form[field.key]" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <el-button @click="rowDialog = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveRow">保存</el-button>
      </template>
    </el-dialog>

    <!-- 派生标准 -->
    <el-dialog v-model="deriveDialog" title="从已批准策略派生标准" width="680px">
      <el-alert type="info" :closable="false" show-icon title="派生后为标准草稿，需补齐可执行性字段后一键完成（自动锁定版本快照）；已发布标准不受影响。" />
      <el-table :data="strategies" size="small" style="margin-top: 12px" highlight-current-row @current-change="pickStrategy">
        <el-table-column prop="stNo" label="策略" width="100" />
        <el-table-column prop="taskName" label="任务" min-width="160" />
        <el-table-column prop="taskType" label="类型" width="120" />
        <el-table-column prop="cycleValue" label="周期" width="80" />
        <el-table-column prop="cycleUnit" label="单位" width="90" />
      </el-table>
      <template #footer>
        <el-button @click="deriveDialog = false">取消</el-button>
        <el-button type="primary" :disabled="!pickedStrategy" :loading="deriving" @click="doDerive">生成草稿</el-button>
      </template>
    </el-dialog>

    <!-- SOP 步骤 -->
    <el-drawer v-model="sopDrawer" :title="`${currentSop?.docNo ?? ''} · SOP 步骤`" size="900px" destroy-on-close>
      <div class="drawer-bar">
        <span class="muted">版本 {{ currentSop?.version }} · {{ STD_STATUS_TEXT[currentSop?.status ?? ''] }}</span>
        <el-button type="primary" size="small" :disabled="!currentSop || !editable(currentSop)" @click="newSopStep">新增步骤</el-button>
      </div>
      <el-table :data="sopSteps" size="small" border stripe>
        <el-table-column prop="stepNo" label="步号" width="60" align="center" />
        <el-table-column prop="activity" label="作业活动" min-width="180" show-overflow-tooltip />
        <el-table-column prop="acceptStd" label="验收标准" min-width="160" show-overflow-tooltip />
        <el-table-column label="操作" width="140">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="editSopStep(row)">编辑</el-button>
            <el-button link type="danger" size="small" @click="removeSopStep(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-drawer>

    <el-dialog v-model="sopStepDialog" title="SOP 步骤" width="720px" destroy-on-close>
      <el-form label-width="110px" label-position="left">
        <el-form-item label="作业准备"><el-input v-model="sopStepForm.preparation" /></el-form-item>
        <el-form-item label="作业活动" required><el-input v-model="sopStepForm.activity" /></el-form-item>
        <el-form-item label="操作要点" required><el-input v-model="sopStepForm.keyPoint" /></el-form-item>
        <el-form-item label="工艺参数"><el-input v-model="sopStepForm.processParam" placeholder="含单位与允差，如 25±2 MPa" /></el-form-item>
        <el-form-item label="工具/材料"><el-input v-model="sopStepForm.tools" /></el-form-item>
        <el-form-item label="质量检查" required><el-input v-model="sopStepForm.qualityCheck" /></el-form-item>
        <el-form-item label="验收标准" required><el-input v-model="sopStepForm.acceptStd" /></el-form-item>
        <el-form-item label="异常处置" required><el-input v-model="sopStepForm.disposal" type="textarea" :rows="2" /></el-form-item>
        <el-form-item label="安全要点" required><el-input v-model="sopStepForm.safetyNote" type="textarea" :rows="2" /></el-form-item>
        <el-form-item label="记录要求" required><el-input v-model="sopStepForm.recordReq" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="sopStepDialog = false">取消</el-button>
        <el-button type="primary" :loading="sopSaving" @click="saveSopStep">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Refresh } from '@element-plus/icons-vue'
import { listStrategy, type RcmStrategy } from '@/api/rcm'
import {
  DOC_TYPE_TEXT,
  ITEM_FIELDS,
  STD_STATUS_TEXT,
  addSopStep,
  createSopFromPm,
  createStdFromStrategy,
  deleteSopStep,
  deleteStdItem,
  getSopSteps,
  listSop,
  listStdDocs,
  obsoleteStdDoc,
  rejectStdDoc,
  reviseStdDoc,
  saveStdItem,
  stdItems,
  finishSop,
  finishStdDoc,
  updateSopStep,
  type StdDoc,
  type StdItem,
  type StdSop,
  type StdSopStep
} from '@/api/std'
import { session } from '@/session'
import RouteTab from './RouteTab.vue'
import LoopTab from './LoopTab.vue'
import TplApplyTab from './TplApplyTab.vue'

const tab = ref<'docs' | 'sop' | 'route' | 'loop' | 'tpl'>('docs')
const loading = ref(false)
const docs = ref<StdDoc[]>([])
const docTypeFilter = ref('')
const statusFilter = ref('')

const docDrawer = ref(false)
const currentDoc = ref<StdDoc | null>(null)
const items = ref<StdItem[]>([])
const rowDialog = ref(false)
const form = ref<StdItem>({} as StdItem)
const saving = ref(false)

const strategies = ref<RcmStrategy[]>([])
const deriveDialog = ref(false)
const pickedStrategy = ref<RcmStrategy | null>(null)
const deriving = ref(false)

const sops = ref<StdSop[]>([])
const sopLoading = ref(false)
const selectedPmDocNo = ref('')
const sopDrawer = ref(false)
const currentSop = ref<StdSop | null>(null)
const sopSteps = ref<StdSopStep[]>([])
const sopStepDialog = ref(false)
const sopStepForm = ref<StdSopStep>({})
const editingStepNo = ref<number | null>(null)
const sopSaving = ref(false)

const pmDocs = computed(() => docs.value.filter((d) => d.docType === 'PM'))
const currentFields = computed(() => (currentDoc.value ? ITEM_FIELDS[currentDoc.value.docType] ?? [] : []))
const prefillHint = ref('')

/**
 * 新增标准项的可复用字段：只取同文档第 1 项中来自策略/RCM 的真实字段，
 * 不复制"按策略执行/按性能标准判定"等占位套话，避免制造空洞标准。
 * 四类正文的同名字段不同，按 docType 分开映射。
 */
const PREFILL_FIELDS: Record<string, string[]> = {
  INSPECT: ['measurePos', 'cycleDesc', 'postId'],
  PATROL: ['measurePoint', 'cycleDesc', 'postId'],
  LUBE: ['lubePoint', 'refillCycle', 'ownerId'],
  PM: ['triggerType', 'triggerValue', 'triggerUnit', 'postId']
}
const TRACE_FIELDS = ['stNo', 'fmNo', 'rcmNo']
const CYCLE_UNIT_CN: Record<string, string> = {
  SHIFT: '班', DAY: '天', WEEK: '周', MONTH: '月', QUARTER: '季度', YEAR: '年',
  RUN_HOUR: '运行小时', CYCLE_COUNT: '次循环', EVENT: '事件', STATE: '状态'
}

/** 把策略派生出来的 "1.00WEEK" 转成中文频次；用户手写的中文描述原样保留 */
function cycleDescText(value?: string | null): string {
  const raw = (value ?? '').trim()
  const match = raw.match(/^(\d+(?:\.\d+)?)\s*(SHIFT|DAY|WEEK|MONTH|QUARTER|YEAR|RUN_HOUR|CYCLE_COUNT|EVENT|STATE)$/)
  if (!match) return raw
  const count = Number(match[1])
  const num = Number.isInteger(count) ? String(count) : String(Number(count.toFixed(2)))
  const unit = match[2]
  const cn = CYCLE_UNIT_CN[unit]
  if (unit === 'EVENT' || unit === 'STATE') return `${cn}触发`
  if (unit === 'RUN_HOUR') return `每运行 ${num} 小时`
  if (unit === 'CYCLE_COUNT') return `每 ${num} 次循环`
  return `每${cn} ${num} 次`
}

function statusTag(status: string) {
  return status === 'PUBLISHED' ? 'success' : status === 'PENDING' ? 'warning' : status === 'RETURNED' ? 'danger' : status === 'OBSOLETE' ? 'info' : ''
}

function editable(doc: StdDoc | StdSop | null) {
  return !!doc && (doc.status === 'DRAFT' || doc.status === 'RETURNED')
}

async function loadDocs() {
  loading.value = true
  try {
    docs.value = await listStdDocs({
      docType: docTypeFilter.value || undefined,
      status: statusFilter.value || undefined,
    })
  } finally {
    loading.value = false
  }
}

async function loadSops() {
  sopLoading.value = true
  try {
    sops.value = await listSop()
  } finally {
    sopLoading.value = false
  }
}

async function loadAll() {
  await Promise.all([loadDocs(), loadSops()])
}

async function openDoc(doc: StdDoc) {
  currentDoc.value = doc
  docDrawer.value = true
  const data = await stdItems(doc.docNo)
  items.value = data.rows
  doc.count = data.rows.length
}

async function newRow() {
  if (!currentDoc.value) return
  const nextNo = items.value.length + 1
  form.value = { docNo: currentDoc.value.docNo, version: currentDoc.value.currentVersion } as StdItem
  prefillHint.value = ''
  const base = items.value[0]
  if (!base) {
    prefillHint.value = '该标准暂无现有项可参照，请手工填写全部字段'
    rowDialog.value = true
    return
  }
  const docType = currentDoc.value.docType
  for (const key of PREFILL_FIELDS[docType] ?? []) {
    const value = base[key]
    if (value === undefined || value === null || value === '') continue
    form.value[key] = key === 'cycleDesc' || key === 'refillCycle' ? cycleDescText(String(value)) : value
  }
  for (const key of TRACE_FIELDS) {
    if (base[key]) form.value[key] = base[key]
  }
  const nameKey = docType === 'PM' ? 'taskName' : 'itemName'
  if (typeof base[nameKey] === 'string' && base[nameKey].trim()) {
    form.value[nameKey] = `${base[nameKey]}（第 ${nextNo} 项）`
  }
  prefillHint.value = '已按第 1 项预填位置/周期/岗位/来源及追溯编号（检查项目为建议值）；方法、判据、处置、记录要求请手工填写'
  rowDialog.value = true
}

function editRow(row: StdItem) {
  form.value = JSON.parse(JSON.stringify(row))
  prefillHint.value = ''
  rowDialog.value = true
}

async function saveRow() {
  if (!currentDoc.value) return
  saving.value = true
  try {
    await saveStdItem(currentDoc.value.docType, form.value)
    ElMessage.success('已保存')
    rowDialog.value = false
    await openDoc(currentDoc.value)
    await loadDocs()
  } catch (e: any) {
    showValidation(e)
  } finally {
    saving.value = false
  }
}

async function removeRow(row: StdItem) {
  if (!currentDoc.value || !row.id) return
  await ElMessageBox.confirm(`确认删除第 ${row.seqNo} 项？后续序号会自动重排。`, '删除标准项', { type: 'warning' })
  await deleteStdItem(currentDoc.value.docType, row.id)
  ElMessage.success('已删除')
  await openDoc(currentDoc.value)
  await loadDocs()
}

async function finishDoc(doc: StdDoc) {
  try {
    await finishStdDoc(doc.id)
    ElMessage.success('标准已生效（版本快照已锁定）')
    await loadDocs()
  } catch (e: any) {
    showValidation(e)
  }
}

async function rejectDoc(doc: StdDoc) {
  const { value } = await ElMessageBox.prompt('退回理由', '退回标准', { inputPattern: /\S+/, inputErrorMessage: '请填写理由' })
  await rejectStdDoc(doc.id, value)
  ElMessage.success('已退回')
  await loadDocs()
}

async function reviseDoc(doc: StdDoc) {
  await ElMessageBox.confirm(`将基于 ${doc.currentVersion} 生成新草稿版本，旧版在新版发布前仍为在效版本。`, '发起修订', { type: 'warning' })
  await reviseStdDoc(doc.id)
  ElMessage.success('已生成新草稿版本')
  await loadDocs()
}

async function obsoleteDoc(doc: StdDoc) {
  await ElMessageBox.confirm(`确认作废 ${doc.docNo}？`, '作废标准', { type: 'warning' })
  await obsoleteStdDoc(doc.id)
  ElMessage.success('已作废')
  await loadDocs()
}

async function openDerive() {
  strategies.value = await listStrategy(undefined, 'APPROVED')
  if (strategies.value.length === 0) {
    ElMessage.warning('暂无已批准策略，请先在 RCM 页完成策略批准')
    return
  }
  pickedStrategy.value = null
  deriveDialog.value = true
}

function pickStrategy(row: RcmStrategy | null) {
  pickedStrategy.value = row
}

async function doDerive() {
  if (!pickedStrategy.value) return
  deriving.value = true
  try {
    const doc = await createStdFromStrategy(pickedStrategy.value.id)
    ElMessage.success(`已生成 ${doc.docNo} 草稿`)
    deriveDialog.value = false
    await loadDocs()
  } catch (e: any) {
    ElMessage.error(e?.message ?? '派生失败')
  } finally {
    deriving.value = false
  }
}

async function createSop() {
  const pm = pmDocs.value.find((d) => d.docNo === selectedPmDocNo.value)
  if (!pm) return
  const data = await stdItems(pm.docNo)
  if (!data.rows.length) {
    ElMessage.warning('该保养标准暂无正文项')
    return
  }
  try {
    const sop = await createSopFromPm(data.rows[0].id!)
    ElMessage.success(`已生成 ${sop.docNo}`)
    await loadSops()
  } catch (e: any) {
    ElMessage.error(e?.message ?? '生成 SOP 失败')
  }
}

async function openSop(sop: StdSop) {
  currentSop.value = sop
  sopDrawer.value = true
  sopSteps.value = await getSopSteps(sop.id)
  sop.stepCount = sopSteps.value.length
}

function newSopStep() {
  editingStepNo.value = null
  sopStepForm.value = { preparation: '', activity: '', keyPoint: '', processParam: '', tools: '', qualityCheck: '', acceptStd: '', disposal: '', safetyNote: '', recordReq: '' }
  sopStepDialog.value = true
}

function editSopStep(row: StdSopStep) {
  editingStepNo.value = row.stepNo ?? null
  sopStepForm.value = { ...row }
  sopStepDialog.value = true
}

async function saveSopStep() {
  if (!currentSop.value) return
  sopSaving.value = true
  try {
    if (editingStepNo.value) {
      await updateSopStep(currentSop.value.id, editingStepNo.value, sopStepForm.value)
    } else {
      await addSopStep(currentSop.value.id, sopStepForm.value)
    }
    ElMessage.success('已保存步骤')
    sopStepDialog.value = false
    await openSop(currentSop.value)
    await loadSops()
  } catch (e: any) {
    showValidation(e)
  } finally {
    sopSaving.value = false
  }
}

async function removeSopStep(row: StdSopStep) {
  if (!currentSop.value || !row.stepNo) return
  await ElMessageBox.confirm(`确认删除第 ${row.stepNo} 步？`, '删除步骤', { type: 'warning' })
  await deleteSopStep(currentSop.value.id, row.stepNo)
  await openSop(currentSop.value)
  await loadSops()
}

async function finishSopRow(row: StdSop) {
  try {
    await finishSop(row.id)
    ElMessage.success('SOP 已完成并生效')
    await loadSops()
  } catch (e: any) {
    showValidation(e)
  }
}

function showValidation(e: any) {
  if (e?.code === 'VALIDATION_FAILED' && Array.isArray(e.data)) {
    const lines = e.data.map((v: any) => `${v.code}：${v.message}`).join('\n')
    ElMessageBox.alert(lines, '校验未通过', { type: 'error' })
  } else {
    ElMessage.error(e?.message ?? '操作失败')
  }
}

watch(() => session.factoryId, () => void loadAll())
onMounted(loadAll)
</script>

<style scoped>
.std-page { display: flex; flex-direction: column; gap: 10px; }
.page-head { display: flex; align-items: flex-start; justify-content: space-between; gap: 12px; }
.page-head h2 { margin: 0; font-size: 17px; }
.sub { margin: 4px 0 0; font-size: 12px; color: #6b7787; }
.head-actions { display: flex; gap: 8px; }
.filters { display: flex; gap: 8px; margin-bottom: 10px; }
.std-tabs { background: #fff; border: 1px solid #e4e7ec; border-radius: 8px; padding: 10px 12px; }
.drawer-bar { display: flex; align-items: center; justify-content: space-between; margin-bottom: 10px; }
.muted { color: #6b7787; font-size: 12px; }
.std-prefill-hint { margin-bottom: 12px; }
.std-prefill-hint :deep(.el-alert__title) { font-size: 12px; line-height: 1.6; white-space: normal; }
</style>

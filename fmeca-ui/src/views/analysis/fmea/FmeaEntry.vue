<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import WideTable from '@/components/WideTable/WideTable.vue'
import type {
  WideCellChange,
  WideCellError,
  WideColumn,
  WidePastePayload
} from '@/components/WideTable/types'
import { session } from '@/session'
import { listComponents, pageEquipment, type Component, type Equipment } from '@/api/md'
import { createRecord, deleteRecord, listByEquipment, updateRecord } from '@/api/fm'
import type { ApiError } from '@/api/http'
import {
  DATE_FIELDS,
  EDITABLE_FIELDS,
  FMEA_COLUMNS,
  NUMBER_FIELDS,
  REQUIRED_FIELDS
} from './columns'

/**
 * 功能与 FMEA 录入页（M2-05）。
 *
 * 交互约定：
 * - 设备在页头选定（一页一台设备），部件在行内从台账选择，不允许自由文本；
 * - 选部件后自动带出功能与性能标准，用户可继续修改；
 * - 计算列只读，保存后按后端回传值刷新（RPN 立即更新）；
 * - 业务规则全部由后端校验器返回，前端只做必填等格式校验并负责标红；
 * - 删除为逻辑删除，二次确认。
 */

interface Row extends Record<string, any> {
  id: number | string
}

const REQUIRED_SET = new Set(REQUIRED_FIELDS.map((item) => item.field))

const tableRef = ref<InstanceType<typeof WideTable> | null>(null)
const rows = ref<Row[]>([])
const dirty = reactive(new Set<string | number>())
const saving = ref(false)
const loading = ref(false)
const equipmentList = ref<Equipment[]>([])
const equipmentLoading = ref(false)
const equipmentId = ref<number | null>(null)
const loadedEquipmentId = ref<number | null>(null)
const components = ref<Component[]>([])
let tmpSeq = 0

const currentEquipment = computed(
  () => equipmentList.value.find((item) => item.id === loadedEquipmentId.value) ?? null
)
const componentOptions = computed(() =>
  components.value.map((item) => ({
    label: `${item.cmpNo}${item.positionNo ? ` · ${item.positionNo}` : ''}`,
    value: item.id
  }))
)

const columns = computed<WideColumn[]>(() =>
  FMEA_COLUMNS.map((col) => {
    if (col.field === 'componentId') {
      return {
        ...col,
        options: componentOptions.value,
        // 设备/部件归属创建后不可改（后端 FM_REF_IMMUTABLE），已保存行锁定
        editable: (row: Record<string, any>) => isNew(row)
      }
    }
    if (col.field === 'equipmentId') {
      return { ...col, formatter: () => currentEquipment.value?.eqNo ?? '' }
    }
    if (REQUIRED_SET.has(col.field)) {
      return { ...col, title: `${col.title} *` }
    }
    return col
  })
)

const dirtyCount = computed(() => rows.value.filter((row) => isNew(row) || dirty.has(row.id)).length)

function isNew(row: Record<string, any>): boolean {
  return typeof row.id === 'string'
}

function rowTitle(row: Record<string, any>): string {
  return row.fmNo ? String(row.fmNo) : '新增行'
}

function isEmpty(value: unknown): boolean {
  return value === null || value === undefined || (typeof value === 'string' && value.trim() === '')
}

function notifyError(error: unknown) {
  const err = error as ApiError
  ElMessage.error(err?.message || '操作失败')
}

// ---------------------------------------------------------------- 数据加载

async function loadEquipments(keyword?: string) {
  equipmentLoading.value = true
  try {
    const page = await pageEquipment({ current: 1, size: 50, keyword: keyword?.trim() || undefined })
    const selected = currentEquipment.value
    const list = page.records
    equipmentList.value =
      selected && !list.some((item) => item.id === selected.id) ? [selected, ...list] : list
  } catch (error) {
    notifyError(error)
    equipmentList.value = currentEquipment.value ? [currentEquipment.value] : []
  } finally {
    equipmentLoading.value = false
  }
}

async function selectEquipment(equipmentIdValue: number) {
  equipmentId.value = equipmentIdValue
  loadedEquipmentId.value = equipmentIdValue
  dirty.clear()
  tableRef.value?.clearErrors()
  loading.value = true
  try {
    const [records, componentList] = await Promise.all([
      listByEquipment(equipmentIdValue),
      listComponents(equipmentIdValue)
    ])
    components.value = componentList
    rows.value = records.map((record) => ({ ...record }))
  } catch (error) {
    notifyError(error)
    rows.value = []
    components.value = []
  } finally {
    loading.value = false
  }
}

async function refresh() {
  loadedEquipmentId.value = null
  equipmentId.value = null
  rows.value = []
  components.value = []
  dirty.clear()
  await loadEquipments()
  const first = equipmentList.value[0]
  if (first) {
    await selectEquipment(first.id)
  }
}

async function onEquipmentChange(value: number) {
  if (value === loadedEquipmentId.value) {
    return
  }
  if (dirtyCount.value > 0) {
    try {
      await ElMessageBox.confirm(
        `当前有 ${dirtyCount.value} 行未保存，切换设备将丢弃这些修改，确认继续？`,
        '切换设备',
        { type: 'warning', confirmButtonText: '丢弃并切换', cancelButtonText: '留在本页' }
      )
    } catch {
      equipmentId.value = loadedEquipmentId.value
      return
    }
  }
  await selectEquipment(value)
}

watch(
  () => session.factoryId,
  () => {
    void refresh()
  }
)

onMounted(() => {
  void refresh()
  if (import.meta.env.DEV) {
    // 供自动化验收读取页面状态，生产构建不包含
    ;(window as any).__fmea = {
      getRows: () => rows.value,
      getDirtyCount: () => dirtyCount.value,
      getComponents: () => components.value
    }
  }
})

// ---------------------------------------------------------------- 行操作

function addRow() {
  if (!loadedEquipmentId.value) {
    ElMessage.warning('请先在页头选择设备')
    return
  }
  rows.value.push({
    id: `tmp-${++tmpSeq}`,
    equipmentId: loadedEquipmentId.value,
    componentId: null,
    severeConsequence: 'N',
    status: 'DRAFT',
    s: null,
    o: null,
    d: null
  } as Row)
  ElMessage.success('已新增 1 行：先选部件，功能与性能标准会自动带出')
}

function copyRow(row: Record<string, any>) {
  const index = rows.value.indexOf(row as Row)
  if (index < 0) {
    return
  }
  const copy: Row = {
    ...row,
    id: `tmp-${++tmpSeq}`,
    fmNo: undefined,
    rpn: null,
    retestRpn: null,
    riskLevel: null,
    needRcm: null,
    actionPriority: null,
    highSeverity: 0,
    reduceRate: null,
    status: 'DRAFT'
  }
  rows.value.splice(index + 1, 0, copy)
  ElMessage.success('已复制为未保存新行，保存后生成新的 FMEA 编号')
}

async function removeRow(row: Record<string, any>) {
  const creatingNew = isNew(row)
  const label = rowTitle(row)
  try {
    await ElMessageBox.confirm(
      creatingNew
        ? `${label}尚未保存，确认移除这一行？`
        : `确认删除 ${label}？删除为逻辑删除：数据仍保留在库中可追溯，不会物理删除。`,
      '删除确认',
      { type: 'warning', confirmButtonText: '确认删除', cancelButtonText: '取消' }
    )
  } catch {
    return
  }
  if (!creatingNew) {
    try {
      await deleteRecord(Number(row.id))
    } catch (error) {
      notifyError(error)
      return
    }
  }
  rows.value = rows.value.filter((item) => item !== row)
  dirty.delete(row.id)
  ElMessage.success(creatingNew ? '已移除未保存行' : `已逻辑删除 ${label}`)
}

// ---------------------------------------------------------------- 编辑与保存

function onCellChange({ row, field, value }: WideCellChange) {
  if (!isNew(row)) {
    dirty.add(row.id)
  }
  if (field === 'componentId') {
    const component = components.value.find((item) => item.id === Number(value))
    if (component) {
      if (component.functionDesc) {
        row.functionDesc = component.functionDesc
      }
      if (component.perfStd) {
        row.perfStd = component.perfStd
      }
    }
  }
}

/** 粘贴绕过行内事件，按粘贴范围把受影响行标记为待保存 */
function onPaste(payload: WidePastePayload) {
  const startIndex = rows.value.findIndex((row) => row.id === payload.startRowId)
  if (startIndex < 0) {
    return
  }
  for (let offset = 0; offset < payload.rowCount; offset += 1) {
    const row = rows.value[startIndex + offset]
    if (row && !isNew(row)) {
      dirty.add(row.id)
    }
  }
}

function toPayload(row: Row, creating: boolean): Record<string, unknown> {
  const body: Record<string, unknown> = {}
  for (const field of EDITABLE_FIELDS) {
    const value = row[field]
    if (NUMBER_FIELDS.has(field)) {
      body[field] = isEmpty(value) ? null : Number(value)
    } else if (DATE_FIELDS.has(field)) {
      body[field] = isEmpty(value) ? null : value
    } else {
      body[field] = isEmpty(value) ? null : String(value).trim()
    }
  }
  body.equipmentId = row.equipmentId
  body.componentId = row.componentId
  if (!creating) {
    body.fmNo = row.fmNo
  }
  return body
}

function validateRows(targets: Row[]): WideCellError[] {
  const errors: WideCellError[] = []
  for (const row of targets) {
    for (const required of REQUIRED_FIELDS) {
      if (isEmpty(row[required.field])) {
        errors.push({ rowId: row.id, field: required.field, msg: `${required.label}不能为空` })
      }
    }
  }
  return errors
}

async function saveAll() {
  const targets = rows.value.filter((row) => isNew(row) || dirty.has(row.id))
  if (targets.length === 0) {
    ElMessage.info('没有需要保存的修改')
    return
  }
  tableRef.value?.clearErrors()
  const localErrors = validateRows(targets)
  if (localErrors.length > 0) {
    tableRef.value?.setErrors(localErrors)
    const rowCount = new Set(localErrors.map((item) => item.rowId)).size
    ElMessage.error(`${rowCount} 行有必填项未填（共 ${localErrors.length} 处），已在单元格标红`)
    return
  }

  saving.value = true
  const backendErrors: WideCellError[] = []
  const failures: string[] = []
  let succeeded = 0
  try {
    for (const row of targets) {
      try {
        const saved = isNew(row)
          ? await createRecord(toPayload(row, true))
          : await updateRecord(Number(row.id), toPayload(row, false))
        const index = rows.value.findIndex((item) => item === row)
        if (index >= 0) {
          rows.value.splice(index, 1, { ...saved } as Row)
        }
        dirty.delete(row.id)
        succeeded += 1
      } catch (error) {
        const err = error as ApiError
        if (err.code === 'VALIDATION_FAILED' && Array.isArray(err.data)) {
          const violations = (err.data as { field?: string; message: string; action?: string }[]).filter(
            (item) => item.action !== 'AUTO_FIX'
          )
          for (const violation of violations) {
            backendErrors.push({
              rowId: row.id,
              field: violation.field ?? '',
              msg: violation.message
            })
          }
          failures.push(`${rowTitle(row)}：${violations.map((item) => item.message).join('；')}`)
        } else {
          failures.push(`${rowTitle(row)}：${err.message || '保存失败'}`)
        }
      }
    }
  } finally {
    saving.value = false
  }

  if (backendErrors.length > 0) {
    tableRef.value?.setErrors(backendErrors)
  }
  if (failures.length === 0) {
    ElMessage.success(`已保存 ${succeeded} 行，RPN / 风险等级 / 需 RCM / 优先级已按后端结果刷新`)
  } else if (succeeded > 0) {
    ElMessage.warning(`保存完成：成功 ${succeeded} 行，失败 ${failures.length} 行。${failures[0]}`)
  } else {
    ElMessage.error(failures.length === 1 ? failures[0] : `${failures[0]} 等 ${failures.length} 行失败`)
  }
}

function batchToRcm() {
  // M3 实现：按选中 FMEA 生成 RCM 决策
}
</script>

<template>
  <div class="fmea">
    <div class="fmea__head">
      <span class="fmea__label">设备</span>
      <el-select
        v-model="equipmentId"
        class="fmea__equipment"
        filterable
        remote
        :remote-method="loadEquipments"
        :loading="equipmentLoading"
        placeholder="输入设备编号/名称搜索"
        @change="onEquipmentChange"
      >
        <el-option
          v-for="item in equipmentList"
          :key="item.id"
          :label="`${item.eqNo} · ${item.eqName}`"
          :value="item.id"
        />
      </el-select>
      <span v-if="currentEquipment" class="fmea__meta">
        关键性 {{ currentEquipment.criticality || '—' }} · 投运 {{ currentEquipment.commissionDate || '—' }}
      </span>

      <div class="fmea__actions">
        <span class="fmea__meta">共 {{ rows.length }} 行 · 未保存 {{ dirtyCount }}</span>
        <el-button size="small" @click="refresh">刷新</el-button>
        <el-button size="small" @click="addRow">新增行</el-button>
        <el-tooltip content="M3 实现：按选中 FMEA 生成 RCM 决策，自动带出功能/失效模式/影响" placement="top">
          <span class="fmea__disabled-wrap">
            <el-button size="small" disabled @click="batchToRcm">批量转 RCM</el-button>
          </span>
        </el-tooltip>
        <el-button size="small" type="primary" :loading="saving" @click="saveAll">保存</el-button>
      </div>
    </div>

    <div class="fmea__table" v-loading="loading">
      <WideTable
        ref="tableRef"
        table-key="fmea"
        row-key="id"
        :columns="columns"
        :data="rows"
        show-actions
        :action-width="110"
        action-title="操作"
        empty-text="该设备暂无 FMEA 记录：点“新增行”开始录入，或先从设备/部件台账建立基础数据"
        @cell-change="onCellChange"
        @paste="onPaste"
      >
        <template #actions="{ row }">
          <el-button link type="primary" size="small" @click="copyRow(row)">复制</el-button>
          <el-button link type="danger" size="small" @click="removeRow(row)">删除</el-button>
        </template>
      </WideTable>
    </div>
  </div>
</template>

<style scoped>
.fmea {
  display: flex;
  flex-direction: column;
  height: 100%;
  min-height: 0;
  gap: 8px;
}

.fmea__head {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px 12px;
  background: #fff;
  border-radius: 4px;
  flex: none;
}

.fmea__label {
  font-size: 13px;
  color: #606266;
}

.fmea__equipment {
  width: 280px;
}

.fmea__meta {
  font-size: 12px;
  color: #909399;
}

.fmea__actions {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-left: auto;
}

.fmea__disabled-wrap {
  display: inline-flex;
}

.fmea__table {
  flex: 1;
  min-height: 0;
}
</style>

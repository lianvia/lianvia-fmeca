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
import {
  createRecord,
  deleteRecord,
  listRecords,
  listScores,
  pageRecords,
  reviseRecord,
  scoreCounts,
  finishRecord,
  updateRecord,
  type FmRecord,
  type FmScore
} from '@/api/fm'
import { activeVersion, listCriteria, type SodCriteria } from '@/api/sod'
import { createRcmFromFm, listRcm } from '@/api/rcm'
import ScorePanel from '@/components/ScorePanel/ScorePanel.vue'
import type { ApiError } from '@/api/http'
import {
  DATE_FIELDS,
  EDITABLE_FIELDS,
  FMEA_COLUMNS,
  NUMBER_FIELDS,
  REQUIRED_FIELDS,
  STATUS_LABELS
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
/** 批量转 RCM：当前勾选的 FMEA 行 */
const selectedRows = ref<Row[]>([])
const rcmBusy = ref(false)
const equipmentList = ref<Equipment[]>([])
const equipmentLoading = ref(false)
const equipmentId = ref<number | null>(null)
const loadedEquipmentId = ref<number | null>(null)
const components = ref<Component[]>([])
let tmpSeq = 0

/** 部件查询：null = 本设备全部部件；applied 记录上次真正生效的值，取消切换时回滚 */
const componentFilter = ref<number | null>(null)
const appliedComponentFilter = ref<number | null>(null)
/** 树形视图：按部件分组，父节点可展开/折叠；平铺视图保留整块粘贴能力 */
const treeMode = ref(true)
/** 分页：进入页面默认加载本设备第一页，每页 20 条 */
const pageState = reactive({ current: 1, size: 20, total: 0 })
const pageSizes = [10, 20, 50, 100]

interface TreeRow extends Row {
  __group?: boolean
  __groupLabel?: string
  children?: Row[]
}

/** 把当前页记录按部件组织成树：父节点是虚拟分组行，子节点是真实 FMEA 行（同一对象引用） */
const treeRows = computed<TreeRow[]>(() => {
  const groups = new Map<string, TreeRow>()
  for (const row of rows.value) {
    const componentId = row.componentId == null ? '' : String(row.componentId)
    const key = componentId || `new-${row.id}`
    let group = groups.get(key)
    if (!group) {
      group = {
        id: `cmp-group-${key}`,
        __group: true,
        __groupLabel: componentId ? componentLabel(Number(componentId)) : '未分配部件（新增行）',
        componentId: componentId ? Number(componentId) : null,
        children: []
      }
      groups.set(key, group)
    }
    group.children!.push(row)
  }
  return [...groups.values()].map((group) => ({
    ...group,
    __groupLabel: `${group.__groupLabel}（${group.children!.length} 条）`
  }))
})

const viewRows = computed<Record<string, any>[]>(() => (treeMode.value ? treeRows.value : rows.value))

function componentLabel(componentId: unknown): string {
  if (componentId === null || componentId === undefined || componentId === '') return ''
  const hit = components.value.find((item) => item.id === Number(componentId))
  return hit ? `${hit.cmpNo}${hit.positionNo ? ` · ${hit.positionNo}` : ''}` : String(componentId)
}

/** 评分侧栏（M2-06） */
const criteria = ref<SodCriteria[]>([])
const criteriaVersion = ref('')
const scorePanelVisible = ref(false)
const scoreKind = ref<'S' | 'O' | 'D'>('S')
const scoreField = ref('s')
const scoreRow = ref<Row | null>(null)
const scoreHistory = ref<FmScore[]>([])
const scoreHistoryLoading = ref(false)
/** 关键性=高 且评分记录不足 2 条时的提示（BR-6.2.13） */
const dualScoreHint = ref('')

const SCORE_FIELDS: Record<string, 'S' | 'O' | 'D'> = {
  s: 'S',
  o: 'O',
  d: 'D',
  retestS: 'S',
  retestO: 'O',
  retestD: 'D'
}

const currentScore = computed(() => {
  const value = scoreRow.value?.[scoreField.value]
  return value === null || value === undefined || value === '' ? null : Number(value)
})
const scoreRowLabel = computed(() => (scoreRow.value ? rowTitle(scoreRow.value) : ''))

const currentEquipment = computed(
  () => equipmentList.value.find((item) => item.id === loadedEquipmentId.value) ?? null
)
const componentOptions = computed(() =>
  components.value.map((item) => ({
    label: `${item.cmpNo}${item.positionNo ? ` · ${item.positionNo}` : ''}`,
    value: item.id
  }))
)

/**
 * D1 收敛（M3-01）：只有草稿/退回件可就地编辑；待评审、已批准、已停用行锁定，
 * 已批准记录须走「发起修订」生成新草稿（后端 APPROVED_IMMUTABLE 守卫兜底）。
 * 新增行（isNew）永远可编辑。
 */
function rowEditable(row: Record<string, any>): boolean {
  if (isNew(row)) return true
  const status = String(row.status ?? '')
  return status === 'DRAFT' || status === 'RETURNED'
}

const columns = computed<WideColumn[]>(() =>
  FMEA_COLUMNS.map((col) => {
    if (col.readonly) return col
    if (col.field === 'componentId') {
      return {
        ...col,
        options: componentOptions.value,
        formatter: (_value: unknown, row: Record<string, any>) => componentLabel(row.componentId),
        // 设备/部件归属创建后不可改（后端 FM_REF_IMMUTABLE），已保存行锁定
        editable: (row: Record<string, any>) => isNew(row)
      }
    }
    if (col.field === 'equipmentId') {
      return { ...col, formatter: () => currentEquipment.value?.eqNo ?? '' }
    }
    const patched: WideColumn = REQUIRED_SET.has(col.field)
      ? { ...col, title: `${col.title} *` }
      : col
    // 状态门禁：已批准/待评审/停用行不允许就地编辑
    return { ...patched, editable: (row: Record<string, any>) => rowEditable(row) }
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

/** 本地日期 YYYY-MM-DD，用于"措施验证日期不得晚于今天"比较 */
function todayText(): string {
  const now = new Date()
  return new Date(now.getTime() - now.getTimezoneOffset() * 60000).toISOString().slice(0, 10)
}

function notifyError(error: unknown) {
  const err = error as ApiError
  ElMessage.error(err?.message || '操作失败')
}

// ---------------------------------------------------------------- 判据侧栏（M2-06）

/** 判据库一次性加载：30 条 S/O/D + 当前启用版本号 */
async function loadCriteria() {
  try {
    const [list, version] = await Promise.all([listCriteria(), activeVersion()])
    criteria.value = list
    criteriaVersion.value = version?.version ?? ''
  } catch {
    // 判据库不可用时不阻断录入，侧栏给出空态提示
    criteria.value = []
    criteriaVersion.value = ''
  }
}

/** 点击 S/O/D（含复评列）时浮出侧栏，默认定位到对应判据页 */
function onTableCellClick({ row, field }: { row: Record<string, any>; field: string }) {
  const kind = SCORE_FIELDS[field]
  if (!kind) {
    return
  }
  // 复评前置：未填措施验证日期时不允许复评（BR-6.2.12）
  if (field.startsWith('retest') && isEmpty(row.measureVerifiedDate)) {
    ElMessage.warning('请先填写“措施验证日期”（不得晚于今天）再复评')
    return
  }
  scoreRow.value = row as Row
  scoreField.value = field
  scoreKind.value = kind
  scorePanelVisible.value = true
  void loadScoreHistory(row as Row)
}

async function loadScoreHistory(row: Row) {
  scoreHistory.value = []
  if (isNew(row)) {
    return
  }
  scoreHistoryLoading.value = true
  try {
    scoreHistory.value = await listScores(Number(row.id))
  } catch {
    scoreHistory.value = []
  } finally {
    scoreHistoryLoading.value = false
  }
}

/** 侧栏点分值：直接回填当前单元格并结束编辑，保证与手输走同一条保存路径 */
function pickScore(score: number) {
  const row = scoreRow.value
  if (!row) {
    return
  }
  row[scoreField.value] = score
  if (!isNew(row)) {
    dirty.add(row.id)
  }
  tableRef.value?.closeEdit()
}

/** 关键性=高 且设备下存在评分记录不足 2 条的 FMEA → 提示第二人独立打分 */
async function refreshDualScoring() {
  dualScoreHint.value = ''
  if (currentEquipment.value?.criticality !== 'HIGH' || loadedEquipmentId.value === null) {
    return
  }
  try {
    const counts = await scoreCounts(loadedEquipmentId.value)
    const lacking = rows.value.filter(
      (row) => !isNew(row) && (counts[String(row.id)] ?? 0) < 2
    )
    if (lacking.length > 0) {
      const sample = lacking[0].fmNo ?? '未编号行'
      dualScoreHint.value =
        `设备关键性=高：${lacking.length} 条记录评分不足 2 条（如 ${sample}），建议第二人独立打分（BR-6.2.13）`
    }
  } catch {
    // 提示查询失败不影响录入
  }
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

/** 按当前设备 + 部件筛选 + 分页加载；后端排序保持"高严重度优先 → RPN 降序" */
async function loadRows() {
  if (!loadedEquipmentId.value) {
    rows.value = []
    pageState.total = 0
    return
  }
  loading.value = true
  try {
    const result = await pageRecords({
      equipmentId: loadedEquipmentId.value,
      componentId: componentFilter.value ?? undefined,
      current: pageState.current,
      size: pageState.size
    })
    rows.value = (result.records ?? []).map((record) => ({ ...record }) as Row)
    appliedComponentFilter.value = componentFilter.value
    pageState.total = result.total ?? 0
    if (result.current) pageState.current = result.current
    if (result.size) pageState.size = result.size
    void refreshDualScoring()
  } catch (error) {
    notifyError(error)
    rows.value = []
    pageState.total = 0
  } finally {
    loading.value = false
  }
}

async function selectEquipment(equipmentIdValue: number) {
  equipmentId.value = equipmentIdValue
  loadedEquipmentId.value = equipmentIdValue
  componentFilter.value = null
  pageState.current = 1
  dirty.clear()
  tableRef.value?.clearErrors()
  tableRef.value?.clearSelection()
  selectedRows.value = []
  try {
    components.value = await listComponents(equipmentIdValue)
  } catch (error) {
    notifyError(error)
    components.value = []
  }
  await loadRows()
}

/** 分页/部件切换前统一确认未保存修改，避免静默丢数据 */
async function confirmDiscard(): Promise<boolean> {
  if (dirtyCount.value === 0) return true
  try {
    await ElMessageBox.confirm(
      `当前有 ${dirtyCount.value} 行未保存，切换后将丢弃这些修改，确认继续？`,
      '切换',
      { type: 'warning', confirmButtonText: '丢弃并切换', cancelButtonText: '留在本页' }
    )
    dirty.clear()
    tableRef.value?.clearErrors()
    tableRef.value?.clearSelection()
    selectedRows.value = []
    return true
  } catch {
    return false
  }
}

async function onPageChange(current: number) {
  if (!(await confirmDiscard())) return
  pageState.current = current
  await loadRows()
}

async function onPageSizeChange(size: number) {
  if (!(await confirmDiscard())) return
  pageState.size = size
  pageState.current = 1
  await loadRows()
}

async function onComponentChange() {
  if (!(await confirmDiscard())) {
    componentFilter.value = appliedComponentFilter.value
    return
  }
  pageState.current = 1
  await loadRows()
}

async function refresh() {
  loadedEquipmentId.value = null
  equipmentId.value = null
  rows.value = []
  components.value = []
  componentFilter.value = null
  appliedComponentFilter.value = null
  pageState.current = 1
  pageState.total = 0
  dirty.clear()
  dualScoreHint.value = ''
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
  void loadCriteria()
  void refresh()
  if (import.meta.env.DEV) {
    // 供自动化验收读取页面状态，生产构建不包含
    ;(window as any).__fmea = {
      getRows: () => rows.value,
      getDirtyCount: () => dirtyCount.value,
      getComponents: () => components.value,
      getScorePanel: () => ({
        visible: scorePanelVisible.value,
        kind: scoreKind.value,
        field: scoreField.value,
        currentScore: currentScore.value,
        history: scoreHistory.value,
        dualScoreHint: dualScoreHint.value
      })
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
  // 树形模式下子节点与 rows 共享引用；若表格内部复制了行对象，这里兜底同步回真实数据
  const index = rows.value.findIndex((item) => item.id === row.id)
  if (index >= 0 && rows.value[index] !== row) {
    Object.assign(rows.value[index], row)
  }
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
    // M2-06：打分必须有依据（≥20 字，含文件编号与日期），O 必须选取证来源
    const scored = !isEmpty(row.s) || !isEmpty(row.o) || !isEmpty(row.d)
    if (scored) {
      const basis = typeof row.scoreBasis === 'string' ? row.scoreBasis.trim() : ''
      if (basis.length === 0) {
        errors.push({
          rowId: row.id,
          field: 'scoreBasis',
          msg: '填写 S/O/D 必须填写“评分及数据依据”，并写明依据文件编号与日期'
        })
      } else if (basis.length < 20) {
        errors.push({
          rowId: row.id,
          field: 'scoreBasis',
          msg: `“评分及数据依据”不少于 20 字（当前 ${basis.length} 字），请写明依据文件编号与日期`
        })
      }
      if (!isEmpty(row.o) && isEmpty(row.oEvidence)) {
        errors.push({
          rowId: row.id,
          field: 'oEvidence',
          msg: '填写 O 分时必须选择取证来源'
        })
      }
    }
    // M2-07：复评前置（措施验证日期）与降低率合理性
    const retestAny = !isEmpty(row.retestS) || !isEmpty(row.retestO) || !isEmpty(row.retestD)
    if (retestAny) {
      const retestAll = !isEmpty(row.retestS) && !isEmpty(row.retestO) && !isEmpty(row.retestD)
      if (!retestAll) {
        errors.push({ rowId: row.id, field: 'retestS', msg: '复评 S/O/D 必须三项同时填写' })
      }
      if (isEmpty(row.measureVerifiedDate)) {
        errors.push({
          rowId: row.id,
          field: 'measureVerifiedDate',
          msg: '填复评分前必须填写“措施完成验证日期”（不得晚于今天）'
        })
      } else if (String(row.measureVerifiedDate) > todayText()) {
        errors.push({
          rowId: row.id,
          field: 'measureVerifiedDate',
          msg: '措施完成验证日期不能晚于今天'
        })
      }
      if (retestAll && !isEmpty(row.s) && !isEmpty(row.o) && !isEmpty(row.d)) {
        const rpn = Number(row.s) * Number(row.o) * Number(row.d)
        const retestRpn = Number(row.retestS) * Number(row.retestO) * Number(row.retestD)
        if (rpn > 0 && retestRpn > rpn) {
          errors.push({
            rowId: row.id,
            field: 'reduceRate',
            msg: '评分或措施有误：复评 RPN 高于初始 RPN（风险降低率为负）'
          })
        }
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
    ElMessage.error(
      `${rowCount} 行有必填项未填（共 ${localErrors.length} 处），已在单元格标红：${localErrors[0].msg}`
    )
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
          const savedRow = { ...saved } as Row
          // 必须整组替换而非原地 splice：宽表按数组快照持有行对象，
          // 原地替换后表格仍绑旧对象，再次编辑会写进脱离的旧行导致丢失
          rows.value = rows.value.map((item, i) => (i === index ? savedRow : item))
          // 侧栏正打开该行时同步刷新评分记录
          if (scoreRow.value && !isNew(scoreRow.value) && Number(scoreRow.value.id) === Number(row.id)) {
            scoreRow.value = savedRow
            void loadScoreHistory(savedRow)
          }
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
  if (succeeded > 0) {
    void refreshDualScoring()
  }
  if (failures.length === 0) {
    ElMessage.success(`已保存 ${succeeded} 行，RPN / 风险等级 / 需 RCM / 优先级已按后端结果刷新`)
  } else if (succeeded > 0) {
    ElMessage.warning(`保存完成：成功 ${succeeded} 行，失败 ${failures.length} 行。${failures[0]}`)
  } else {
    ElMessage.error(failures.length === 1 ? failures[0] : `${failures[0]} 等 ${failures.length} 行失败`)
  }
}

/**
 * 转换核心：逐条生成 RCM 决策草稿。
 * 后端 createFromFm 负责带出功能/标准、失效模式快照并做去重（RCM_ALREADY_EXISTS）；
 * 前端只跳过未保存行与已转换行，最后汇总成功/跳过/失败。
 */
async function convertRows(targets: Row[], source: 'selected' | 'auto') {
  if (rcmBusy.value) return
  const unsaved = targets.filter(isNew)
  const dirtyRows = targets.filter((row) => !isNew(row) && dirty.has(row.id))
  const ready = targets.filter((row) => !isNew(row) && !dirty.has(row.id))
  if (ready.length === 0) {
    ElMessage.warning(`${targets.length} 行均不可转换：请先保存新增行和未保存的修改`)
    return
  }

  rcmBusy.value = true
  let created = 0
  let skipped = unsaved.length + dirtyRows.length
  const failures: string[] = []
  try {
    const existing = await listRcm(equipmentId.value ?? undefined)
    const converted = new Set(existing.map((item) => Number(item.fmId)))
    for (const row of ready) {
      const id = Number(row.id)
      if (converted.has(id)) {
        skipped += 1
        continue
      }
      try {
        await createRcmFromFm(id)
        converted.add(id)
        created += 1
      } catch (error) {
        const err = error as ApiError
        if (err.code === 'RCM_ALREADY_EXISTS') {
          skipped += 1
        } else {
          failures.push(`${rowTitle(row)}：${err.message || '转换失败'}`)
        }
      }
    }
  } catch (error) {
    ElMessage.error(`查询已有 RCM 失败，未执行转换：${(error as ApiError).message || '未知错误'}`)
    return
  } finally {
    rcmBusy.value = false
  }

  if (source === 'selected') {
    tableRef.value?.clearSelection()
    selectedRows.value = []
  }
  const parts = [`已生成 ${created} 条 RCM 草稿`]
  if (skipped > 0) parts.push(`跳过 ${skipped} 条（已转换或未保存）`)
  if (failures.length > 0) parts.push(`失败 ${failures.length} 条：${failures[0]}`)
  const tail = '请到「RCM 决策」完善 7 步向导并一键完成'
  if (failures.length > 0) {
    ElMessage.warning(`${parts.join('；')}。${tail}`)
  } else {
    ElMessage.success(`${parts.join('；')}。${tail}`)
  }
}

/** 批量转 RCM：仅转换当前勾选的行 */
async function batchToRcm() {
  if (rcmBusy.value) return
  const validIds = new Set(rows.value.map((row) => row.id))
  const targets = selectedRows.value.filter((row) => !row.__group && validIds.has(row.id))
  if (targets.length === 0) {
    ElMessage.warning('请先勾选要转换的 FMEA 行（表格最左侧勾选框）')
    return
  }
  await convertRows(targets, 'selected')
}

/**
 * 自动转 RCM：把本设备所有「需RCM=是」的 FMEA 一次性转成 RCM 草稿。
 * 查询走后端 needRcm=Y 过滤，覆盖全部分页与部件；已转换行由后端去重跳过。
 */
async function autoToRcm() {
  if (rcmBusy.value) return
  if (!loadedEquipmentId.value) {
    ElMessage.warning('请先在页头选择设备')
    return
  }
  let targets: Row[] = []
  try {
    targets = (await listRecords({
      equipmentId: loadedEquipmentId.value,
      needRcm: 'Y'
    })) as Row[]
  } catch (error) {
    ElMessage.error(`查询需 RCM 记录失败：${(error as ApiError).message || '未知错误'}`)
    return
  }
  if (targets.length === 0) {
    ElMessage.info('当前设备没有「需RCM = 是」的 FMEA 记录')
    return
  }
  try {
    await ElMessageBox.confirm(
      `当前设备共有 ${targets.length} 条「需RCM = 是」的 FMEA（含所有分页与部件），确认为其生成 RCM 决策草稿？已转换的会自动跳过。`,
      '自动转 RCM',
      { type: 'warning', confirmButtonText: '开始转换', cancelButtonText: '取消' }
    )
  } catch {
    return
  }
  await convertRows(targets, 'auto')
}

// ---------------------------------------------------------------- 状态流转（M7.1）
// 草稿/退回/待评审 → 一键完成 → 已批准；已批准 → 修订回草稿。
// 历史 PENDING 数据同样可一键完成，不再走批准/退回；操作入口：行尾「状态 ▾」下拉 + 工具栏批量一键完成。

const statusBusy = ref(false)

function statusText(status?: string): string {
  return STATUS_LABELS[status ?? ''] ?? status ?? ''
}

/** 当前状态可执行的状态动作（空数组 = 无可执行动作） */
function statusActions(status: unknown): { cmd: 'finish' | 'revise'; label: string }[] {
  switch (String(status ?? '')) {
    case 'DRAFT':
    case 'RETURNED':
    case 'PENDING':
      return [{ cmd: 'finish', label: '一键完成' }]
    case 'APPROVED':
      return [{ cmd: 'revise', label: '发起修订' }]
    default:
      return []
  }
}

type StatusCmd = 'finish' | 'revise'

async function replaceRow(row: Row, updated: FmRecord) {
  const index = rows.value.findIndex((item) => item === row)
  if (index >= 0) {
    rows.value = rows.value.map((item, i) => (i === index ? ({ ...updated } as Row) : item))
  }
}

/** 单条状态流转；提交被校验拦截时把违规项标红到单元格 */
async function changeStatus(row: Row, action: StatusCmd) {
  if (isNew(row)) {
    ElMessage.warning('请先保存该行再变更状态')
    return
  }
  if (dirty.has(row.id)) {
    ElMessage.warning('该行有未保存的修改，请先保存再变更状态')
    return
  }
  statusBusy.value = true
  try {
    const updated =
      action === 'finish'
        ? await finishRecord(Number(row.id))
        : await reviseRecord(Number(row.id))
    if (action === 'revise') {
      // D1 收敛（M3-01）：revise 生成新草稿行，旧已批准行保留。
      // 新草稿追加到列表末尾并选中，避免覆盖原已批准行。
      rows.value = [...rows.value, { ...updated } as Row]
      ElMessage.success(
        `已生成修订草稿 ${updated.fmNo}（第 ${updated.rev} 版），原 ${rowTitle(row)} 保持已批准`
      )
    } else {
      await replaceRow(row, updated)
      const verb = { finish: '完成', revise: '修订' } as const
      ElMessage.success(`${rowTitle(row)} 已${verb[action]}，当前状态：${statusText(updated.status)}`)
    }
  } catch (error) {
    const err = error as ApiError
    if (err.code === 'VALIDATION_FAILED' && Array.isArray(err.data)) {
      const violations = (err.data as { field?: string; message: string; action?: string }[]).filter(
        (item) => item.action !== 'AUTO_FIX'
      )
      tableRef.value?.setErrors(
        violations.map((item) => ({ rowId: row.id, field: item.field ?? '', msg: item.message }))
      )
      ElMessage.error(
        `校验未通过：${violations[0]?.message ?? '请检查标红单元格'}${violations.length > 1 ? `（共 ${violations.length} 处）` : ''}`
      )
    } else {
      notifyError(error)
    }
  } finally {
    statusBusy.value = false
  }
}

/** 批量一键完成（M7）：所有草稿/退回的已保存行，逐条完成并汇总结果 */
async function batchSubmit() {
  const targets = rows.value.filter(
    (row) => !isNew(row) && !dirty.has(row.id) && statusActions(row.status).some((item) => item.cmd === 'finish')
  )
  if (targets.length === 0) {
    ElMessage.info('当前没有可完成的草稿或退回记录（未保存的行请先保存）')
    return
  }
  statusBusy.value = true
  const failures: string[] = []
  let succeeded = 0
  try {
    for (const row of targets) {
      try {
        const updated = await finishRecord(Number(row.id))
        await replaceRow(row, updated)
        succeeded += 1
      } catch (error) {
        const err = error as ApiError
        failures.push(
          err.code === 'VALIDATION_FAILED' && Array.isArray(err.data)
            ? `${rowTitle(row)}：${(err.data as { message: string }[]).map((item) => item.message).join('；')}`
            : `${rowTitle(row)}：${err.message || '提交失败'}`
        )
      }
    }
  } finally {
    statusBusy.value = false
  }
  if (failures.length === 0) {
    ElMessage.success(`已完成 ${succeeded} 条 FMEA（直接生效）`)
  } else if (succeeded > 0) {
    ElMessage.warning(`完成：成功 ${succeeded} 条，失败 ${failures.length} 条。${failures[0]}`)
  } else {
    ElMessage.error(failures[0] ?? '完成失败')
  }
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
      <span class="fmea__label">部件</span>
      <el-select
        v-model="componentFilter"
        class="fmea__component"
        filterable
        clearable
        placeholder="全部部件"
        @change="onComponentChange"
      >
        <el-option
          v-for="item in componentOptions"
          :key="item.value"
          :label="item.label"
          :value="item.value"
        />
      </el-select>
      <span v-if="currentEquipment" class="fmea__meta">
        关键性 {{ currentEquipment.criticality || '—' }} · 投运 {{ currentEquipment.commissionDate || '—' }}
      </span>

      <div class="fmea__actions">
        <span class="fmea__meta">共 {{ pageState.total }} 条 · 本页 {{ rows.length }} 行 · 未保存 {{ dirtyCount }}</span>
        <el-button size="small" @click="refresh">刷新</el-button>
        <el-button size="small" @click="treeMode = !treeMode">
          {{ treeMode ? '平铺视图' : '树形视图' }}
        </el-button>
        <el-button size="small" @click="addRow">新增行</el-button>
        <el-button size="small" type="success" plain :loading="statusBusy" @click="batchSubmit">
          一键完成
        </el-button>
        <el-tooltip content="把本设备所有「需RCM=是」的 FMEA 自动转成 RCM 草稿（覆盖所有分页与部件），已转换的自动跳过" placement="top">
          <el-button size="small" type="primary" plain :loading="rcmBusy" @click="autoToRcm">
            自动转 RCM
          </el-button>
        </el-tooltip>
        <el-tooltip content="勾选 FMEA 行后生成 RCM 决策草稿，自动带出功能/失效模式快照；已转换的行自动跳过" placement="top">
          <el-button size="small" type="primary" plain :loading="rcmBusy" @click="batchToRcm">
            批量转 RCM<span v-if="selectedRows.length">（{{ selectedRows.length }}）</span>
          </el-button>
        </el-tooltip>
        <el-button size="small" type="primary" :loading="saving" @click="saveAll">保存</el-button>
      </div>
    </div>

    <el-alert
      v-if="dualScoreHint"
      class="fmea__alert"
      type="warning"
      :title="dualScoreHint"
      show-icon
      closable
      @close="dualScoreHint = ''"
    />

    <div class="fmea__table" v-loading="loading">
      <WideTable
        ref="tableRef"
        table-key="fmea"
        row-key="id"
        :columns="columns"
        :data="viewRows"
        :tree="treeMode"
        show-actions
        selectable
        :action-width="110"
        action-title="操作"
        empty-text="该设备暂无 FMEA 记录：点“新增行”开始录入，或先从设备/部件台账建立基础数据"
        @selection-change="(rows: Record<string, any>[]) => (selectedRows = rows.filter((row) => !row.__group) as Row[])"
        @cell-click="onTableCellClick"
        @cell-change="onCellChange"
        @paste="onPaste"
      >
        <template #actions="{ row }">
          <div v-if="row.__group" class="fmea__group-ops">{{ row.children?.length ?? 0 }} 条</div>
          <div v-else class="fmea__ops">
            <el-dropdown
              trigger="click"
              placement="bottom-start"
              :disabled="statusActions(row.status).length === 0"
              @command="(cmd: StatusCmd) => changeStatus(row as Row, cmd)"
            >
              <span class="fmea__status" :class="`st--${String(row.status).toLowerCase()}`">
                {{ statusText(row.status) }}<template v-if="statusActions(row.status).length"> ▾</template>
              </span>
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item
                    v-for="item in statusActions(row.status)"
                    :key="item.cmd"
                    :command="item.cmd"
                  >
                    {{ item.label }}
                  </el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
            <el-button link type="primary" size="small" @click="copyRow(row)">复制</el-button>
            <el-button link type="danger" size="small" @click="removeRow(row)">删除</el-button>
          </div>
        </template>
      </WideTable>
    </div>

    <div class="fmea__pager">
      <el-pagination
        :current-page="pageState.current"
        :page-size="pageState.size"
        :page-sizes="pageSizes"
        :total="pageState.total"
        layout="total, sizes, prev, pager, next, jumper"
        background
        @current-change="onPageChange"
        @size-change="onPageSizeChange"
      />
    </div>

    <ScorePanel
      v-model:visible="scorePanelVisible"
      v-model:kind="scoreKind"
      :current-score="currentScore"
      :criteria="criteria"
      :version="criteriaVersion"
      :history="scoreHistory"
      :history-loading="scoreHistoryLoading"
      :row-label="scoreRowLabel"
      @pick="pickScore"
    />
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
  flex-wrap: wrap;
  row-gap: 6px;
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

.fmea__component {
  width: 180px;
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

.fmea__alert {
  flex: none;
}

.fmea__table {
  flex: 1;
  min-height: 0;
}

.fmea__pager {
  display: flex;
  justify-content: flex-end;
  padding: 6px 12px;
  background: #fff;
  border-radius: 4px;
  flex: none;
}

.fmea__group-ops {
  font-size: 12px;
  color: #606266;
}

/* 行尾操作列：状态标签（兼状态流转下拉触发器）+ 复制/删除 */
.fmea__ops {
  display: inline-flex;
  align-items: center;
  gap: 2px;
  white-space: nowrap;
}

.fmea__status {
  display: inline-block;
  min-width: 46px;
  margin-right: 4px;
  padding: 1px 6px;
  border-radius: 3px;
  font-size: 12px;
  cursor: pointer;
  background: #f0f2f5;
  color: #606266;
  user-select: none;
}

.fmea__status.st--draft,
.fmea__status.st--returned {
  background: #fdf6ec;
  color: #e6a23c;
}

.fmea__status.st--pending {
  background: #ecf5ff;
  color: #409eff;
}

.fmea__status.st--approved {
  background: #f0f9eb;
  color: #67c23a;
}

.fmea__status.st--disabled {
  background: #f4f4f5;
  color: #909399;
}
</style>

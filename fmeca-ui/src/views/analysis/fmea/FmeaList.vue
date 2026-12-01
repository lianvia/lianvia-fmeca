<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { useRouter } from 'vue-router'
import { exportRecords, listRecords, type FmListParams, type FmRecord } from '@/api/fm'
import { listComponents, pageEquipment, type Component, type Equipment } from '@/api/md'
import { session } from '@/session'

/**
 * FMEA 列表（M2-09）。
 *
 * - 筛选：设备 / 部件 / 风险等级 / 是否需 RCM / 状态 / 关键字；
 * - 默认"高严重度优先"（后端排序后前端按设备分组折叠）；
 * - 导出当前筛选结果为 Excel；
 * - 结果超过 200 行时分组默认收起，避免一次渲染上千行。
 */
const router = useRouter()

const loading = ref(false)
const exporting = ref(false)
const records = ref<FmRecord[]>([])
const equipments = ref<Equipment[]>([])
const components = ref<Component[]>([])
const elapsedMs = ref(0)
const expanded = ref<(string | number)[]>([])
const loadedComponentSets = new Set<number>()

const filter = reactive({
  equipmentId: null as number | null,
  componentId: null as number | null,
  riskLevel: '',
  needRcm: '',
  status: '',
  keyword: ''
})

const RISK_OPTIONS = [
  { label: '极高', value: 'EXTREME' },
  { label: '高', value: 'HIGH' },
  { label: '中', value: 'MEDIUM' },
  { label: '低', value: 'LOW' }
]
const NEED_RCM_OPTIONS = [
  { label: '是', value: 'Y' },
  { label: '否', value: 'N' }
]
const STATUS_OPTIONS = [
  { label: '草稿', value: 'DRAFT' },
  { label: '待评审', value: 'PENDING' },
  { label: '已批准', value: 'APPROVED' },
  { label: '已退回', value: 'RETURNED' },
  { label: '已停用', value: 'DISABLED' }
]
const RISK_LABELS: Record<string, string> = { EXTREME: '极高', HIGH: '高', MEDIUM: '中', LOW: '低' }
const PRIORITY_LABELS: Record<string, string> = { URGENT: '紧急', PLAN: '计划', EVAL: '评估', ROUTINE: '常规' }
const STATUS_LABELS: Record<string, string> = {
  DRAFT: '草稿',
  PENDING: '待评审',
  APPROVED: '已批准',
  RETURNED: '已退回',
  DISABLED: '已停用'
}

const equipmentMap = computed(() => {
  const map = new Map<number, Equipment>()
  equipments.value.forEach((item) => map.set(item.id, item))
  return map
})
const componentMap = computed(() => {
  const map = new Map<number, Component>()
  components.value.forEach((item) => map.set(item.id, item))
  return map
})
const equipmentOptions = computed(() =>
  equipments.value.map((item) => ({ label: `${item.eqNo} · ${item.eqName}`, value: item.id }))
)
const componentOptions = computed(() =>
  components.value
    .filter((item) => !filter.equipmentId || item.equipmentId === filter.equipmentId)
    .map((item) => ({ label: `${item.cmpNo}${item.positionNo ? ` · ${item.positionNo}` : ''}`, value: item.id }))
)

const groups = computed(() => {
  const map = new Map<number, FmRecord[]>()
  for (const record of records.value) {
    const list = map.get(record.equipmentId) ?? []
    list.push(record)
    map.set(record.equipmentId, list)
  }
  return Array.from(map.entries()).map(([equipmentId, rows]) => {
    const equipment = equipmentMap.value.get(equipmentId)
    return {
      equipmentId,
      label: equipment ? `${equipment.eqNo} · ${equipment.eqName}` : `设备 ${equipmentId}`,
      rows,
      highCount: rows.filter((item) => item.highSeverity === 1).length
    }
  })
})

const highSeverityCount = computed(() => records.value.filter((item) => item.highSeverity === 1).length)

function buildParams(): FmListParams {
  return {
    equipmentId: filter.equipmentId,
    componentId: filter.componentId,
    riskLevel: filter.riskLevel || undefined,
    needRcm: filter.needRcm || undefined,
    status: filter.status || undefined,
    keyword: filter.keyword.trim() || undefined
  }
}

function riskText(value: string | null): string {
  return value ? RISK_LABELS[value] ?? value : ''
}
function riskTagType(value: string | null): 'danger' | 'warning' | 'success' | 'info' {
  if (value === 'EXTREME' || value === 'HIGH') {
    return 'danger'
  }
  if (value === 'MEDIUM') {
    return 'warning'
  }
  if (value === 'LOW') {
    return 'success'
  }
  return 'info'
}
function needRcmText(value: string | null): string {
  return value === 'Y' ? '是' : value === 'N' ? '否' : ''
}
function priorityText(value: string | null): string {
  return value ? PRIORITY_LABELS[value] ?? value : ''
}
function statusText(value: string | null): string {
  return value ? STATUS_LABELS[value] ?? value : ''
}
function componentText(record: FmRecord): string {
  const component = componentMap.value.get(record.componentId)
  return component ? component.cmpNo : String(record.componentId)
}
function percent(value: number | null): string {
  if (value === null || value === undefined) {
    return ''
  }
  return `${(value * 100).toFixed(2).replace(/\.?0+$/, '')}%`
}

function rowClass({ row }: { row: FmRecord }): string {
  return row.highSeverity === 1 ? 'fmlist__row-high' : ''
}

async function ensureEquipments() {
  if (equipments.value.length > 0) {
    return
  }
  try {
    const page = await pageEquipment({ current: 1, size: 500 })
    equipments.value = page.records
  } catch {
    equipments.value = []
  }
}

async function loadComponentsFor(equipmentId: number) {
  if (loadedComponentSets.has(equipmentId)) {
    return
  }
  loadedComponentSets.add(equipmentId)
  try {
    const list = await listComponents(equipmentId)
    const merged = new Map(components.value.map((item) => [item.id, item]))
    list.forEach((item) => merged.set(item.id, item))
    components.value = Array.from(merged.values())
  } catch {
    // 部件名失败不阻断列表
  }
}

async function loadAll() {
  loading.value = true
  const start = performance.now()
  try {
    const list = await listRecords(buildParams())
    records.value = list
    elapsedMs.value = Math.round(performance.now() - start)
    expanded.value = list.length <= 200 ? groups.value.map((group) => group.equipmentId) : []
    await ensureEquipments()
    const equipmentIds = Array.from(new Set(list.map((item) => item.equipmentId)))
    await Promise.all(equipmentIds.map((id) => loadComponentsFor(id)))
  } catch (error) {
    ElMessage.error((error as Error)?.message || '加载失败')
    records.value = []
    elapsedMs.value = 0
  } finally {
    loading.value = false
  }
}

function resetFilter() {
  filter.equipmentId = null
  filter.componentId = null
  filter.riskLevel = ''
  filter.needRcm = ''
  filter.status = ''
  filter.keyword = ''
  void loadAll()
}

async function onEquipmentChange() {
  filter.componentId = null
  if (filter.equipmentId) {
    await loadComponentsFor(filter.equipmentId)
  }
}

async function doExport() {
  exporting.value = true
  try {
    const blob = await exportRecords(buildParams())
    const url = URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = url
    link.download = `FMEA列表-${new Date().toISOString().slice(0, 10)}.xlsx`
    document.body.appendChild(link)
    link.click()
    link.remove()
    URL.revokeObjectURL(url)
    ElMessage.success(`已导出 ${records.value.length} 行`)
  } catch (error) {
    ElMessage.error((error as Error)?.message || '导出失败')
  } finally {
    exporting.value = false
  }
}

function gotoEntry() {
  void router.push('/analysis/fmea')
}

watch(
  () => session.factoryId,
  () => {
    void loadAll()
  }
)

onMounted(() => {
  void loadAll()
})
</script>

<template>
  <div class="fmlist">
    <div class="fmlist__filters">
      <el-select
        v-model="filter.equipmentId"
        class="fmlist__filter fmlist__filter--wide"
        clearable
        filterable
        placeholder="设备"
        @change="onEquipmentChange"
      >
        <el-option v-for="item in equipmentOptions" :key="item.value" :label="item.label" :value="item.value" />
      </el-select>
      <el-select v-model="filter.componentId" class="fmlist__filter" clearable filterable placeholder="部件">
        <el-option v-for="item in componentOptions" :key="item.value" :label="item.label" :value="item.value" />
      </el-select>
      <el-select v-model="filter.riskLevel" class="fmlist__filter" clearable placeholder="风险等级">
        <el-option v-for="item in RISK_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
      </el-select>
      <el-select v-model="filter.needRcm" class="fmlist__filter fmlist__filter--narrow" clearable placeholder="需RCM">
        <el-option v-for="item in NEED_RCM_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
      </el-select>
      <el-select v-model="filter.status" class="fmlist__filter" clearable placeholder="状态">
        <el-option v-for="item in STATUS_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
      </el-select>
      <el-input
        v-model="filter.keyword"
        class="fmlist__filter fmlist__filter--wide"
        clearable
        placeholder="编号 / 失效模式 / 失效原因"
        @keyup.enter="loadAll"
      />
      <el-button type="primary" :loading="loading" @click="loadAll">查询</el-button>
      <el-button @click="resetFilter">重置</el-button>
      <el-button :loading="exporting" @click="doExport">导出 Excel</el-button>
      <el-button link type="primary" @click="gotoEntry">去录入页</el-button>
    </div>

    <div class="fmlist__summary">
      共 <b>{{ records.length }}</b> 条，其中高严重度 <b class="fmlist__high">{{ highSeverityCount }}</b> 条
      · 查询耗时 {{ elapsedMs }} ms（默认高严重度优先，再按 RPN 降序）
    </div>

    <div v-loading="loading" class="fmlist__body">
      <el-empty v-if="!loading && groups.length === 0" description="没有符合条件的 FMEA 记录" />
      <el-collapse v-else v-model="expanded" class="fmlist__groups">
        <el-collapse-item v-for="group in groups" :key="group.equipmentId" :name="group.equipmentId">
          <template #title>
            <span class="fmlist__group-title">{{ group.label }}</span>
            <span class="fmlist__group-meta">
              {{ group.rows.length }} 条<span v-if="group.highCount > 0" class="fmlist__high">
                · 高严重度 {{ group.highCount }}</span>
            </span>
          </template>
          <el-table
            v-if="expanded.includes(group.equipmentId)"
            :data="group.rows"
            size="small"
            border
            :row-class-name="rowClass"
          >
            <el-table-column prop="fmNo" label="FMEA编号" width="100" />
            <el-table-column label="部件" width="120">
              <template #default="{ row }">{{ componentText(row) }}</template>
            </el-table-column>
            <el-table-column prop="failureMode" label="失效模式" min-width="160" show-overflow-tooltip />
            <el-table-column prop="failureCause" label="失效原因" min-width="160" show-overflow-tooltip />
            <el-table-column prop="s" label="S" width="52" align="center" />
            <el-table-column prop="o" label="O" width="52" align="center" />
            <el-table-column prop="d" label="D" width="52" align="center" />
            <el-table-column prop="rpn" label="RPN" width="72" align="center" />
            <el-table-column label="风险等级" width="92" align="center">
              <template #default="{ row }">
                <el-tag v-if="row.riskLevel" :type="riskTagType(row.riskLevel)" size="small">
                  {{ riskText(row.riskLevel) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="需RCM" width="72" align="center">
              <template #default="{ row }">{{ needRcmText(row.needRcm) }}</template>
            </el-table-column>
            <el-table-column label="行动优先级" width="96" align="center">
              <template #default="{ row }">{{ priorityText(row.actionPriority) }}</template>
            </el-table-column>
            <el-table-column label="复评RPN" width="84" align="center">
              <template #default="{ row }">{{ row.retestRpn ?? '' }}</template>
            </el-table-column>
            <el-table-column label="风险降低率" width="100" align="center">
              <template #default="{ row }">{{ percent(row.reduceRate) }}</template>
            </el-table-column>
            <el-table-column label="状态" width="86" align="center">
              <template #default="{ row }">{{ statusText(row.status) }}</template>
            </el-table-column>
          </el-table>
        </el-collapse-item>
      </el-collapse>
    </div>
  </div>
</template>

<style scoped>
.fmlist {
  display: flex;
  flex-direction: column;
  height: 100%;
  min-height: 0;
  gap: 8px;
}

.fmlist__filters {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  padding: 8px 12px;
  background: #fff;
  border-radius: 4px;
  flex: none;
}

.fmlist__filter {
  width: 150px;
}

.fmlist__filter--wide {
  width: 220px;
}

.fmlist__filter--narrow {
  width: 110px;
}

.fmlist__summary {
  font-size: 12px;
  color: #606266;
  padding: 0 4px;
  flex: none;
}

.fmlist__high {
  color: #f56c6c;
}

.fmlist__body {
  flex: 1;
  min-height: 0;
  overflow: auto;
  background: #fff;
  border-radius: 4px;
  padding: 4px 12px;
}

.fmlist__group-title {
  font-weight: 600;
}

.fmlist__group-meta {
  margin-left: 12px;
  font-size: 12px;
  color: #909399;
}

:deep(.fmlist__row-high) {
  background: #fef0f0;
}
</style>

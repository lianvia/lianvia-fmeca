<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  addComponent,
  componentFmea,
  createEquipment,
  createLibItem,
  createSystem,
  deleteComponent,
  deleteLibItem,
  deleteSystem,
  listBomSystems,
  listLibItems,
  listLibPackages,
  listStations,
  listSysTemplates,
  updateLibItem,
  type BomSystemNode,
  type LibFmeaItem,
  type LibPackage,
  type SysTemplate,
  type Workshop
} from '@/api/bom'
import { deleteEquipment, pageEquipment, type Equipment } from '@/api/md'
import type { FmRecord } from '@/api/fm'
import { session } from '@/session'
import type { ApiError } from '@/api/http'

/**
 * 设备与 BOM 拆解（评审 v3.0 UI 设计 · B2）。
 *
 * 左栏设备台账，右栏 BOM 树（系统 → 元件）。
 * 主流程：新增设备 → 添加系统（内置模板自动关联元件 / 自定义）
 *       → 添加元件（元件库带出默认 FMEA+RCM / 自定义）→ 查看 / 删除（级联）。
 */

const RISK_LABELS: Record<string, string> = { EXTREME: '极高', HIGH: '高', MEDIUM: '中', LOW: '低' }

// ---------------------------------------------------------------- 左栏：设备台账
const devices = ref<Equipment[]>([])
const deviceLoading = ref(false)
const deviceKeyword = ref('')
const curDeviceId = ref<number | null>(null)
const curDevice = computed(() => devices.value.find((d) => d.id === curDeviceId.value) ?? null)

async function loadDevices() {
  deviceLoading.value = true
  try {
    const page = await pageEquipment({ current: 1, size: 100, keyword: deviceKeyword.value || undefined })
    devices.value = page.records
    if (!devices.value.some((d) => d.id === curDeviceId.value)) {
      curDeviceId.value = devices.value[0]?.id ?? null
    }
  } catch (error) {
    notifyError(error)
  } finally {
    deviceLoading.value = false
  }
}

// ---------------------------------------------------------------- 右栏：BOM 树
const tree = ref<BomSystemNode[]>([])
const treeLoading = ref(false)

async function loadTree() {
  if (curDeviceId.value === null) {
    tree.value = []
    return
  }
  treeLoading.value = true
  try {
    tree.value = await listBomSystems(curDeviceId.value)
  } catch (error) {
    notifyError(error)
  } finally {
    treeLoading.value = false
  }
}

watch(curDeviceId, loadTree)
watch(() => session.factoryId, () => {
  curDeviceId.value = null
  void loadDevices()
})

onMounted(async () => {
  await loadDevices()
  await loadTree()
  await loadLib()
})

function notifyError(error: unknown) {
  const err = error as ApiError
  ElMessage.error(err?.message || '操作失败')
}

// ---------------------------------------------------------------- 元件库 / 系统模板（一次加载）
const libPackages = ref<LibPackage[]>([])
const sysTemplates = ref<SysTemplate[]>([])

async function loadLib() {
  try {
    const [pkgs, tpls] = await Promise.all([listLibPackages(), listSysTemplates()])
    libPackages.value = pkgs
    sysTemplates.value = tpls
  } catch (error) {
    notifyError(error)
  }
}

// ---------------------------------------------------------------- 新增设备
const eqDialog = ref(false)
const eqSaving = ref(false)
const eqForm = ref({
  eqName: '',
  workshopId: null as number | null,
  functionDesc: '',
  perfStd: '',
  sourceDoc: '',
  commissionDate: '',
  criticality: 'MID'
})
const stations = ref<Workshop[]>([])

async function openEqDialog() {
  eqForm.value = {
    eqName: '',
    workshopId: null,
    functionDesc: '',
    perfStd: '',
    sourceDoc: '',
    commissionDate: '',
    criticality: 'MID'
  }
  if (stations.value.length === 0) {
    try {
      stations.value = await listStations()
    } catch (error) {
      notifyError(error)
    }
  }
  eqDialog.value = true
}

async function saveEquipment() {
  const f = eqForm.value
  if (!f.eqName.trim()) {
    ElMessage.warning('设备名称必填')
    return
  }
  if (!f.workshopId) {
    ElMessage.warning('设备必须选择所属工位')
    return
  }
  if (!f.commissionDate) {
    ElMessage.warning('投运日期必填（用于新设备 O≠1 校验）')
    return
  }
  eqSaving.value = true
  try {
    const created = await createEquipment({
      eqName: f.eqName.trim(),
      workshopId: f.workshopId,
      functionDesc: f.functionDesc.trim() || `${f.eqName.trim()}按设计功能稳定运行`,
      perfStd: f.perfStd.trim() || '待补充（新设备走查后完善）',
      sourceDoc: f.sourceDoc.trim() || '设备登记',
      commissionDate: f.commissionDate,
      criticality: f.criticality
    })
    eqDialog.value = false
    ElMessage.success(`已创建设备 ${created.eqNo}「${created.eqName}」——现在可以添加系统做 BOM 拆解`)
    curDeviceId.value = created.id
    await loadDevices()
    await loadTree()
  } catch (error) {
    notifyError(error)
  } finally {
    eqSaving.value = false
  }
}

// ---------------------------------------------------------------- 删除设备
async function removeDevice(d: Equipment) {
  try {
    await ElMessageBox.confirm(
      `确认删除设备「${d.eqName}」（${d.eqNo}）？\n若该设备已有 FMEA 分析数据，系统会拦截并提示先删除 BOM。`,
      '删除设备',
      { type: 'warning', confirmButtonText: '确认删除' }
    )
  } catch {
    return
  }
  try {
    await deleteEquipment(d.id)
    ElMessage.success(`已删除设备「${d.eqName}」`)
    if (curDeviceId.value === d.id) {
      curDeviceId.value = null
    }
    await loadDevices()
    await loadTree()
  } catch (error) {
    notifyError(error)
  }
}

// ---------------------------------------------------------------- 添加系统（支持模板多选）
const sysDialog = ref(false)
const sysSaving = ref(false)
const sysMode = ref<'tpl' | 'custom'>('tpl')
const sysTplKeys = ref<string[]>([])
const sysName = ref('')

/** 本设备 BOM 里已存在的模板 key（不允许重复添加同名系统） */
const usedSysKeys = computed(() => new Set(tree.value.map((s) => s.tplKey).filter(Boolean) as string[]))

function openSysDialog() {
  if (!curDeviceId.value) {
    ElMessage.warning('请先选择设备')
    return
  }
  sysMode.value = 'tpl'
  sysTplKeys.value = []
  sysName.value = ''
  sysDialog.value = true
}

function toggleSysTpl(key: string) {
  const i = sysTplKeys.value.indexOf(key)
  if (i >= 0) {
    sysTplKeys.value.splice(i, 1)
  } else {
    sysTplKeys.value.push(key)
  }
}

async function saveSystem() {
  if (!curDeviceId.value) return
  if (sysMode.value === 'tpl') {
    if (sysTplKeys.value.length === 0) {
      ElMessage.warning('请至少勾选一个内置系统模板（可多选）')
      return
    }
  } else if (!sysName.value.trim()) {
    ElMessage.warning('请填写自定义系统名称')
    return
  }
  sysSaving.value = true
  try {
    let sysCount = 0
    let compsCount = 0
    let fmeaTotal = 0
    if (sysMode.value === 'tpl') {
      for (const key of sysTplKeys.value) {
        const result = await createSystem({ equipmentId: curDeviceId.value, tplKey: key })
        sysCount += 1
        compsCount += result.comps.length
        fmeaTotal += result.fmeaCount
      }
      ElMessage.success(`已添加 ${sysCount} 个系统：自动关联 ${compsCount} 个内置元件，带出 ${fmeaTotal} 条 FMEA + RCM 建议`)
    } else {
      const result = await createSystem({
        equipmentId: curDeviceId.value,
        sysName: sysName.value.trim()
      })
      ElMessage.success(`已添加自定义系统「${result.system.sysName}」，可继续添加元件`)
    }
    sysDialog.value = false
    await loadTree()
    await loadDevices()
  } catch (error) {
    notifyError(error)
    await loadTree()
    await loadDevices()
  } finally {
    sysSaving.value = false
  }
}

// ---------------------------------------------------------------- 添加元件
const cmpDialog = ref(false)
const cmpSaving = ref(false)
const cmpMode = ref<'lib' | 'custom'>('lib')
const cmpSystem = ref<BomSystemNode | null>(null)
const cmpCategory = ref('')
const cmpName = ref('')
const cmpPosition = ref('')

function openCmpDialog(sys: BomSystemNode) {
  cmpSystem.value = sys
  cmpMode.value = 'lib'
  cmpCategory.value = ''
  cmpName.value = ''
  cmpPosition.value = ''
  cmpDialog.value = true
}

/** 当前系统下已被占用的元件类别（同系统不允许重复挂同类元件） */
const usedCategories = computed(
  () => new Set((cmpSystem.value?.comps ?? []).map((n) => n.libCategory || n.cmp.cmpCategory))
)

async function saveComponent() {
  const sys = cmpSystem.value
  if (!sys) return
  if (cmpMode.value === 'lib' && !cmpCategory.value) {
    ElMessage.warning('请选择内置元件')
    return
  }
  if (cmpMode.value === 'custom') {
    if (!cmpName.value.trim()) {
      ElMessage.warning('请填写自定义元件名称')
      return
    }
    if (!cmpPosition.value.trim()) {
      ElMessage.warning('请填写位号/安装位置（同设备内唯一）')
      return
    }
  }
  cmpSaving.value = true
  try {
    const created = await addComponent(sys.id, {
      category: cmpMode.value === 'lib' ? cmpCategory.value : undefined,
      cmpName: cmpMode.value === 'custom' ? cmpName.value.trim() : undefined,
      positionNo: cmpMode.value === 'custom' ? cmpPosition.value.trim() : undefined
    })
    cmpDialog.value = false
    if (cmpMode.value === 'lib') {
      ElMessage.success(`已添加「${created.cmpCategory}」（${created.cmpNo}）：已带出内置 FMEA + RCM 建议草稿`)
    } else {
      ElMessage.success(`已添加自定义元件「${created.cmpCategory}」（${created.cmpNo}）：请到 FMEA 页补充分析`)
    }
    await loadTree()
    await loadDevices()
  } catch (error) {
    notifyError(error)
  } finally {
    cmpSaving.value = false
  }
}

// ---------------------------------------------------------------- 查看 FMEA / RCM
const detailDialog = ref(false)
const detailLoading = ref(false)
const detailTitle = ref('')
const detailRecords = ref<FmRecord[]>([])

async function openDetailByCmp(cmpId: number, cmpName: string, sysName: string) {
  detailTitle.value = `${cmpName} · ${sysName}`
  detailDialog.value = true
  detailLoading.value = true
  try {
    detailRecords.value = await componentFmea(cmpId)
  } catch (error) {
    notifyError(error)
  } finally {
    detailLoading.value = false
  }
}

// ---------------------------------------------------------------- 删除（级联）
async function removeSystem(sys: BomSystemNode) {
  const cmpCount = sys.comps.length
  const fmeaCount = sys.comps.reduce((n, c) => n + c.fmeaCount, 0)
  const message =
    cmpCount > 0
      ? `系统「${sys.sysName}」下有 ${cmpCount} 个元件、关联 ${fmeaCount} 条 FMEA。\n删除将同时移除这些 FMEA 条目（软删除 + 审计日志），确认？`
      : `确认删除空系统「${sys.sysName}」？`
  try {
    await ElMessageBox.confirm(message, '删除系统', { type: 'warning', confirmButtonText: '确认删除' })
  } catch {
    return
  }
  try {
    const result = await deleteSystem(sys.id)
    ElMessage.success(`已删除系统「${sys.sysName}」（元件 ${result.components} · FMEA ${result.fmeaRecords}）`)
    await loadTree()
    await loadDevices()
  } catch (error) {
    notifyError(error)
  }
}

async function removeComp(sys: BomSystemNode, node: (typeof sys.comps)[number]) {
  const message =
    node.fmeaCount > 0
      ? `删除「${node.cmp.cmpCategory}」将同时移除其 ${node.fmeaCount} 条 FMEA 条目（软删除 + 审计日志），确认？`
      : `确认删除「${node.cmp.cmpCategory}」（${node.cmp.cmpNo}）？`
  try {
    await ElMessageBox.confirm(message, '删除元件', { type: 'warning', confirmButtonText: '确认删除' })
  } catch {
    return
  }
  try {
    const result = await deleteComponent(node.cmp.id)
    ElMessage.success(`已删除「${node.cmp.cmpCategory}」（FMEA ${result.fmeaRecords} 条同步移除）`)
    await loadTree()
    await loadDevices()
  } catch (error) {
    notifyError(error)
  }
}

// ---------------------------------------------------------------- 元件库总览（主从布局 · 按需加载）
const libDialog = ref(false)
const libLoading = ref(false)
const libSelId = ref<number | null>(null)
const libCache = ref<Map<number, LibFmeaItem[]>>(new Map())

const libSel = computed(() => libPackages.value.find((p) => p.id === libSelId.value) ?? null)
const libSelItems = computed(() => (libSelId.value === null ? [] : libCache.value.get(libSelId.value) ?? []))

function openLibDialog() {
  libDialog.value = true
  // 默认选中第一个元件并加载其明细（不再一次拉全部 18 个）
  if (libSelId.value === null && libPackages.value.length > 0) {
    selectLib(libPackages.value[0])
  }
}

function selectLib(pkg: LibPackage) {
  libSelId.value = pkg.id
  if (!libCache.value.has(pkg.id)) {
    libLoading.value = true
    listLibItems(pkg.id)
      .then((items) => {
        libCache.value.set(pkg.id, items)
      })
      .catch(notifyError)
      .finally(() => {
        libLoading.value = false
      })
  }
}

const statusLabel = (s?: string) =>
  ({ DRAFT: '草稿', CONFIRMED: '已确认', DISABLED: '停用' })[s ?? ''] ?? (s ?? '')

// ---------------------------------------------------------------- 元件库编辑（内置 FMEA / RCM 决策可维护）
// 种子脚本「存在即跳过」，编辑结果不会被服务重启覆盖；已套用到设备的草稿不受影响。

const O_EVIDENCE_LIB_OPTIONS = [
  { label: '本设备台账', value: 'LEDGER' },
  { label: '同类设备统计', value: 'PEER' },
  { label: '厂家寿命数据', value: 'VENDOR' },
  { label: '专家估计', value: 'EXPERT' }
]

const STRATEGY_LIB_OPTIONS = [
  '状态监测', '定期检查', '定期恢复', '定期更换', '隐蔽功能测试',
  '故障后维修', '设计改进', '组合策略', '待评审'
]

const libEditDialog = ref(false)
const libEditSaving = ref(false)
const libEditId = ref<number | null>(null)
const libEditForm = ref<Partial<LibFmeaItem>>({})

function openLibEdit(item?: LibFmeaItem) {
  if (!libSelId.value) {
    return
  }
  if (item) {
    libEditId.value = item.id
    libEditForm.value = { ...item }
  } else {
    libEditId.value = null
    libEditForm.value = {
      functionDesc: '',
      perfStd: '',
      functionFailure: '',
      failureMode: '',
      failureCause: '',
      localEffect: '',
      finalEffect: '',
      severeConsequence: 'N',
      prevention: '',
      detection: '',
      oEvidence: 'LEDGER',
      suggestS: 7,
      suggestO: 4,
      suggestD: 5,
      recStrategy: '定期检查',
      scoreHint: ''
    }
  }
  libEditDialog.value = true
}

function validateLibForm(): string | null {
  const f = libEditForm.value
  for (const [label, value] of [
    ['失效模式', f.failureMode],
    ['失效原因/机理', f.failureCause],
    ['功能', f.functionDesc],
    ['性能标准', f.perfStd],
    ['功能失效', f.functionFailure],
    ['局部影响', f.localEffect],
    ['最终影响', f.finalEffect]
  ] as const) {
    if (!value?.trim()) {
      return `${label}不能为空`
    }
  }
  for (const [label, value] of [['S', f.suggestS], ['O', f.suggestO], ['D', f.suggestD]] as const) {
    if (value === null || value === undefined || value < 1 || value > 10) {
      return `建议 ${label} 分必须在 1~10 之间`
    }
  }
  if (!f.oEvidence) {
    return '请选择 O取证来源'
  }
  if (!f.scoreHint?.trim() || f.scoreHint.trim().length < 20) {
    return '评分依据不少于 20 字（需含来源文件与日期）'
  }
  return null
}

async function saveLibEdit() {
  if (!libSelId.value) {
    return
  }
  const invalid = validateLibForm()
  if (invalid) {
    ElMessage.warning(invalid)
    return
  }
  libEditSaving.value = true
  try {
    const saved = libEditId.value
      ? await updateLibItem(libSelId.value, libEditId.value, libEditForm.value)
      : await createLibItem(libSelId.value, libEditForm.value)
    // 同步缓存与左侧条数角标
    const cached = libCache.value.get(libSelId.value) ?? []
    if (libEditId.value) {
      libCache.value.set(libSelId.value, cached.map((item) => (item.id === saved.id ? saved : item)))
    } else {
      libCache.value.set(libSelId.value, [...cached, saved])
      if (libSel.value) {
        libSel.value.itemFmeaCnt = (libSel.value.itemFmeaCnt ?? 0) + 1
      }
    }
    libEditDialog.value = false
    ElMessage.success(libEditId.value ? `已更新内置条目：${saved.failureMode}` : `已新增内置条目：${saved.failureMode}`)
  } catch (error) {
    notifyError(error)
  } finally {
    libEditSaving.value = false
  }
}

async function removeLibItem(item: LibFmeaItem) {
  if (!libSelId.value) {
    return
  }
  try {
    await ElMessageBox.confirm(
      `确认删除内置条目「${item.failureMode}」？已套用到设备的 FMEA 草稿不受影响。`,
      '删除内置条目',
      { type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消' }
    )
  } catch {
    return
  }
  try {
    await deleteLibItem(libSelId.value, item.id)
    libCache.value.set(
      libSelId.value,
      (libCache.value.get(libSelId.value) ?? []).filter((row) => row.id !== item.id)
    )
    if (libSel.value) {
      libSel.value.itemFmeaCnt = Math.max(0, (libSel.value.itemFmeaCnt ?? 1) - 1)
    }
    ElMessage.success(`已删除内置条目：${item.failureMode}`)
  } catch (error) {
    notifyError(error)
  }
}
</script>

<template>
  <div class="bom-page">
    <!-- 左栏：设备台账 -->
    <div class="bom-page__left">
      <div class="bom-page__left-head">
        <b>设备台账</b>
        <el-button size="small" type="primary" @click="openEqDialog">+ 新增设备</el-button>
      </div>
      <el-input
        v-model="deviceKeyword"
        size="small"
        clearable
        placeholder="搜索设备编号 / 名称"
        @change="loadDevices"
      />
      <div v-loading="deviceLoading" class="bom-page__devlist">
        <div
          v-for="d in devices"
          :key="d.id"
          class="dev-card"
          :class="{ 'dev-card--on': d.id === curDeviceId }"
          @click="curDeviceId = d.id"
        >
          <b>{{ d.eqName }}</b>
          <span class="dev-card__no">{{ d.eqNo }}</span>
          <span class="dev-card__sub">
            {{ d.criticality === 'HIGH' ? '关键设备' : d.criticality === 'MID' ? '重要设备' : '一般设备' }}
            · {{ statusLabel(d.status) }}
          </span>
          <el-button
            class="dev-card__del"
            link
            type="danger"
            size="small"
            @click.stop="removeDevice(d)"
          >删除</el-button>
        </div>
        <el-empty v-if="!deviceLoading && devices.length === 0" description="暂无设备，点上方「新增设备」开始" :image-size="60" />
      </div>
      <div class="bom-page__hint">流程：新增设备 → 添加系统（可关联内置元件）→ 自动带出 FMEA / RCM 默认结果</div>
    </div>

    <!-- 右栏：BOM 树 -->
    <div class="bom-page__right" v-loading="treeLoading">
      <template v-if="curDevice">
        <div class="bom-page__right-head">
          <div>
            <b>{{ curDevice.eqName }}</b>
            <span class="muted">{{ curDevice.eqNo }}</span>
          </div>
          <div class="bom-page__right-actions">
            <el-button size="small" @click="openLibDialog">元件库（{{ libPackages.length }}）</el-button>
            <el-button size="small" type="primary" @click="openSysDialog">+ 添加系统</el-button>
          </div>
        </div>

        <el-empty
          v-if="tree.length === 0 && !treeLoading"
          description="该设备还没有 BOM。点「+ 添加系统」：选内置系统模板会自动关联推荐元件并带出 FMEA / RCM 默认结果；也可以只建自定义系统，再逐个添加元件。"
        />

        <div v-for="sys in tree" :key="sys.id" class="sys-block">
          <div class="sys-block__head">
            <b>{{ sys.sysName }}</b>
            <el-tag size="small" :type="sys.tplKey ? 'info' : 'success'" effect="plain">
              {{ sys.tplKey ? '内置模板' : '自定义' }}
            </el-tag>
            <div class="sys-block__acts">
              <el-button size="small" @click="openCmpDialog(sys)">+ 添加元件</el-button>
              <el-button size="small" type="danger" plain @click="removeSystem(sys)">删除系统</el-button>
            </div>
          </div>
          <div v-for="node in sys.comps" :key="node.cmp.id" class="comp-row">
            <span class="comp-row__name">{{ node.cmp.cmpCategory }}</span>
            <el-tag size="small" :type="node.libCategory ? 'primary' : 'info'" effect="plain">
              {{ node.libCategory ? '内置' : '自定义' }}
            </el-tag>
            <span class="muted">{{ node.cmp.cmpNo }}</span>
            <el-tag v-if="node.fmeaCount > 0" size="small" type="success" effect="plain">
              FMEA ×{{ node.fmeaCount }}
            </el-tag>
            <span v-else class="muted">FMEA 待补充</span>
            <div class="comp-row__acts">
              <el-button link type="primary" size="small" @click="openDetailByCmp(node.cmp.id, node.cmp.cmpCategory || node.cmp.cmpNo, sys.sysName)">
                查看 FMEA / RCM
              </el-button>
              <el-button link type="danger" size="small" @click="removeComp(sys, node)">删除</el-button>
            </div>
          </div>
          <div v-if="sys.comps.length === 0" class="sys-block__empty muted">
            尚未添加元件——点上方「+ 添加元件」，从内置元件库选择即可自动带出默认 FMEA / RCM
          </div>
        </div>
      </template>
      <el-empty v-else description="左侧选择或创建设备后，这里展示 BOM 拆解树" />
    </div>

    <!-- 新增设备 -->
    <el-dialog v-model="eqDialog" title="新增设备" width="520px">
      <el-form label-width="110px">
        <el-form-item label="设备名称" required>
          <el-input v-model="eqForm.eqName" placeholder="如：贴标机 2L" />
        </el-form-item>
        <el-form-item label="所属工位" required>
          <el-select v-model="eqForm.workshopId" placeholder="选择工位" style="width: 100%">
            <el-option v-for="w in stations" :key="w.id" :label="`${w.nodeCode} · ${w.nodeName}`" :value="w.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="投运日期" required>
          <el-date-picker v-model="eqForm.commissionDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
        <el-form-item label="关键性">
          <el-select v-model="eqForm.criticality" style="width: 100%">
            <el-option label="关键设备（HIGH）" value="HIGH" />
            <el-option label="重要设备（MID）" value="MID" />
            <el-option label="一般设备（LOW）" value="LOW" />
          </el-select>
        </el-form-item>
        <el-form-item label="设备功能">
          <el-input v-model="eqForm.functionDesc" type="textarea" :rows="2" placeholder="留空按默认生成，建议按设备实际功能填写" />
        </el-form-item>
        <el-form-item label="性能标准" required>
          <el-input v-model="eqForm.perfStd" type="textarea" :rows="2" placeholder="留空按默认生成" />
        </el-form-item>
        <el-form-item label="资料来源">
          <el-input v-model="eqForm.sourceDoc" placeholder="留空按默认生成" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="eqDialog = false">取消</el-button>
        <el-button type="primary" :loading="eqSaving" @click="saveEquipment">创建</el-button>
      </template>
    </el-dialog>

    <!-- 添加系统 -->
    <el-dialog v-model="sysDialog" :title="`添加系统（${curDevice?.eqName ?? ''}）`" width="560px">
      <div class="dlg-sect">
        <el-radio-group v-model="sysMode">
          <el-radio-button value="tpl">内置系统模板</el-radio-button>
          <el-radio-button value="custom">自定义系统</el-radio-button>
        </el-radio-group>
      </div>
      <template v-if="sysMode === 'tpl'">
        <div class="muted" style="margin-bottom: 8px">可同时勾选多个系统模板，一次添加：</div>
        <div
          v-for="t in sysTemplates"
          :key="t.key"
          class="pick-opt pick-opt--multi"
          :class="{
            'pick-opt--on': sysTplKeys.includes(t.key),
            'pick-opt--used': usedSysKeys.has(t.key)
          }"
          @click="!usedSysKeys.has(t.key) && toggleSysTpl(t.key)"
        >
          <span class="pick-opt__check" />
          <div>
            <div class="pick-opt__t">{{ t.name }}</div>
            <div class="pick-opt__d">自动关联：{{ t.suggestionText }}</div>
          </div>
          <span class="pick-opt__cnt">
            {{ usedSysKeys.has(t.key) ? '该设备已存在' : '' }}
          </span>
        </div>
      </template>
      <template v-else>
        <el-input v-model="sysName" placeholder="如：液压系统 / 上下料机械手" />
      </template>
      <template #footer>
        <el-button @click="sysDialog = false">取消</el-button>
        <el-button type="primary" :loading="sysSaving" @click="saveSystem">添加系统</el-button>
      </template>
    </el-dialog>

    <!-- 添加元件 -->
    <el-dialog v-model="cmpDialog" :title="`添加元件（${cmpSystem?.sysName ?? ''}）`" width="580px">
      <div class="dlg-sect">
        <el-radio-group v-model="cmpMode">
          <el-radio-button value="lib">从元件库选择（带出默认 FMEA/RCM）</el-radio-button>
          <el-radio-button value="custom">自定义元件</el-radio-button>
        </el-radio-group>
      </div>
      <template v-if="cmpMode === 'lib'">
        <div
          v-for="p in libPackages"
          :key="p.id"
          class="pick-opt"
          :class="{ 'pick-opt--on': cmpCategory === p.eqCategory, 'pick-opt--used': usedCategories.has(p.eqCategory) }"
          @click="!usedCategories.has(p.eqCategory) && (cmpCategory = p.eqCategory)"
        >
          <span class="pick-opt__radio" />
          <div>
            <div class="pick-opt__t">{{ p.eqCategory }}</div>
            <div class="pick-opt__d">{{ p.sourceDoc }}</div>
          </div>
          <span class="pick-opt__cnt">
            {{ usedCategories.has(p.eqCategory) ? '该系统下已存在' : `FMEA ×${p.itemFmeaCnt}` }}
          </span>
        </div>
      </template>
      <template v-else>
        <el-form label-width="110px">
          <el-form-item label="元件名称" required>
            <el-input v-model="cmpName" placeholder="如：张紧轮 / 计数器" />
          </el-form-item>
          <el-form-item label="位号/位置" required>
            <el-input v-model="cmpPosition" placeholder="同设备内唯一，如：入料口" />
          </el-form-item>
        </el-form>
        <div class="muted">自定义元件不带默认数据，创建后请到 FMEA 页补充功能分析与评分。</div>
      </template>
      <template #footer>
        <el-button @click="cmpDialog = false">取消</el-button>
        <el-button type="primary" :loading="cmpSaving" @click="saveComponent">添加元件</el-button>
      </template>
    </el-dialog>

    <!-- 查看 FMEA / RCM -->
    <el-dialog v-model="detailDialog" :title="`${detailTitle} · FMEA 明细`" width="860px">
      <el-table v-loading="detailLoading" :data="detailRecords" size="small" max-height="420">
        <el-table-column prop="fmNo" label="编号" width="90" />
        <el-table-column prop="failureMode" label="失效模式" min-width="130" />
        <el-table-column prop="failureCause" label="失效原因" min-width="130" />
        <el-table-column label="S/O/D" width="80" align="center">
          <template #default="{ row }">{{ row.s ?? '-' }}/{{ row.o ?? '-' }}/{{ row.d ?? '-' }}</template>
        </el-table-column>
        <el-table-column prop="rpn" label="RPN" width="60" align="center" />
        <el-table-column label="风险" width="60" align="center">
          <template #default="{ row }">
            <el-tag v-if="row.riskLevel" size="small" :type="row.riskLevel === 'EXTREME' || row.riskLevel === 'HIGH' ? 'danger' : row.riskLevel === 'MEDIUM' ? 'warning' : 'success'" effect="plain">
              {{ RISK_LABELS[row.riskLevel] ?? row.riskLevel }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="scoreBasis" label="评分依据（内置默认，可在 FMEA 页调整）" min-width="220" show-overflow-tooltip />
        <el-table-column prop="recStrategy" label="建议策略" width="150" show-overflow-tooltip />
      </el-table>
      <div class="muted" style="margin-top: 8px">
        内置数据为元件库默认建议（判据 SOD-1.0 + 厂家手册）。现场条件不同时，请到 FMEA 页调整 S/O/D 与依据，或重新决策。
      </div>
      <template #footer>
        <el-button @click="detailDialog = false">关闭</el-button>
      </template>
    </el-dialog>

    <!-- 元件库（可维护：内置 FMEA / RCM 决策支持查看、编辑、新增、删除） -->
    <el-dialog v-model="libDialog" title="内置元件库（可直接编辑 · 套用时复制带出）" width="900px">
      <div class="lib-master">
        <div class="lib-master__list">
          <div
            v-for="p in libPackages"
            :key="p.id"
            class="lib-row"
            :class="{ 'lib-row--on': p.id === libSelId }"
            @click="selectLib(p)"
          >
            <b>{{ p.eqCategory }}</b>
            <span class="lib-row__cnt">FMEA ×{{ p.itemFmeaCnt }}</span>
          </div>
          <el-empty v-if="libPackages.length === 0" description="元件库为空（种子未灌入？）" :image-size="50" />
        </div>
        <div class="lib-master__detail" v-loading="libLoading">
          <template v-if="libSel">
            <div class="lib-block__head">
              <b>{{ libSel.eqCategory }}</b>
              <span class="muted">{{ libSel.tplNo }} · {{ libSel.sourceDoc }}</span>
            </div>
            <el-table :data="libSelItems" size="small" max-height="380">
              <el-table-column prop="failureMode" label="失效模式" min-width="120" />
              <el-table-column label="建议 S/O/D" width="90" align="center">
                <template #default="{ row }">{{ row.suggestS ?? '-' }}/{{ row.suggestO ?? '-' }}/{{ row.suggestD ?? '-' }}</template>
              </el-table-column>
              <el-table-column prop="recStrategy" label="内置 RCM 策略" min-width="100" />
              <el-table-column prop="scoreHint" label="依据摘要" min-width="200" show-overflow-tooltip />
              <el-table-column label="操作" width="96" align="center" fixed="right">
                <template #default="{ row }">
                  <el-button link type="primary" size="small" @click="openLibEdit(row)">编辑</el-button>
                  <el-button link type="danger" size="small" @click="removeLibItem(row)">删除</el-button>
                </template>
              </el-table-column>
            </el-table>
          </template>
          <el-empty v-else-if="!libLoading && libPackages.length > 0" description="左侧选择元件查看内置 FMEA / RCM" :image-size="50" />
        </div>
      </div>
      <template #footer>
        <el-button type="primary" size="small" :disabled="!libSelId" @click="openLibEdit()">+ 新增内置条目</el-button>
        <el-button size="small" @click="libDialog = false">关闭</el-button>
      </template>
    </el-dialog>

    <!-- 内置条目编辑 / 新增 -->
    <el-dialog
      v-model="libEditDialog"
      :title="(libEditId ? '编辑内置条目' : '新增内置条目') + ` · ${libSel?.eqCategory ?? ''}`"
      width="720px"
    >
      <el-form :model="libEditForm" label-width="110px" size="small">
        <el-row :gutter="12">
          <el-col :span="12"><el-form-item label="失效模式" required>
            <el-input v-model="libEditForm.failureMode" placeholder="如：轴承磨损" />
          </el-form-item></el-col>
          <el-col :span="12"><el-form-item label="失效原因/机理" required>
            <el-input v-model="libEditForm.failureCause" placeholder="如：润滑不良 / 疲劳" />
          </el-form-item></el-col>
          <el-col :span="12"><el-form-item label="功能" required>
            <el-input v-model="libEditForm.functionDesc" />
          </el-form-item></el-col>
          <el-col :span="12"><el-form-item label="性能标准" required>
            <el-input v-model="libEditForm.perfStd" />
          </el-form-item></el-col>
          <el-col :span="12"><el-form-item label="功能失效" required>
            <el-input v-model="libEditForm.functionFailure" />
          </el-form-item></el-col>
          <el-col :span="12"><el-form-item label="严重后果">
            <el-select v-model="libEditForm.severeConsequence" style="width: 100%">
              <el-option label="是" value="Y" /><el-option label="否" value="N" /><el-option label="待确认" value="TBC" />
            </el-select>
          </el-form-item></el-col>
          <el-col :span="12"><el-form-item label="局部影响" required>
            <el-input v-model="libEditForm.localEffect" />
          </el-form-item></el-col>
          <el-col :span="12"><el-form-item label="最终影响" required>
            <el-input v-model="libEditForm.finalEffect" />
          </el-form-item></el-col>
          <el-col :span="24"><el-form-item label="现有预防措施">
            <el-input v-model="libEditForm.prevention" type="textarea" :rows="2" />
          </el-form-item></el-col>
          <el-col :span="24"><el-form-item label="现有探测措施">
            <el-input v-model="libEditForm.detection" type="textarea" :rows="2" placeholder="为「无」时建议 D 不得小于 9" />
          </el-form-item></el-col>
          <el-col :span="12"><el-form-item label="O取证来源" required>
            <el-select v-model="libEditForm.oEvidence" style="width: 100%">
              <el-option v-for="o in O_EVIDENCE_LIB_OPTIONS" :key="o.value" :label="o.label" :value="o.value" />
            </el-select>
          </el-form-item></el-col>
          <el-col :span="12"><el-form-item label="建议 S/O/D" required>
            <div class="lib-sod">
              <el-input-number v-model="libEditForm.suggestS" :min="1" :max="10" controls-position="right" />
              <el-input-number v-model="libEditForm.suggestO" :min="1" :max="10" controls-position="right" />
              <el-input-number v-model="libEditForm.suggestD" :min="1" :max="10" controls-position="right" />
            </div>
          </el-form-item></el-col>
          <el-col :span="12"><el-form-item label="RCM 策略">
            <el-select v-model="libEditForm.recStrategy" style="width: 100%">
              <el-option v-for="s in STRATEGY_LIB_OPTIONS" :key="s" :label="s" :value="s" />
            </el-select>
          </el-form-item></el-col>
          <el-col :span="24"><el-form-item label="评分依据" required>
            <el-input
              v-model="libEditForm.scoreHint"
              type="textarea"
              :rows="3"
              placeholder="≥20 字，需含来源文件 + 版本/日期（如：依据 Q/WI-2026-018 V1 2026-10-08 同类设备故障统计）"
            />
            <span class="muted" style="font-size: 12px">
              当前 {{ (libEditForm.scoreHint ?? '').trim().length }} 字 · 套用到设备后仍可逐行修改
            </span>
          </el-form-item></el-col>
          <el-col :span="24"><el-form-item label="内置 RCM 决策">
            <el-input
              v-model="libEditForm.rcmDecisionJson"
              type="textarea"
              :rows="4"
              placeholder='7 步决策 JSON（键名对应 rcm_decision 字段），留空 = 套用时生成待决策草稿。示例：{"consequenceType":"OPS","safetyEnvConsequence":"N","hiddenFunction":"N","detectableSign":"Y","pfInterval":"P-F=30天","pfBasis":"依据厂家手册","stateTaskApplicable":"Y","restoreTaskApplicable":"N","replaceTaskApplicable":"VFY","finalStrategy":"STATE_MON","strategyBasis":"依据厂家手册","initCycle":"每周","cycleBasis":"依据厂家手册","verifyMetric":"覆盖率100%"}'
            />
            <span class="muted" style="font-size: 12px">
              套用元件时按此 JSON 生成 DRAFT 决策（默认值，现场须复核）· JSON 解析失败会在套用时提示
            </span>
          </el-form-item></el-col>
        </el-row>
      </el-form>
      <template #footer>
        <el-button size="small" @click="libEditDialog = false">取消</el-button>
        <el-button size="small" type="primary" :loading="libEditSaving" @click="saveLibEdit">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.bom-page {
  display: flex;
  gap: 12px;
  height: 100%;
  min-height: 0;
}

.bom-page__left {
  width: 280px;
  flex: none;
  background: #fff;
  border: 1px solid #e4e7ec;
  border-radius: 8px;
  padding: 12px;
  display: flex;
  flex-direction: column;
  min-height: 0;
}

.bom-page__left-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 8px;
}

.bom-page__left-head b {
  font-size: 14px;
  font-weight: 500;
}

.bom-page__devlist {
  flex: 1;
  overflow: auto;
  margin-top: 8px;
  min-height: 0;
}

.dev-card {
  border: 1px solid #e4e7ec;
  border-radius: 8px;
  padding: 9px 12px;
  margin-bottom: 8px;
  cursor: pointer;
}

.dev-card:hover {
  border-color: #185fa5;
}

.dev-card--on {
  border-color: #185fa5;
  background: #f0f6fd;
}

.dev-card b {
  font-size: 13px;
  font-weight: 500;
  display: block;
}

.dev-card__no {
  font-size: 12px;
  color: #5f6b7a;
}

.dev-card__sub {
  display: block;
  font-size: 11px;
  color: #8b95a5;
  margin-top: 2px;
}

.bom-page__hint {
  font-size: 11px;
  color: #8b95a5;
  margin-top: 8px;
  line-height: 1.5;
}

.bom-page__right {
  flex: 1;
  min-width: 0;
  background: #fff;
  border: 1px solid #e4e7ec;
  border-radius: 8px;
  padding: 14px 16px;
  overflow: auto;
}

.bom-page__right-head {
  display: flex;
  align-items: center;
  margin-bottom: 12px;
}

.bom-page__right-head b {
  font-size: 15px;
  font-weight: 500;
}

.bom-page__right-head .muted {
  margin-left: 8px;
}

.bom-page__right-actions {
  margin-left: auto;
}

.sys-block {
  border: 1px solid #e4e7ec;
  border-radius: 8px;
  margin-bottom: 10px;
  overflow: hidden;
}

.sys-block__head {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px 12px;
  background: #f7f8fa;
  font-size: 13px;
}

.sys-block__head b {
  font-weight: 500;
}

.sys-block__acts {
  margin-left: auto;
}

.sys-block__empty {
  padding: 10px 14px;
  font-size: 12px;
}

.comp-row {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px 12px 8px 28px;
  border-top: 1px dashed #e4e7ec;
  font-size: 12px;
}

.comp-row__name {
  font-weight: 500;
}

.comp-row__acts {
  margin-left: auto;
  opacity: 0.55;
}

.comp-row:hover .comp-row__acts {
  opacity: 1;
}

.muted {
  color: #8b95a5;
  font-size: 12px;
}

.dlg-sect {
  margin-bottom: 10px;
}

.pick-opt {
  display: flex;
  gap: 10px;
  align-items: flex-start;
  border: 1px solid #cfd4dd;
  border-radius: 8px;
  padding: 10px 13px;
  margin-bottom: 8px;
  cursor: pointer;
}

.pick-opt:hover {
  border-color: #185fa5;
}

.pick-opt--on {
  border: 2px solid #185fa5;
  padding: 9px 12px;
  background: #f7fafe;
}

.pick-opt--used {
  opacity: 0.5;
  cursor: not-allowed;
}

.pick-opt__radio {
  width: 15px;
  height: 15px;
  border-radius: 50%;
  border: 1.5px solid #cfd4dd;
  margin-top: 2px;
  flex: none;
}

.pick-opt--on .pick-opt__radio {
  border-color: #185fa5;
  box-shadow: inset 0 0 0 4px #185fa5;
}

.pick-opt__t {
  font-weight: 500;
  font-size: 13px;
}

.pick-opt__d {
  font-size: 12px;
  color: #5f6b7a;
  margin-top: 2px;
}

.pick-opt__cnt {
  margin-left: auto;
  flex: none;
  font-size: 11px;
  color: #8b95a5;
}

.lib-block {
  margin-bottom: 14px;
}

/* 设备卡删除按钮：悬停显示 */
.dev-card {
  position: relative;
}

.dev-card__del {
  position: absolute;
  right: 8px;
  top: 8px;
  opacity: 0;
  transition: opacity 0.15s;
}

.dev-card:hover .dev-card__del {
  opacity: 1;
}

/* 多选勾选框（系统模板） */
.pick-opt--multi .pick-opt__check {
  width: 15px;
  height: 15px;
  border-radius: 3px;
  border: 1.5px solid #cfd4dd;
  margin-top: 2px;
  flex: none;
  position: relative;
}

.pick-opt--multi.pick-opt--on .pick-opt__check {
  border-color: #185fa5;
  background: #185fa5;
}

.pick-opt--multi.pick-opt--on .pick-opt__check::after {
  content: '';
  position: absolute;
  left: 3.5px;
  top: 0.5px;
  width: 5px;
  height: 9px;
  border: solid #fff;
  border-width: 0 2px 2px 0;
  transform: rotate(45deg);
}

/* 元件库主从布局 */
.lib-master {
  display: flex;
  gap: 12px;
  min-height: 380px;
}

.lib-master__list {
  width: 190px;
  flex: none;
  max-height: 420px;
  overflow: auto;
  border: 1px solid #e4e7ec;
  border-radius: 8px;
  padding: 6px;
}

.lib-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 6px;
  padding: 7px 10px;
  border-radius: 6px;
  cursor: pointer;
  font-size: 12px;
}

.lib-row:hover {
  background: #f0f6fd;
}

.lib-row--on {
  background: #e8f2fc;
  color: #185fa5;
}

.lib-row b {
  font-weight: 500;
}

.lib-row__cnt {
  flex: none;
  font-size: 11px;
  color: #8b95a5;
}

.lib-master__detail {
  flex: 1;
  min-width: 0;
}

.lib-sod {
  display: inline-flex;
  gap: 6px;
  width: 100%;
}

.lib-sod .el-input-number {
  flex: 1;
  width: auto;
}

.lib-block__head {
  display: flex;
  align-items: baseline;
  gap: 10px;
  margin-bottom: 6px;
}
</style>

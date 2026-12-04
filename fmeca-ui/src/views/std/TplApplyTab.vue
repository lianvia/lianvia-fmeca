<template>
  <div class="apply-tab">
    <el-steps :active="step" align-center finish-status="success" style="margin-bottom: 16px">
      <el-step title="选设备与模板" />
      <el-step title="预览清单" />
      <el-step title="套用结果" />
    </el-steps>

    <!-- 步骤 1 -->
    <div v-if="step === 0" class="step-body">
      <el-form label-width="120px" label-position="left">
        <el-form-item label="设备" required>
          <el-select v-model="equipmentId" filterable style="width: 320px" placeholder="选择套用目标设备" @change="onEquipmentChange">
            <el-option v-for="eq in equipments" :key="eq.id" :label="`${eq.eqNo} ${eq.eqName}`" :value="eq.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="部件">
          <el-select v-model="componentId" clearable filterable style="width: 320px" placeholder="可选">
            <el-option v-for="c in components" :key="c.id" :label="`${c.cmpNo} ${c.cmpCategory ?? ''}`" :value="c.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="模板包" required>
          <el-select v-model="packageId" filterable style="width: 420px" placeholder="仅已发布模板包">
            <el-option v-for="p in packages" :key="p.id" :label="`${p.tplNo} ${p.tplName} v${p.version}`" :value="p.id" />
          </el-select>
        </el-form-item>
      </el-form>
      <div class="step-actions">
        <el-button type="primary" :disabled="!equipmentId || !packageId" :loading="loading" @click="doPreview">下一步：预览</el-button>
      </div>
    </div>

    <!-- 步骤 2 -->
    <div v-if="step === 1" class="step-body">
      <el-alert type="warning" :closable="false" show-icon
        title="套用后生成的是草稿：S/O/D 均为模板建议值，评分依据为待复核标记；提交前必须补齐取证依据与无法替换的变量。" />
      <el-row :gutter="12" style="margin-top: 12px">
        <el-col :span="6"><el-card shadow="never"><div class="metric"><b>{{ preview?.fmeaCount ?? 0 }}</b><span>FMEA 条目</span></div></el-card></el-col>
        <el-col :span="6"><el-card shadow="never"><div class="metric"><b>{{ preview?.needScoreBasisCnt ?? 0 }}</b><span>待补评分依据</span></div></el-card></el-col>
        <el-col :span="6"><el-card shadow="never"><div class="metric"><b>{{ preview?.needReplaceCnt ?? 0 }}</b><span>未替换变量</span></div></el-card></el-col>
        <el-col :span="6"><el-card shadow="never"><div class="metric"><b>{{ stdTotal }}</b><span>标准条目</span></div></el-card></el-col>
      </el-row>
      <el-table :data="unresolvedRows" size="small" border style="margin-top: 12px">
        <el-table-column prop="stdType" label="标准类型" width="100" />
        <el-table-column prop="seqNo" label="项号" width="60" align="center" />
        <el-table-column prop="itemName" label="项目" min-width="160" />
        <el-table-column prop="field" label="字段" width="120" />
        <el-table-column label="未替换变量" width="160">
          <template #default="{ row }"><el-tag type="warning" size="small" v-for="v in row.vars" :key="v">{{ varLabel(v) }}</el-tag></template>
        </el-table-column>
      </el-table>
      <div v-if="unresolvedRows.length === 0" class="muted empty">无未替换变量</div>
      <div class="step-actions">
        <el-button @click="step = 0">上一步</el-button>
        <el-button type="primary" :loading="loading" @click="doApply">确认套用</el-button>
      </div>
    </div>

    <!-- 步骤 3 -->
    <div v-if="step === 2" class="step-body">
      <el-alert type="success" :closable="false" show-icon :title="`已生成 ${result?.fmNos?.length ?? 0} 条 FMEA 草稿与 ${result?.docs?.length ?? 0} 份标准草稿，评分依据待人工补齐。`" />
      <el-descriptions :column="2" border size="small" style="margin-top: 12px">
        <el-descriptions-item label="FMEA 编号">{{ result?.fmNos?.join('、') }}</el-descriptions-item>
        <el-descriptions-item label="待补评分依据">{{ result?.needScoreBasisCnt }} 项</el-descriptions-item>
        <el-descriptions-item label="未替换变量">{{ result?.needReplaceCnt }} 项</el-descriptions-item>
        <el-descriptions-item label="留痕编号">{{ result?.applyLogId }}</el-descriptions-item>
      </el-descriptions>
      <el-table :data="result?.docs ?? []" size="small" border stripe style="margin-top: 12px">
        <el-table-column prop="docNo" label="标准编号" width="120" />
        <el-table-column prop="docType" label="类型" width="120" />
        <el-table-column prop="items" label="条目数" width="90" align="center" />
      </el-table>
      <el-table :data="result?.unresolved ?? []" size="small" border style="margin-top: 12px">
        <el-table-column prop="stdType" label="标准类型" width="100" />
        <el-table-column prop="seqNo" label="项号" width="60" align="center" />
        <el-table-column prop="itemName" label="项目" min-width="160" />
        <el-table-column prop="field" label="字段" width="120" />
        <el-table-column label="未替换变量" width="160">
          <template #default="{ row }"><el-tag type="warning" size="small" v-for="v in row.vars" :key="v">{{ varLabel(v) }}</el-tag></template>
        </el-table-column>
      </el-table>
      <div class="step-actions">
        <el-button @click="resetWizard">再次套用</el-button>
        <el-button type="primary" @click="settle('CONFIRMED')">确认接收</el-button>
        <el-button type="danger" plain @click="settle('ABANDONED')">放弃草稿</el-button>
      </div>
    </div>

    <!-- 留痕 -->
    <el-divider content-position="left">套用留痕</el-divider>
    <el-table :data="logs" size="small" stripe>
      <el-table-column prop="id" label="编号" width="70" align="center" />
      <el-table-column prop="packageId" label="模板包" width="80" align="center" />
      <el-table-column prop="equipmentId" label="设备" width="80" align="center" />
      <el-table-column prop="appliedAt" label="套用时间" width="170" />
      <el-table-column prop="needReplaceCnt" label="未替换变量" width="100" align="center" />
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag size="small" :type="row.status === 'GENERATED' ? 'warning' : row.status === 'CONFIRMED' ? 'success' : 'info'">{{ statusText(row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="编号清单" min-width="240" show-overflow-tooltip>
        <template #default="{ row }">{{ generatedNos(row.generatedJson) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="150">
        <template #default="{ row }">
          <el-button link type="success" size="small" :disabled="row.status !== 'GENERATED'" @click="settleLog(row.id, 'CONFIRMED')">确认</el-button>
          <el-button link type="danger" size="small" :disabled="row.status !== 'GENERATED'" @click="settleLog(row.id, 'ABANDONED')">放弃</el-button>
        </template>
      </el-table-column>
    </el-table>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { pageEquipment, listComponents } from '@/api/md'
import type { Equipment, Component as MdComponent } from '@/api/md'
import { applyLogs, applyTpl, listPackages, previewApply, settleApplyLog, type TplApplyLog, type TplApplyResult, type TplPreview } from '@/api/tpl'

const step = ref(0)
const loading = ref(false)
const equipments = ref<Equipment[]>([])
const components = ref<MdComponent[]>([])
const packages = ref<Awaited<ReturnType<typeof listPackages>>>([])
const equipmentId = ref<number | null>(null)
const componentId = ref<number | null>(null)
const packageId = ref<number | null>(null)

const preview = ref<TplPreview | null>(null)
const result = ref<TplApplyResult | null>(null)
const logs = ref<TplApplyLog[]>([])

const stdTotal = computed(() => Object.values(preview.value?.stdByType ?? {}).reduce((a, b) => a + b, 0))
const unresolvedRows = computed(() => preview.value?.unresolved ?? [])

function varLabel(v: string) {
  return '{{' + v + '}}'
}

function statusText(status: string) {
  return status === 'GENERATED' ? '待确认' : status === 'CONFIRMED' ? '已确认' : status === 'ABANDONED' ? '已放弃' : status
}

function generatedNos(json: string | null) {
  if (!json) return '—'
  try {
    const o = JSON.parse(json)
    return [...(o.fmNos ?? []), ...(o.docs ?? []).map((d: any) => d.docNo)].join('、')
  } catch { return json }
}

function body() {
  return { packageId: packageId.value!, equipmentId: equipmentId.value!, componentId: componentId.value ?? undefined }
}

async function onEquipmentChange() {
  componentId.value = null
  components.value = equipmentId.value ? await listComponents(equipmentId.value) : []
}

async function doPreview() {
  loading.value = true
  try {
    preview.value = await previewApply(body())
    step.value = 1
  } catch (e: any) {
    ElMessage.error(e?.message ?? '预览失败')
  } finally {
    loading.value = false
  }
}

async function doApply() {
  loading.value = true
  try {
    result.value = await applyTpl(body())
    step.value = 2
    await loadLogs()
  } catch (e: any) {
    ElMessage.error(e?.message ?? '套用失败')
  } finally {
    loading.value = false
  }
}

async function settle(action: 'CONFIRMED' | 'ABANDONED') {
  if (result.value) await settleLog(result.value.applyLogId, action)
}

async function settleLog(id: number, action: 'CONFIRMED' | 'ABANDONED') {
  try {
    await settleApplyLog(id, action)
    ElMessage.success(action === 'CONFIRMED' ? '已确认接收' : '已放弃草稿')
    await loadLogs()
  } catch (e: any) {
    ElMessage.error(e?.message ?? '操作失败')
  }
}

function resetWizard() {
  step.value = 0
  preview.value = null
  result.value = null
}

async function loadLogs() {
  logs.value = await applyLogs()
}

onMounted(async () => {
  const page = await pageEquipment({ current: 1, size: 200 })
  equipments.value = page.records
  packages.value = await listPackages({ status: 'PUBLISHED' })
  await loadLogs()
})
</script>

<style scoped>
.apply-tab { display: flex; flex-direction: column; gap: 10px; }
.step-body { padding: 8px 16px; }
.step-actions { display: flex; justify-content: flex-end; gap: 8px; margin-top: 16px; }
.metric { display: flex; flex-direction: column; align-items: center; gap: 4px; }
.metric b { font-size: 22px; }
.metric span { color: #6b7787; font-size: 12px; }
.muted { color: #6b7787; font-size: 12px; }
.empty { padding: 16px; text-align: center; }
</style>

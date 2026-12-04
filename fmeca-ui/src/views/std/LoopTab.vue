<template>
  <div class="loop-tab">
    <el-row :gutter="12">
      <el-col :span="8">
        <el-card shadow="never" class="stat-card">
          <template #header>按策略命中率</template>
          <div class="stat-filter">
            <el-input v-model="statsStNo" placeholder="策略编号 stNo" style="width: 160px" />
            <el-button type="primary" size="small" @click="loadStats">查询</el-button>
          </div>
          <template v-if="stats">
            <div class="stat-line"><span>记录总数</span><b>{{ stats.totalRecords ?? 0 }}</b></div>
            <div class="stat-line"><span>命中 / 未命中</span><b>{{ stats.hit ?? 0 }} / {{ stats.notHit ?? 0 }}</b></div>
            <div class="stat-line"><span>检出率</span><b class="good">{{ stats.detectRate ?? '—' }}{{ stats.detectRate != null ? '%' : '' }}</b></div>
            <div class="stat-line"><span>误报率</span><b class="warn">{{ stats.falseAlarmRate ?? '—' }}{{ stats.falseAlarmRate != null ? '%' : '' }}</b></div>
            <div class="stat-line"><span>漏检率</span><b class="bad">{{ stats.missRate ?? '—' }}{{ stats.missRate != null ? '%' : '' }}</b></div>
          </template>
          <div v-else class="muted">输入策略编号后查询</div>
        </el-card>
      </el-col>
      <el-col :span="16">
        <el-card shadow="never" class="stat-card">
          <template #header>
            <div class="card-head">
              <span>回审待办（回写结论为空）</span>
              <el-select v-model="dueDays" size="small" style="width: 110px" @change="loadDue">
                <el-option :value="7" label="7 天" />
                <el-option :value="30" label="30 天" />
                <el-option :value="60" label="60 天" />
              </el-select>
            </div>
          </template>
          <el-table :data="dueTrials" size="small" v-loading="dueLoading">
            <el-table-column prop="recordNo" label="编号" width="90" />
            <el-table-column prop="equipmentId" label="设备" width="80" align="center" />
            <el-table-column prop="phenomenon" label="现象" min-width="160" show-overflow-tooltip />
            <el-table-column prop="reviewDate" label="复审日" width="110" />
            <el-table-column label="操作" width="80">
              <template #default="{ row }"><el-button link type="primary" size="small" @click="openEdit(row)">回写</el-button></template>
            </el-table-column>
          </el-table>
          <div v-if="dueTrials.length === 0" class="muted empty">近期无待回写记录</div>
        </el-card>
      </el-col>
    </el-row>

    <div class="filters">
      <el-select v-model="recordTypeFilter" placeholder="全部记录类型" clearable style="width: 160px" @change="load">
        <el-option v-for="(label, key) in TRIAL_TYPE_TEXT" :key="key" :label="label" :value="key" />
      </el-select>
      <el-input v-model="stNoFilter" placeholder="策略编号" clearable style="width: 150px" @change="load" />
      <el-button type="primary" :icon="Plus" @click="openCreate">录入试运行记录</el-button>
      <el-button :icon="Refresh" circle @click="load" />
    </div>

    <el-table :data="trials" v-loading="loading" stripe>
      <el-table-column prop="recordNo" label="编号" width="90" />
      <el-table-column prop="equipmentId" label="设备" width="80" align="center" />
      <el-table-column label="类型" width="100">
        <template #default="{ row }">{{ TRIAL_TYPE_TEXT[row.recordType] ?? row.recordType }}</template>
      </el-table-column>
      <el-table-column prop="recordDate" label="日期" width="110" />
      <el-table-column prop="stNo" label="策略" width="90" />
      <el-table-column prop="phenomenon" label="现象" min-width="160" show-overflow-tooltip />
      <el-table-column label="命中" width="70" align="center">
        <template #default="{ row }">
          <el-tag v-if="row.hitFlag === 1" type="success" size="small">是</el-tag>
          <el-tag v-else-if="row.hitFlag === 0" type="info" size="small">否</el-tag>
          <span v-else>—</span>
        </template>
      </el-table-column>
      <el-table-column prop="writebackConclusion" label="回写结论" min-width="150" show-overflow-tooltip />
      <el-table-column label="操作" width="120" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" size="small" @click="openEdit(row)">编辑</el-button>
          <el-button link type="danger" size="small" @click="doDelete(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <!-- 录入/编辑（21 列三组） -->
    <el-dialog v-model="dialog" :title="editing ? '编辑试运行记录' : '录入试运行记录'" width="920px" destroy-on-close>
      <el-form label-width="110px" label-position="left">
        <el-divider content-position="left">基础信息</el-divider>
        <el-row :gutter="12">
          <el-col :span="12"><el-form-item label="设备 ID" required><el-input-number v-model="form.equipmentId" :controls="false" style="width: 100%" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="记录类型" required>
            <el-select v-model="form.recordType" style="width: 100%">
              <el-option v-for="(label, key) in TRIAL_TYPE_TEXT" :key="key" :label="label" :value="key" />
            </el-select>
          </el-form-item></el-col>
          <el-col :span="12"><el-form-item label="记录日期" required><el-date-picker v-model="form.recordDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="运行小时"><el-input-number v-model="form.runHours" :controls="false" style="width: 100%" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="策略 stNo"><el-input v-model="form.stNo" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="FM 编号"><el-input v-model="form.fmNo" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="RCM 编号"><el-input v-model="form.rcmNo" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="关联标准"><el-input v-model="form.docNo" /></el-form-item></el-col>
          <el-col :span="24"><el-form-item label="工况描述"><el-input v-model="form.conditionDesc" type="textarea" :rows="2" /></el-form-item></el-col>
        </el-row>

        <el-divider content-position="left">现象与测量</el-divider>
        <el-row :gutter="12">
          <el-col :span="24"><el-form-item label="现象描述" required><el-input v-model="form.phenomenon" type="textarea" :rows="2" /></el-form-item></el-col>
          <el-col :span="8"><el-form-item label="测量值"><el-input-number v-model="form.measureValue" :controls="false" style="width: 100%" /></el-form-item></el-col>
          <el-col :span="8"><el-form-item label="单位"><el-input v-model="form.measureUnit" /></el-form-item></el-col>
          <el-col :span="8"><el-form-item label="预警提前期"><el-input v-model="form.warnLeadTime" /></el-form-item></el-col>
          <el-col :span="24"><el-form-item label="故障影响"><el-input v-model="form.faultImpact" type="textarea" :rows="2" /></el-form-item></el-col>
        </el-row>

        <el-divider content-position="left">研判与回写</el-divider>
        <el-row :gutter="12">
          <el-col :span="8"><el-form-item label="命中标志">
            <el-select v-model="form.hitFlag" style="width: 100%" clearable>
              <el-option :value="1" label="命中" /><el-option :value="0" label="未命中" />
            </el-select>
            <div class="hint">仅试点/故障/趋势记录支持命中标记；误报与漏检请用记录类型区分</div>
          </el-form-item></el-col>
          <el-col :span="8"><el-form-item label="工时"><el-input-number v-model="form.manHours" :controls="false" style="width: 100%" /></el-form-item></el-col>
          <el-col :span="8"><el-form-item label="成本"><el-input-number v-model="form.cost" :controls="false" style="width: 100%" /></el-form-item></el-col>
          <el-col :span="24"><el-form-item label="根因"><el-input v-model="form.rootCause" type="textarea" :rows="2" /></el-form-item></el-col>
          <el-col :span="24"><el-form-item label="采取措施"><el-input v-model="form.actionTaken" type="textarea" :rows="2" /></el-form-item></el-col>
          <el-col :span="24"><el-form-item label="回写结论"><el-input v-model="form.writebackConclusion" type="textarea" :rows="2" placeholder="含“不达标”将幂等生成 RV- 待复核问题" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="复审日期"><el-date-picker v-model="form.reviewDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="来源依据"><el-input v-model="form.sourceRef" /></el-form-item></el-col>
        </el-row>
      </el-form>
      <template #footer>
        <el-button @click="dialog = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Refresh } from '@element-plus/icons-vue'
import { createTrial, deleteTrial, listTrials, trialDue, trialStats, TRIAL_TYPE_TEXT, updateTrial, type TrTrial, type TrialStats } from '@/api/loop'

const loading = ref(false)
const trials = ref<TrTrial[]>([])
const recordTypeFilter = ref('')
const stNoFilter = ref('')

const statsStNo = ref('')
const stats = ref<TrialStats | null>(null)
const dueDays = ref(30)
const dueTrials = ref<TrTrial[]>([])
const dueLoading = ref(false)

const dialog = ref(false)
const editing = ref(false)
const editId = ref<number | null>(null)
const form = ref<TrTrial>({} as TrTrial)
const saving = ref(false)

function blankForm(): TrTrial {
  return {
    equipmentId: 0, recordType: 'PILOT', recordDate: new Date().toISOString().slice(0, 10),
    phenomenon: '', hitFlag: undefined, stNo: ''
  }
}

async function load() {
  loading.value = true
  try {
    trials.value = await listTrials({
      stNo: stNoFilter.value || undefined,
      recordType: recordTypeFilter.value || undefined,
    })
  } finally {
    loading.value = false
  }
}

async function loadStats() {
  if (!statsStNo.value) return
  stats.value = await trialStats(statsStNo.value)
}

async function loadDue() {
  dueLoading.value = true
  try {
    dueTrials.value = await trialDue(dueDays.value)
  } finally {
    dueLoading.value = false
  }
}

function openCreate() {
  editing.value = false
  editId.value = null
  form.value = blankForm()
  dialog.value = true
}

function openEdit(row: TrTrial) {
  editing.value = true
  editId.value = row.id!
  form.value = { ...row }
  dialog.value = true
}

async function save() {
  if (!form.value.equipmentId || !form.value.phenomenon) {
    ElMessage.warning('设备 ID 与现象描述必填')
    return
  }
  saving.value = true
  try {
    const payload = { ...form.value }
    if (payload.hitFlag === undefined || payload.hitFlag === null) delete payload.hitFlag
    if (editing.value && editId.value) await updateTrial(editId.value, payload)
    else await createTrial(payload)
    ElMessage.success('已保存')
    dialog.value = false
    await Promise.all([load(), loadDue()])
  } catch (e: any) {
    ElMessage.error(e?.message ?? '保存失败')
  } finally {
    saving.value = false
  }
}

async function doDelete(row: TrTrial) {
  await ElMessageBox.confirm(`确认删除 ${row.recordNo}？`, '删除试运行记录', { type: 'warning' })
  await deleteTrial(row.id!)
  ElMessage.success('已删除')
  await Promise.all([load(), loadDue()])
}

onMounted(() => { void Promise.all([load(), loadDue()]) })
</script>

<style scoped>
.loop-tab { display: flex; flex-direction: column; gap: 10px; }
.stat-card { min-height: 220px; }
.stat-filter { display: flex; gap: 6px; margin-bottom: 8px; }
.stat-line { display: flex; justify-content: space-between; padding: 3px 0; font-size: 13px; }
.stat-line .good { color: #18a058; } .stat-line .warn { color: #d97706; } .stat-line .bad { color: #dc2626; }
.card-head { display: flex; align-items: center; justify-content: space-between; gap: 8px; }
.filters { display: flex; gap: 8px; margin-bottom: 10px; }
.muted { color: #6b7787; font-size: 12px; }
.hint { margin-top: 4px; color: #98a1ad; font-size: 12px; }
.empty { padding: 16px; text-align: center; }
</style>

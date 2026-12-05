<template>
  <div class="rcm-page">
    <header class="page-head">
      <h2>RCM 决策（7 步向导）</h2>
      <div class="head-filters">
        <el-select v-model="eqFilter" placeholder="全部设备" clearable filterable style="width: 260px" @change="load">
          <el-option v-for="eq in equipments" :key="eq.id" :label="`${eq.eqNo} ${eq.eqName}`" :value="eq.id" />
        </el-select>
        <el-select v-model="statusFilter" placeholder="全部状态" clearable style="width: 140px" @change="load">
          <el-option v-for="(label, key) in STATUS_TEXT" :key="key" :label="label" :value="key" />
        </el-select>
        <el-button :icon="Refresh" circle @click="load" />
      </div>
    </header>

    <el-table :data="rows" v-loading="loading" size="default" stripe>
      <el-table-column prop="rcmNo" label="RCM 编号" width="110" />
      <el-table-column prop="fmNo" label="来源 FMEA" width="110" />
      <el-table-column label="失效模式" min-width="180" show-overflow-tooltip>
        <template #default="{ row }">{{ shortText(row.failureModeSnapshot) }}</template>
      </el-table-column>
      <el-table-column label="后果类别" width="90" align="center">
        <template #default="{ row }">
          <el-tag :type="row.consequenceType === 'TBC' ? 'info' : 'warning'" size="small">{{ consequenceText(row.consequenceType) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="隐蔽功能" width="90" align="center">
        <template #default="{ row }">{{ ynText(row.hiddenFunction) }}</template>
      </el-table-column>
      <el-table-column label="最终策略" min-width="130">
        <template #default="{ row }">
          <el-tag :type="row.finalStrategy === 'TO_REVIEW' ? 'info' : 'success'" size="small">{{ strategyText(row.finalStrategy) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="90" align="center">
        <template #default="{ row }">
          <el-tag size="small" :type="statusTagType(row.status)">{{ STATUS_TEXT[row.status] ?? row.status }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="300" fixed="right">
        <template #default="{ row }">
          <el-button size="small" type="primary" link :disabled="!rowEditable(row)" @click="openWizard(row)">决策向导 ▸</el-button>
          <el-button size="small" type="success" link :disabled="!rowEditable(row)" @click="doFinish(row)">一键完成</el-button>
          <el-button size="small" type="warning" link :disabled="row.status !== 'PENDING'" @click="doApprove(row)">批准</el-button>
          <el-button size="small" type="danger" link :disabled="row.status !== 'PENDING'" @click="doReject(row)">退回</el-button>
          <el-button size="small" link @click="openStrategies(row)">策略（{{ strategyCounts[row.id] ?? 0 }}）</el-button>
          <el-button size="small" link @click="openTrace(row)">反查</el-button>
        </template>
      </el-table-column>
    </el-table>

    <!-- 7 步向导抽屉 -->
    <el-drawer v-model="wizard.visible" :title="`RCM 7 步决策向导 · ${wizard.row?.rcmNo}`" size="560px" destroy-on-close>
      <el-steps :active="wizard.step - 1" simple style="margin-bottom: 18px">
        <el-step v-for="(t, i) in STEP_TITLES" :key="i" :title="t" />
      </el-steps>

      <el-form label-width="130px" label-position="left">
        <!-- 1 后果类别 -->
        <template v-if="wizard.step === 1">
          <el-form-item label="后果类别" required>
            <el-select v-model="form.consequenceType" style="width: 100%">
              <el-option v-for="o in CONSEQUENCE_OPTIONS" :key="o.value" :label="o.label" :value="o.value" />
            </el-select>
          </el-form-item>
        </template>
        <!-- 2 安全/环境后果 -->
        <template v-if="wizard.step === 2">
          <el-form-item label="安全/环境后果" required>
            <el-radio-group v-model="form.safetyEnvConsequence">
              <el-radio-button v-for="o in YNTBC_OPTIONS" :key="o.value" :value="o.value">{{ o.label }}</el-radio-button>
            </el-radio-group>
          </el-form-item>
        </template>
        <!-- 3 隐蔽功能 -->
        <template v-if="wizard.step === 3">
          <el-form-item label="隐蔽功能" required>
            <el-radio-group v-model="form.hiddenFunction">
              <el-radio-button v-for="o in YNTBC_OPTIONS" :key="o.value" :value="o.value">{{ o.label }}</el-radio-button>
            </el-radio-group>
          </el-form-item>
          <el-form-item label="隐蔽功能测试要求">
            <el-input v-model="form.hiddenTestReq" type="textarea" :rows="2" placeholder="隐蔽功能=是 时必填" />
          </el-form-item>
        </template>
        <!-- 4 劣化征兆 -->
        <template v-if="wizard.step === 4">
          <el-form-item label="劣化征兆" required>
            <el-radio-group v-model="form.detectableSign">
              <el-radio-button v-for="o in YNTBC_OPTIONS" :key="o.value" :value="o.value">{{ o.label }}</el-radio-button>
            </el-radio-group>
          </el-form-item>
        </template>
        <!-- 5 P-F 间隔 -->
        <template v-if="wizard.step === 5">
          <el-form-item label="P-F 间隔" required>
            <el-input v-model="form.pfInterval" placeholder="如：P-F=30天（含单位）" />
          </el-form-item>
          <el-form-item label="P-F 依据" required>
            <el-input v-model="form.pfBasis" type="textarea" :rows="3" placeholder="厂家要求/寿命数据/劣化趋势/P-F 间隔/运行量/试运行结果" />
          </el-form-item>
        </template>
        <!-- 6 三态适用性 -->
        <template v-if="wizard.step === 6">
          <el-form-item label="状态任务" required>
            <el-radio-group v-model="form.stateTaskApplicable">
              <el-radio-button v-for="o in YNVFY_OPTIONS" :key="o.value" :value="o.value">{{ o.label }}</el-radio-button>
            </el-radio-group>
          </el-form-item>
          <el-form-item label="理由">
            <el-input v-model="form.stateTaskDesc" type="textarea" :rows="2" placeholder="选「否」时必填" />
          </el-form-item>
          <el-form-item label="恢复任务" required>
            <el-radio-group v-model="form.restoreTaskApplicable">
              <el-radio-button v-for="o in YNVFY_OPTIONS" :key="o.value" :value="o.value">{{ o.label }}</el-radio-button>
            </el-radio-group>
          </el-form-item>
          <el-form-item label="理由">
            <el-input v-model="form.restoreTaskDesc" type="textarea" :rows="2" placeholder="选「否」时必填" />
          </el-form-item>
          <el-form-item label="更换任务" required>
            <el-radio-group v-model="form.replaceTaskApplicable">
              <el-radio-button v-for="o in YNVFY_OPTIONS" :key="o.value" :value="o.value">{{ o.label }}</el-radio-button>
            </el-radio-group>
          </el-form-item>
          <el-form-item label="理由">
            <el-input v-model="form.replaceTaskDesc" type="textarea" :rows="2" placeholder="选「否」时必填" />
          </el-form-item>
          <el-form-item label="无主动任务处置">
            <el-input v-model="form.noTaskDisposal" type="textarea" :rows="2" placeholder="三项适用性均为「否」时必填" />
          </el-form-item>
        </template>
        <!-- 7 最终策略 -->
        <template v-if="wizard.step === 7">
          <el-form-item label="最终策略" required>
            <el-select v-model="form.finalStrategy" style="width: 100%">
              <el-option v-for="o in RCM_STRATEGY_OPTIONS" :key="o.value" :label="o.label" :value="o.value" />
            </el-select>
          </el-form-item>
          <el-form-item label="策略依据" required>
            <el-input v-model="form.strategyBasis" type="textarea" :rows="3" placeholder="不得只写 RPN/经验" />
          </el-form-item>
          <el-form-item label="初始周期" required>
            <el-input v-model="form.initCycle" placeholder="如：每周 / 每 500 运行小时" />
          </el-form-item>
          <el-form-item label="周期依据" required>
            <el-input v-model="form.cycleBasis" type="textarea" :rows="3" placeholder="不得只写 RPN/经验" />
          </el-form-item>
          <el-form-item label="验证指标" required>
            <el-input v-model="form.verifyMetric" placeholder="如：监测覆盖率 100%" />
          </el-form-item>
        </template>
      </el-form>

      <template #footer>
        <el-button :disabled="wizard.step === 1" @click="wizard.step--">上一步</el-button>
        <el-button type="primary" :loading="wizard.saving" @click="saveStep">
          {{ wizard.step === 7 ? '保存第 7 步' : '保存并下一步' }}
        </el-button>
      </template>
    </el-drawer>

    <!-- 策略子表 -->
    <el-drawer v-model="strDlg.visible" :title="`策略与周期 · ${strDlg.row?.rcmNo}`" size="820px" destroy-on-close>
      <el-button type="primary" size="small" style="margin-bottom: 10px" @click="openStEdit(null)">新增策略</el-button>
      <el-table :data="strDlg.rows" size="small" stripe>
        <el-table-column prop="stNo" label="编号" width="90" />
        <el-table-column prop="taskName" label="任务" min-width="130" show-overflow-tooltip />
        <el-table-column label="周期" width="110">
          <template #default="{ row }">{{ row.cycleValue }} {{ cycleUnitText(row.cycleUnit) }}</template>
        </el-table-column>
        <el-table-column label="预警窗口" width="90" align="center">
          <template #default="{ row }">
            <el-tag size="small" :type="row.warnWindowEnough === 'N' ? 'danger' : row.warnWindowEnough === 'Y' ? 'success' : 'info'">
              {{ row.warnWindowEnough === 'N' ? '不足' : row.warnWindowEnough === 'Y' ? '足够' : '待验证' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="80" align="center">
          <template #default="{ row }">
            <el-tag size="small" :type="statusTagType(row.status)">{{ STATUS_TEXT[row.status] ?? row.status }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="250" fixed="right">
          <template #default="{ row }">
            <el-button size="small" link type="primary" :disabled="!stEditable(row)" @click="openStEdit(row)">编辑</el-button>
            <el-button size="small" link type="warning" :disabled="!stEditable(row)" @click="openCycle(row)">调周期</el-button>
            <el-button size="small" link type="success" :disabled="!stEditable(row)" @click="stFinish(row)">一键完成</el-button>
            <el-button size="small" link :disabled="row.status !== 'PENDING'" @click="stApprove(row)">批准</el-button>
            <el-button size="small" link type="danger" :disabled="row.status !== 'PENDING'" @click="stReject(row)">退回</el-button>
            <el-button size="small" link @click="openHist(row)">留痕</el-button>
          </template>
        </el-table-column>
      </el-table>

      <!-- 策略编辑 -->
      <el-dialog v-model="stEdit.visible" :title="stEdit.id ? '编辑策略' : '新增策略'" width="560px" append-to-body>
        <el-alert v-if="stEdit.hint" type="info" :closable="false" show-icon class="st-hint">
          <template #title>{{ stEdit.hint }}</template>
        </el-alert>
        <el-form label-width="110px">
          <el-form-item label="任务类型" required>
            <el-select v-model="stEdit.form.taskType" style="width: 100%">
              <el-option v-for="o in TASK_TYPE_OPTIONS" :key="o.value" :label="o.label" :value="o.value" />
            </el-select>
          </el-form-item>
          <el-form-item label="任务名称" required>
            <el-input v-model="stEdit.form.taskName" />
          </el-form-item>
          <el-form-item label="目标部位" required>
            <el-input v-model="stEdit.form.targetPoint" />
          </el-form-item>
          <el-form-item label="周期单位" required>
            <el-select v-model="stEdit.form.cycleUnit" style="width: 100%">
              <el-option v-for="o in CYCLE_UNIT_OPTIONS" :key="o.value" :label="o.label" :value="o.value" />
            </el-select>
          </el-form-item>
          <el-form-item label="周期值" required>
            <el-input-number v-model="stEdit.form.cycleValue" :min="0.1" :step="1" style="width: 100%" />
          </el-form-item>
          <template v-if="isMeterUnit(stEdit.form.cycleUnit)">
            <el-form-item label="计量来源" required>
              <el-input v-model="stEdit.form.meterSource" placeholder="如：PLC 运行小时计数器" />
            </el-form-item>
            <el-form-item label="当前累计值" required>
              <el-input-number v-model="stEdit.form.meterValue" :min="0" style="width: 100%" />
            </el-form-item>
          </template>
          <el-form-item label="有效依据" required>
            <el-input v-model="stEdit.form.effectiveBasis" type="textarea" :rows="2" />
          </el-form-item>
          <el-form-item label="周期依据" required>
            <el-input v-model="stEdit.form.cycleBasis" type="textarea" :rows="2" placeholder="不得只写 RPN/经验" />
          </el-form-item>
          <el-form-item label="P-F 间隔">
            <el-input v-model="stEdit.form.pfInterval" />
          </el-form-item>
          <el-form-item label="预警窗口足够" required>
            <el-radio-group v-model="stEdit.form.warnWindowEnough">
              <el-radio-button value="Y">是</el-radio-button>
              <el-radio-button value="N">否（不可提交）</el-radio-button>
              <el-radio-button value="VFY">待验证</el-radio-button>
            </el-radio-group>
          </el-form-item>
        </el-form>
        <template #footer>
          <el-button @click="stEdit.visible = false">取消</el-button>
          <el-button type="primary" :loading="stEdit.saving" @click="stSave">保存</el-button>
        </template>
      </el-dialog>

      <!-- 周期调整 -->
      <el-dialog v-model="cycDlg.visible" title="调整周期（FR-5.6 留痕）" width="480px" append-to-body>
        <el-form label-width="90px">
          <el-form-item label="新周期值">
            <el-input-number v-model="cycDlg.newCycle" :min="0.1" style="width: 100%" />
          </el-form-item>
          <el-form-item label="调整理由" required>
            <el-input v-model="cycDlg.reason" type="textarea" :rows="3" placeholder="必填，将写入周期变更历史" />
          </el-form-item>
          <el-form-item label="来源">
            <el-select v-model="cycDlg.source" style="width: 100%">
              <el-option label="试运行（PILOT）" value="PILOT" />
              <el-option label="故障/趋势（TRIAL）" value="TRIAL" />
              <el-option label="评审（REVIEW）" value="REVIEW" />
              <el-option label="手工（MANUAL）" value="MANUAL" />
            </el-select>
          </el-form-item>
        </el-form>
        <template #footer>
          <el-button @click="cycDlg.visible = false">取消</el-button>
          <el-button type="primary" :loading="cycDlg.saving" @click="cycSave">确认调整</el-button>
        </template>
      </el-dialog>

      <!-- 周期留痕 -->
      <el-dialog v-model="histDlg.visible" title="周期变更历史" width="640px" append-to-body>
        <el-table :data="histDlg.rows" size="small">
          <el-table-column label="原周期" width="90">
            <template #default="{ row }">{{ row.oldCycle ?? '—' }}</template>
          </el-table-column>
          <el-table-column prop="newCycle" label="新周期" width="90" />
          <el-table-column label="单位" width="80">
            <template #default="{ row }">{{ cycleUnitText(row.cycleUnit) }}</template>
          </el-table-column>
          <el-table-column prop="reason" label="理由" min-width="180" show-overflow-tooltip />
          <el-table-column prop="source" label="来源" width="90" />
          <el-table-column prop="changedAt" label="时间" width="160" />
        </el-table>
      </el-dialog>
    </el-drawer>

    <!-- 反查 -->
    <el-dialog v-model="traceDlg.visible" :title="`反查 · ${traceDlg.data?.rcmNo}`" width="560px">
      <el-descriptions v-if="traceDlg.data" :column="1" border size="small">
        <el-descriptions-item label="来源 FMEA">{{ traceDlg.data.fmNo }}（状态：{{ STATUS_TEXT[traceDlg.data.fmStatus ?? ''] ?? traceDlg.data.fmStatus }}）</el-descriptions-item>
        <el-descriptions-item label="失效模式">{{ traceDlg.data.failureMode }}</el-descriptions-item>
        <el-descriptions-item label="功能/标准快照">{{ traceDlg.data.funcStd }}</el-descriptions-item>
        <el-descriptions-item label="源 FMEA 的 D">{{ traceDlg.data.d ?? '—' }}</el-descriptions-item>
        <el-descriptions-item label="下游策略（{{ traceDlg.data.strategyCount }} 条）">
          <el-tag v-for="no in traceDlg.data.strategies" :key="no" size="small" style="margin-right: 4px">{{ no }}</el-tag>
          <span v-if="traceDlg.data.strategyCount === 0">尚无策略</span>
        </el-descriptions-item>
      </el-descriptions>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Refresh } from '@element-plus/icons-vue'
import { listComponents, pageEquipment, type Component, type Equipment } from '@/api/md'
import type { ApiError } from '@/api/http'
import {
  approveRcm, approveStrategy, adjustStrategyCycle, CONSEQUENCE_OPTIONS, createStrategyFromRcm,
  CYCLE_UNIT_OPTIONS, getRcm, listRcm, listStrategy, METER_UNITS, RCM_STRATEGY_OPTIONS,
  rejectRcm, rejectStrategy, saveRcmStep, strategyCycleHistory, STRATEGY_STATUS_TEXT,
  finishRcm, finishStrategy, TASK_TYPE_OPTIONS, traceRcm, updateStrategy, YNTBC_OPTIONS, YNVFY_OPTIONS,
  type RcmDecision, type RcmStrategy, type RcmTraceView, type StrategyCycleHist
} from '@/api/rcm'

const STATUS_TEXT = STRATEGY_STATUS_TEXT
const STEP_TITLES = ['后果', '安环', '隐蔽', '征兆', 'P-F', '适用性', '策略']

/**
 * RCM 决策结论（9 项）→ 策略任务类型（8 项）映射，仅用于新增策略时预填。
 * 决策结论回答"采用哪类策略"，任务类型回答"执行什么任务"，两者字典不完全一一对应：
 * HIDDEN_TEST → FUNCTION_TEST（功能测试涵盖隐蔽功能测试）、DESIGN_CHANGE → MODIFY；
 * COMBO / TO_REVIEW 无直接对应项，保留默认值并提示人工选择。
 */
const FINAL_TO_TASK_TYPE: Record<string, string> = {
  STATE_MON: 'STATE_MON',
  PERIODIC_INSPECT: 'PERIODIC_INSPECT',
  PERIODIC_RESTORE: 'PERIODIC_RESTORE',
  PERIODIC_REPLACE: 'PERIODIC_REPLACE',
  HIDDEN_TEST: 'FUNCTION_TEST',
  RUN_TO_FAIL: 'RUN_TO_FAIL',
  DESIGN_CHANGE: 'MODIFY'
}

const CN_DIGITS: Record<string, number> = {
  一: 1, 二: 2, 两: 2, 三: 3, 四: 4, 五: 5, 六: 6, 七: 7, 八: 8, 九: 9, 十: 10
}

function cnNumber(text: string): number | null {
  if (text === '十') return 10
  if (text.length === 1) return CN_DIGITS[text] ?? null
  const match = text.match(/^([一二三四五六七八九])?十([一二三四五六七八九])?$/)
  if (!match) return null
  return (match[1] ? CN_DIGITS[match[1]] : 1) * 10 + (match[2] ? CN_DIGITS[match[2]] : 0)
}

/** 从“每周/每两周/30天/运行500小时”等文本提取周期数值，提取不到时按 1 处理 */
function cycleCount(text: string): number {
  const arabic = text.match(/\d+(?:\.\d+)?/)
  if (arabic) {
    const value = Number(arabic[0])
    if (value > 0) return value
  }
  const chinese = text.match(/[一两二三四五六七八九十]+/)
  return (chinese && cnNumber(chinese[0])) || 1
}

/**
 * 决策层“初始周期”自由文本 → 策略层周期单位+数值。
 * 只认常见写法，命中任何一条规则即返回；识别失败返回 null，由调用方保留默认（月/1）并提示人工设置。
 */
function parseCycleText(text?: string | null): { unit: string; value: number } | null {
  const raw = (text ?? '').trim().toLowerCase().replace(/\s+/g, '')
  if (!raw) return null
  if (raw.includes('半年')) return { unit: 'MONTH', value: 6 }
  const rules: { pattern: RegExp; unit: string }[] = [
    { pattern: /事件/, unit: 'EVENT' },
    { pattern: /状态/, unit: 'STATE' },
    { pattern: /运行小时|小时|\d+h/, unit: 'RUN_HOUR' },
    { pattern: /循环|次/, unit: 'CYCLE_COUNT' },
    { pattern: /年/, unit: 'YEAR' },
    { pattern: /季/, unit: 'QUARTER' },
    { pattern: /月/, unit: 'MONTH' },
    { pattern: /周/, unit: 'WEEK' },
    { pattern: /天|日/, unit: 'DAY' },
    { pattern: /班/, unit: 'SHIFT' }
  ]
  const rule = rules.find((item) => item.pattern.test(raw))
  return rule ? { unit: rule.unit, value: cycleCount(raw) } : null
}

const equipments = ref<Equipment[]>([])
const eqFilter = ref<number | undefined>()
const statusFilter = ref<string | undefined>()
const rows = ref<RcmDecision[]>([])
const loading = ref(false)
const strategyCounts = ref<Record<number, number>>({})

const wizard = reactive({ visible: false, step: 1, saving: false, row: null as RcmDecision | null })
const form = reactive<Partial<RcmDecision>>({})

const strDlg = reactive({ visible: false, row: null as RcmDecision | null, rows: [] as RcmStrategy[] })
const stEdit = reactive({ visible: false, saving: false, id: null as number | null, rcmId: 0, form: {} as Partial<RcmStrategy>, hint: '' })
const cycDlg = reactive({ visible: false, saving: false, id: 0, newCycle: 1, reason: '', source: 'MANUAL' })
const histDlg = reactive({ visible: false, rows: [] as StrategyCycleHist[] })
const traceDlg = reactive({ visible: false, data: null as RcmTraceView | null })

function shortText(s: string | null | undefined, max = 40): string {
  const t = (s ?? '').trim()
  return t.length > max ? t.slice(0, max) + '…' : t
}
function ynText(v: string): string {
  return v === 'Y' ? '是' : v === 'N' ? '否' : v === 'TBC' ? '待确认' : v
}
function consequenceText(v: string): string {
  return CONSEQUENCE_OPTIONS.find((o) => o.value === v)?.label ?? v
}
function strategyText(v: string): string {
  return RCM_STRATEGY_OPTIONS.find((o) => o.value === v)?.label ?? v
}
function cycleUnitText(v: string): string {
  return CYCLE_UNIT_OPTIONS.find((o) => o.value === v)?.label ?? v
}
function isMeterUnit(unit?: string): boolean {
  return METER_UNITS.includes((unit ?? '').toUpperCase())
}
function statusTagType(status: string): 'info' | 'warning' | 'success' | 'danger' {
  return status === 'APPROVED' ? 'success' : status === 'PENDING' ? 'warning' : status === 'RETURNED' ? 'danger' : 'info'
}
function rowEditable(row: RcmDecision): boolean {
  return row.status === 'DRAFT' || row.status === 'RETURNED'
}
function stEditable(row: RcmStrategy): boolean {
  return row.status === 'DRAFT' || row.status === 'RETURNED'
}

function notifyError(error: unknown) {
  const err = error as ApiError
  if (err?.code === 'VALIDATION_FAILED' && Array.isArray(err.data)) {
    const violations = (err.data as { field?: string; message: string; action?: string }[]).filter((v) => v.action !== 'AUTO_FIX')
    ElMessage.error(`校验未通过（${violations.length} 项）：${violations.map((v) => v.message).join('；')}`)
    return
  }
  ElMessage.error(err?.message || '操作失败')
}

async function load() {
  loading.value = true
  try {
    rows.value = await listRcm(eqFilter.value, statusFilter.value)
    const counts: Record<number, number> = {}
    for (const row of rows.value) {
      try {
        counts[row.id] = (await listStrategy(row.id)).length
      } catch {
        counts[row.id] = 0
      }
    }
    strategyCounts.value = counts
  } catch (error) {
    notifyError(error)
  } finally {
    loading.value = false
  }
}

async function loadEquipments() {
  try {
    const page = await pageEquipment({ current: 1, size: 200 })
    equipments.value = (page.records ?? []) as Equipment[]
  } catch {
    equipments.value = []
  }
}

async function openWizard(row: RcmDecision) {
  wizard.row = await getRcm(row.id)
  Object.assign(form, wizard.row)
  wizard.step = 1
  wizard.visible = true
}

async function saveStep() {
  if (!wizard.row) return
  wizard.saving = true
  try {
    const patch: Partial<RcmDecision> = {}
    if (wizard.step === 1) patch.consequenceType = form.consequenceType
    if (wizard.step === 2) patch.safetyEnvConsequence = form.safetyEnvConsequence
    if (wizard.step === 3) { patch.hiddenFunction = form.hiddenFunction; patch.hiddenTestReq = form.hiddenTestReq }
    if (wizard.step === 4) patch.detectableSign = form.detectableSign
    if (wizard.step === 5) { patch.pfInterval = form.pfInterval; patch.pfBasis = form.pfBasis }
    if (wizard.step === 6) {
      patch.stateTaskApplicable = form.stateTaskApplicable; patch.stateTaskDesc = form.stateTaskDesc
      patch.restoreTaskApplicable = form.restoreTaskApplicable; patch.restoreTaskDesc = form.restoreTaskDesc
      patch.replaceTaskApplicable = form.replaceTaskApplicable; patch.replaceTaskDesc = form.replaceTaskDesc
      patch.noTaskDisposal = form.noTaskDisposal
    }
    if (wizard.step === 7) {
      patch.finalStrategy = form.finalStrategy; patch.strategyBasis = form.strategyBasis
      patch.initCycle = form.initCycle; patch.cycleBasis = form.cycleBasis; patch.verifyMetric = form.verifyMetric
    }
    await saveRcmStep(wizard.row.id, wizard.step, patch)
    ElMessage.success(`第 ${wizard.step} 步已保存`)
    if (wizard.step < 7) {
      wizard.step += 1
    } else {
      wizard.visible = false
      await load()
    }
  } catch (error) {
    notifyError(error)
  } finally {
    wizard.saving = false
  }
}

async function doFinish(row: RcmDecision) {
  try {
    await ElMessageBox.confirm(`确认完成 ${row.rcmNo}？将执行 7 步完整性与方法纪律校验，通过后直接批准生效。`, '一键完成')
  } catch {
    return
  }
  try {
    const updated = await finishRcm(row.id)
    ElMessage.success(`${row.rcmNo} 已完成并批准`)
    Object.assign(row, updated)
  } catch (error) {
    notifyError(error)
  }
}

async function doApprove(row: RcmDecision) {
  try {
    await ElMessageBox.confirm(`确认批准 ${row.rcmNo}？批准后进入策略执行与标准编制阶段。`, '批准')
  } catch {
    return
  }
  try {
    Object.assign(row, await approveRcm(row.id))
    ElMessage.success(`${row.rcmNo} 已批准`)
  } catch (error) {
    notifyError(error)
  }
}

async function doReject(row: RcmDecision) {
  let reason = ''
  try {
    const r = await ElMessageBox.prompt('请填写退回理由', `退回 ${row.rcmNo}`, { inputValidator: (v) => (v?.trim() ? true : '理由必填') })
    reason = r.value.trim()
  } catch {
    return
  }
  try {
    Object.assign(row, await rejectRcm(row.id, reason))
    ElMessage.success(`${row.rcmNo} 已退回`)
  } catch (error) {
    notifyError(error)
  }
}

async function openStrategies(row: RcmDecision) {
  strDlg.row = row
  strDlg.rows = await listStrategy(row.id)
  strDlg.visible = true
}

async function openStEdit(row: RcmStrategy | null) {
  if (!strDlg.row) return
  stEdit.rcmId = strDlg.row.id
  stEdit.hint = ''
  if (row) {
    stEdit.id = row.id
    stEdit.form = { ...row }
  } else {
    stEdit.id = null
    const decision = strDlg.row
    const finalStrategy = decision.finalStrategy ?? ''
    const mapped = FINAL_TO_TASK_TYPE[finalStrategy]
    const taskType = mapped ?? 'PERIODIC_INSPECT'
    const taskLabel = TASK_TYPE_OPTIONS.find((o) => o.value === taskType)?.label ?? taskType
    const parsed = parseCycleText(decision.initCycle)
    // 目标部位来自部件台账：RCM 已带 componentId，策略表只存部位文本
    let components: Component[] = []
    try {
      components = await listComponents(decision.equipmentId)
    } catch {
      // 台账不可用时留空，不阻断策略录入
    }
    const component = components.find((item) => item.id === decision.componentId)
    const failureMode = (decision.failureModeSnapshot ?? '').split(' / ')[0].trim()
    stEdit.form = {
      taskType,
      taskName: failureMode ? `${failureMode} - ${taskLabel}`.slice(0, 100) : '',
      targetPoint: component
        ? `${component.cmpNo}${component.positionNo ? ` · ${component.positionNo}` : ''}`
        : '',
      cycleUnit: parsed?.unit ?? 'MONTH',
      cycleValue: parsed?.value ?? 1,
      effectiveBasis: decision.strategyBasis ?? '',
      cycleBasis: decision.cycleBasis ?? '',
      pfInterval: decision.pfInterval ?? '',
      warnWindowEnough: 'VFY'
    }
    const hints = [`RCM 决策结论：${finalStrategy ? strategyText(finalStrategy) : '未填写'}`]
    if (mapped) {
      hints.push(`任务类型已预填「${taskLabel}」`)
    } else if (finalStrategy === 'COMBO' || finalStrategy === 'TO_REVIEW') {
      hints.push(`「${strategyText(finalStrategy)}」无直接对应任务类型，已暂用「${taskLabel}」，请手工确认或拆成多条策略`)
    } else {
      hints.push(`决策结论未填写，已暂用「${taskLabel}」，请手工确认`)
    }
    hints.push('任务名称/目标部位/周期/有效依据/周期依据/P-F 间隔已按决策内容预填，请逐项核对后保存')
    if (!parsed) {
      hints.push(`初始周期「${shortText(decision.initCycle ?? '', 20) || '空'}」未能解析，已保留默认 1 个月，请手工设置`)
    } else if (isMeterUnit(parsed.unit)) {
      hints.push(`周期由「${shortText(decision.initCycle ?? '', 20)}」解析为 ${parsed.value} ${cycleUnitText(parsed.unit)}，计量来源/当前累计值仍需填写`)
    }
    if (!component) hints.push('未找到对应部件，目标部位请手工填写')
    stEdit.hint = hints.join('；')
  }
  stEdit.visible = true
}

async function stSave() {
  stEdit.saving = true
  try {
    if (stEdit.id) {
      await updateStrategy(stEdit.id, stEdit.form)
    } else {
      await createStrategyFromRcm(stEdit.rcmId, stEdit.form)
    }
    ElMessage.success('策略已保存')
    stEdit.visible = false
    strDlg.rows = await listStrategy(stEdit.rcmId)
  } catch (error) {
    notifyError(error)
  } finally {
    stEdit.saving = false
  }
}

function openCycle(row: RcmStrategy) {
  cycDlg.id = row.id
  cycDlg.newCycle = row.cycleValue
  cycDlg.reason = ''
  cycDlg.source = 'MANUAL'
  cycDlg.visible = true
}

async function cycSave() {
  cycDlg.saving = true
  try {
    await adjustStrategyCycle(cycDlg.id, cycDlg.newCycle, cycDlg.reason, cycDlg.source)
    ElMessage.success('周期已调整并留痕')
    cycDlg.visible = false
    strDlg.rows = await listStrategy(strDlg.row!.id)
  } catch (error) {
    notifyError(error)
  } finally {
    cycDlg.saving = false
  }
}

async function openHist(row: RcmStrategy) {
  histDlg.rows = await strategyCycleHistory(row.id)
  histDlg.visible = true
}

async function stFinish(row: RcmStrategy) {
  try {
    Object.assign(row, await finishStrategy(row.id))
    ElMessage.success(`${row.stNo} 已完成并生效`)
  } catch (error) {
    notifyError(error)
  }
}

async function stApprove(row: RcmStrategy) {
  try {
    await ElMessageBox.confirm(`确认批准策略 ${row.stNo}？`, '批准')
  } catch {
    return
  }
  try {
    Object.assign(row, await approveStrategy(row.id))
    ElMessage.success(`${row.stNo} 已批准`)
  } catch (error) {
    notifyError(error)
  }
}

async function stReject(row: RcmStrategy) {
  let reason = ''
  try {
    const r = await ElMessageBox.prompt('请填写退回理由', `退回 ${row.stNo}`, { inputValidator: (v) => (v?.trim() ? true : '理由必填') })
    reason = r.value.trim()
  } catch {
    return
  }
  try {
    Object.assign(row, await rejectStrategy(row.id, reason))
    ElMessage.success(`${row.stNo} 已退回`)
  } catch (error) {
    notifyError(error)
  }
}

async function openTrace(row: RcmDecision) {
  traceDlg.data = await traceRcm(row.id)
  traceDlg.visible = true
}

onMounted(async () => {
  await loadEquipments()
  await load()
})
</script>

<style scoped>
.rcm-page { padding: 18px 22px; }
.page-head { display: flex; align-items: center; justify-content: space-between; margin-bottom: 14px; }
.page-head h2 { margin: 0; font-size: 18px; }
.head-filters { display: flex; gap: 10px; align-items: center; }
.st-hint { margin-bottom: 12px; }
.st-hint :deep(.el-alert__title) { font-size: 12px; line-height: 1.6; white-space: normal; }
</style>

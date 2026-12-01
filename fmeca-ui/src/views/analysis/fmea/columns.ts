import type { WideColumn, WideOption } from '@/components/WideTable/types'

/**
 * 功能与 FMEA 列定义（01 §7.2.3 的 31 项字段全量铺开）：
 * - 复评 S/O/D 拆成 3 列，另有措施验证日期、O 取证来源、状态等系统必需列；
 * - 计算列（RPN / 风险等级 / 需 RCM / 行动优先级 / 复评 RPN / 降低率）一律 readonly，
 *   既不接受编辑也不参与粘贴，保存后由后端回传刷新。
 */

export const SEVERE_CONSEQUENCE_OPTIONS: WideOption[] = [
  { label: '是', value: 'Y' },
  { label: '否', value: 'N' },
  { label: '待确认', value: 'TBC' }
]

export const MEASURE_TARGET_OPTIONS: WideOption[] = [
  { label: '降 S', value: 'S' },
  { label: '降 O', value: 'O' },
  { label: '降 D', value: 'D' },
  { label: '多项', value: 'COMBO' }
]

export const O_EVIDENCE_OPTIONS: WideOption[] = [
  { label: '本设备台账', value: 'LEDGER' },
  { label: '同类设备统计', value: 'PEER' },
  { label: '厂家寿命数据', value: 'VENDOR' },
  { label: '专家估计', value: 'EXPERT' }
]

const RISK_LABELS: Record<string, string> = { EXTREME: '极高', HIGH: '高', MEDIUM: '中', LOW: '低' }
const PRIORITY_LABELS: Record<string, string> = {
  URGENT: '紧急',
  PLAN: '计划',
  EVAL: '评估',
  ROUTINE: '常规'
}
const STATUS_LABELS: Record<string, string> = {
  DRAFT: '草稿',
  PENDING: '待评审',
  APPROVED: '已批准',
  RETURNED: '已退回',
  DISABLED: '已停用'
}

function lookup(labels: Record<string, string>) {
  return (value: unknown) => (value === null || value === undefined ? '' : labels[String(value)] ?? String(value))
}

function toNumber(value: unknown): number | null {
  if (value === null || value === undefined || value === '') {
    return null
  }
  const num = Number(value)
  return Number.isFinite(num) ? num : null
}

/** 复评必须建立在"措施验证日期"之上（BR-6.2.12）；未填日期时复评列不可编辑 */
function retestEditable(row: Record<string, any>): boolean {
  const value = row.measureVerifiedDate
  return value !== null && value !== undefined && String(value).trim() !== ''
}

/** 风险降低率展示：负数为错误、<30% 提示措施效果有限（BR-6.1.5 / FR-3.7） */
function formatReduceRate(value: unknown, row: Record<string, any>): string {
  const s = toNumber(row.s)
  const o = toNumber(row.o)
  const d = toNumber(row.d)
  const rs = toNumber(row.retestS)
  const ro = toNumber(row.retestO)
  const rd = toNumber(row.retestD)
  const hasRetest = rs !== null || ro !== null || rd !== null
  let rate: number | null
  if (hasRetest) {
    if (rs === null || ro === null || rd === null || s === null || o === null || d === null) {
      return ''
    }
    const rpn = s * o * d
    if (rpn <= 0) {
      return ''
    }
    rate = 1 - (rs * ro * rd) / rpn
  } else {
    rate = toNumber(value)
  }
  if (rate === null) {
    return ''
  }
  const pct = (rate * 100).toFixed(2).replace(/\.?0+$/, '')
  if (rate < 0) {
    return `${pct}%（评分或措施有误）`
  }
  if (rate < 0.3) {
    return `${pct}%（措施效果有限）`
  }
  return `${pct}%`
}

function retestRpnText(value: unknown, row: Record<string, any>): string {
  const rs = toNumber(row.retestS)
  const ro = toNumber(row.retestO)
  const rd = toNumber(row.retestD)
  if (rs !== null && ro !== null && rd !== null) {
    return String(rs * ro * rd)
  }
  return value === null || value === undefined ? '' : String(value)
}

export const FMEA_COLUMNS: WideColumn[] = [
  { field: 'fmNo', title: 'FMEA编号', width: 100, fixed: 'left', readonly: true },
  { field: 'equipmentId', title: '设备编号', width: 118, fixed: 'left', readonly: true },
  {
    field: 'componentId',
    title: '部件',
    width: 168,
    fixed: 'left',
    editor: 'select',
    pasteable: false
  },
  { field: 'functionDesc', title: '功能', width: 180 },
  { field: 'perfStd', title: '性能标准', width: 180 },
  { field: 'functionFailure', title: '功能失效', width: 160 },
  { field: 'failureMode', title: '失效模式', width: 160 },
  { field: 'failureCause', title: '失效原因/机理', width: 180 },
  { field: 'localEffect', title: '局部影响', width: 160 },
  { field: 'finalEffect', title: '最终影响', width: 160 },
  {
    field: 'severeConsequence',
    title: '严重后果',
    width: 96,
    align: 'center',
    editor: 'select',
    options: SEVERE_CONSEQUENCE_OPTIONS,
    pasteable: false
  },
  { field: 'prevention', title: '现有预防措施', width: 170 },
  { field: 'detection', title: '现有探测措施', width: 170 },
  { field: 's', title: 'S', width: 60, align: 'center', editor: 'number', min: 1, max: 10 },
  { field: 'o', title: 'O', width: 60, align: 'center', editor: 'number', min: 1, max: 10 },
  { field: 'd', title: 'D', width: 60, align: 'center', editor: 'number', min: 1, max: 10 },
  { field: 'rpn', title: 'RPN', width: 76, align: 'center', readonly: true },
  {
    field: 'riskLevel',
    title: '风险等级',
    width: 92,
    align: 'center',
    readonly: true,
    formatter: lookup(RISK_LABELS)
  },
  {
    field: 'needRcm',
    title: '需RCM',
    width: 78,
    align: 'center',
    readonly: true,
    formatter: (value) => (value === 'Y' ? '是' : value === 'N' ? '否' : '')
  },
  {
    field: 'actionPriority',
    title: '行动优先级',
    width: 96,
    align: 'center',
    readonly: true,
    formatter: lookup(PRIORITY_LABELS)
  },
  { field: 'scoreBasis', title: '评分及数据依据', width: 200 },
  {
    field: 'oEvidence',
    title: 'O取证来源',
    width: 118,
    editor: 'select',
    options: O_EVIDENCE_OPTIONS,
    pasteable: false
  },
  { field: 'measure', title: '建议改进/维护措施', width: 200 },
  {
    field: 'measureTarget',
    title: '目标降项',
    width: 92,
    align: 'center',
    editor: 'select',
    options: MEASURE_TARGET_OPTIONS,
    pasteable: false
  },
  { field: 'targetScore', title: '目标分值', width: 84, align: 'center', editor: 'number', min: 1, max: 10 },
  { field: 'deptId', title: '责任部门ID', width: 94, align: 'center', editor: 'number' },
  { field: 'planDate', title: '计划完成日', width: 118, align: 'center', editor: 'date' },
  { field: 'retestS', title: '复评S', width: 74, align: 'center', editor: 'number', min: 1, max: 10, editable: retestEditable },
  { field: 'retestO', title: '复评O', width: 74, align: 'center', editor: 'number', min: 1, max: 10, editable: retestEditable },
  { field: 'retestD', title: '复评D', width: 74, align: 'center', editor: 'number', min: 1, max: 10, editable: retestEditable },
  {
    field: 'retestRpn',
    title: '复评RPN',
    width: 86,
    align: 'center',
    fixed: 'right',
    readonly: true,
    formatter: retestRpnText
  },
  {
    field: 'reduceRate',
    title: '风险降低率',
    width: 150,
    align: 'center',
    fixed: 'right',
    readonly: true,
    formatter: formatReduceRate
  },
  { field: 'measureVerifiedDate', title: '措施验证日期', width: 118, align: 'center', editor: 'date' },
  { field: 'conclusion', title: '处置结论/不安排理由', width: 200 },
  { field: 'rcmNo', title: '关联RCM编号', width: 110, fixed: 'right', readonly: true },
  {
    field: 'status',
    title: '状态',
    width: 86,
    align: 'center',
    fixed: 'right',
    readonly: true,
    formatter: lookup(STATUS_LABELS)
  }
]

/** 前端必填（格式层）：与后端 requireBasics + 01 §7.2.3 的「必填」一致 */
export const REQUIRED_FIELDS: { field: string; label: string }[] = [
  { field: 'componentId', label: '部件' },
  { field: 'functionDesc', label: '功能' },
  { field: 'perfStd', label: '性能标准' },
  { field: 'functionFailure', label: '功能失效' },
  { field: 'failureMode', label: '失效模式' },
  { field: 'failureCause', label: '失效原因/机理' },
  { field: 'localEffect', label: '局部影响' },
  { field: 'finalEffect', label: '最终影响' },
  { field: 'prevention', label: '现有预防措施' },
  { field: 'detection', label: '现有探测措施' },
  { field: 's', label: 'S' },
  { field: 'o', label: 'O' },
  { field: 'd', label: 'D' }
]

/** 保存时回传的字段白名单：计算列一律不传，避免与后端计算冲突 */
export const EDITABLE_FIELDS: string[] = [
  'functionDesc',
  'perfStd',
  'functionFailure',
  'failureMode',
  'failureCause',
  'localEffect',
  'finalEffect',
  'severeConsequence',
  'prevention',
  'detection',
  's',
  'o',
  'd',
  'scoreBasis',
  'oEvidence',
  'measure',
  'measureTarget',
  'targetScore',
  'deptId',
  'planDate',
  'retestS',
  'retestO',
  'retestD',
  'measureVerifiedDate',
  'conclusion',
  'criteriaVersion'
]

export const NUMBER_FIELDS = new Set(['s', 'o', 'd', 'targetScore', 'deptId', 'retestS', 'retestO', 'retestD'])

export const DATE_FIELDS = new Set(['planDate', 'measureVerifiedDate'])

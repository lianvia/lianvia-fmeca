import type { WideColumn, WideOption } from '@/components/WideTable/types'

/**
 * 功能与 FMEA 列定义（精简版：只展示到「O取证来源」）。
 *
 * 用户反馈：O取证来源之后的措施/复评/闭环字段在该界面不需要。
 * - 界面列只保留「功能链 + 评分链 + 评分依据 + O取证来源」；
 * - EDITABLE_FIELDS 仍保留全部历史字段，保存时原值回传，
 *   避免后端 applyEditable 把历史数据清空；后端 SAVE/SUBMIT 校验链不变；
 * - 计算列（RPN / 风险等级 / 需 RCM / 行动优先级）一律 readonly，
 *   既不接受编辑也不参与粘贴，保存后由后端回传刷新。
 */

export const SEVERE_CONSEQUENCE_OPTIONS: WideOption[] = [
  { label: '是', value: 'Y' },
  { label: '否', value: 'N' },
  { label: '待确认', value: 'TBC' }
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
export const STATUS_LABELS: Record<string, string> = {
  DRAFT: '草稿',
  PENDING: '待评审',
  APPROVED: '已批准',
  RETURNED: '已退回',
  DISABLED: '已停用'
}

function lookup(labels: Record<string, string>) {
  return (value: unknown) => (value === null || value === undefined ? '' : labels[String(value)] ?? String(value))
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

/**
 * 保存时回传的字段白名单：计算列一律不传，避免与后端计算冲突。
 * 注意：此处保留界面已隐藏的历史字段（措施/复评/闭环），
 * 因为后端 applyEditable 整体覆盖——不传会把库里已有数据清空。
 */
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

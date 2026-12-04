import { http } from './http'

/**
 * RCM 决策与策略（M3-03/04/05）。
 *
 * - 一条 FMEA 失效模式对应一条 RCM（uk_rcm_fm）；
 * - 7 步向导分步保存（step 1~7），提交时后端全量校验（VALIDATION_FAILED + 违规项）；
 * - 策略从 RCM 派生，周期调整必须写理由并留痕（strategy_cycle_hist）。
 */

export interface RcmDecision {
  id: number
  rcmNo: string
  fmId: number
  fmNo: string
  equipmentId: number
  componentId: number | null
  funcStdSnapshot: string
  failureModeSnapshot: string
  /** HIDDEN/SAFETY/ENV/OPS/QUALITY/NON_OPS/COMBO，TBC=待决策 */
  consequenceType: string
  safetyEnvConsequence: string
  hiddenFunction: string
  detectableSign: string
  pfInterval: string
  pfBasis: string
  stateTaskApplicable: string
  stateTaskDesc: string | null
  restoreTaskApplicable: string
  restoreTaskDesc: string | null
  replaceTaskApplicable: string
  replaceTaskDesc: string | null
  hiddenTestReq: string | null
  noTaskDisposal: string | null
  finalStrategy: string
  strategyBasis: string
  initCycle: string
  cycleBasis: string
  verifyMetric: string
  reviewResult?: string | null
  status: string
  rev: number
  createdBy?: number
}

/** 9 项策略字典（FR-4.6） */
export const RCM_STRATEGY_OPTIONS = [
  { value: 'STATE_MON', label: '状态监测' },
  { value: 'PERIODIC_INSPECT', label: '定期检查' },
  { value: 'PERIODIC_RESTORE', label: '定期恢复' },
  { value: 'PERIODIC_REPLACE', label: '定期更换' },
  { value: 'HIDDEN_TEST', label: '隐蔽功能测试' },
  { value: 'RUN_TO_FAIL', label: '故障后维修' },
  { value: 'DESIGN_CHANGE', label: '设计改进' },
  { value: 'COMBO', label: '组合策略' },
  { value: 'TO_REVIEW', label: '待评审' }
]

export const CONSEQUENCE_OPTIONS = [
  { value: 'HIDDEN', label: '隐蔽' },
  { value: 'SAFETY', label: '安全' },
  { value: 'ENV', label: '环境' },
  { value: 'OPS', label: '运行' },
  { value: 'QUALITY', label: '质量' },
  { value: 'NON_OPS', label: '非运行' },
  { value: 'COMBO', label: '组合' }
]

export const YNTBC_OPTIONS = [
  { value: 'Y', label: '是' },
  { value: 'N', label: '否' },
  { value: 'TBC', label: '待确认' }
]

export const YNVFY_OPTIONS = [
  { value: 'Y', label: '是' },
  { value: 'N', label: '否' },
  { value: 'VFY', label: '待验证' }
]

export const STRATEGY_STATUS_TEXT: Record<string, string> = {
  DRAFT: '草稿',
  PENDING: '待评审',
  APPROVED: '已批准',
  RETURNED: '已退回',
  DISABLED: '已停用'
}

export function listRcm(equipmentId?: number, status?: string): Promise<RcmDecision[]> {
  const q = new URLSearchParams()
  if (equipmentId) q.set('equipmentId', String(equipmentId))
  if (status) q.set('status', status)
  return http.get<RcmDecision[]>(`/rcm/decisions${q.toString() ? '?' + q.toString() : ''}`)
}

export function getRcm(id: number): Promise<RcmDecision> {
  return http.get<RcmDecision>(`/rcm/decisions/${id}`)
}

export function createRcmFromFm(fmId: number): Promise<RcmDecision> {
  return http.post<RcmDecision>(`/rcm/decisions/from-fm/${fmId}`, {})
}

/** 7 步向导分步保存（step 1~7） */
export function saveRcmStep(id: number, step: number, patch: Partial<RcmDecision>): Promise<RcmDecision> {
  return http.put<RcmDecision>(`/rcm/decisions/${id}/step/${step}`, patch)
}

export function submitRcm(id: number): Promise<RcmDecision> {
  return http.post<RcmDecision>(`/rcm/decisions/${id}/submit`)
}

/** 一键完成（M7）：跳过 PENDING，仍跑 7 步完整性校验 */
export function finishRcm(id: number): Promise<RcmDecision> {
  return http.post<RcmDecision>(`/rcm/decisions/${id}/finish`)
}

export function approveRcm(id: number): Promise<RcmDecision> {
  return http.post<RcmDecision>(`/rcm/decisions/${id}/approve`)
}

export function rejectRcm(id: number, reason: string): Promise<RcmDecision> {
  return http.post<RcmDecision>(`/rcm/decisions/${id}/reject?reason=${encodeURIComponent(reason)}`)
}

export interface RcmTraceView {
  rcmId: number
  rcmNo: string
  status: string
  fmId: number
  fmNo: string
  fmStatus: string | null
  failureMode: string
  funcStd: string
  d: number | null
  strategyCount: number
  strategies: string[]
  taskCount: number
}

export function traceRcm(id: number): Promise<RcmTraceView> {
  return http.get<RcmTraceView>(`/rcm/decisions/${id}/trace`)
}

// ---------------------------------------------------------------- 策略与周期

export interface RcmStrategy {
  id: number
  stNo: string
  rcmId: number
  rcmNo: string
  fmNo: string
  equipmentId: number
  taskType: string
  taskName: string
  targetPoint: string
  applicable: string
  effectiveBasis: string
  cycleUnit: string
  cycleValue: number
  meterSource?: string | null
  meterValue?: number | null
  cycleBasis: string
  pfInterval: string
  warnWindowEnough: string
  pilotCycle?: number | null
  verifyMetric: string
  verifyTarget: string
  verifyResult?: string | null
  adjustedCycle?: number | null
  postId?: number | null
  approverId?: number | null
  approveDate?: string | null
  status: string
  remark?: string | null
  rev: number
}

export const TASK_TYPE_OPTIONS = [
  { value: 'STATE_MON', label: '状态监测' },
  { value: 'PERIODIC_INSPECT', label: '定期检查' },
  { value: 'PERIODIC_RESTORE', label: '定期恢复' },
  { value: 'PERIODIC_REPLACE', label: '定期更换' },
  { value: 'FUNCTION_TEST', label: '功能测试' },
  { value: 'LUBE', label: '润滑' },
  { value: 'MODIFY', label: '改进' },
  { value: 'RUN_TO_FAIL', label: '故障后维修' }
]

export const CYCLE_UNIT_OPTIONS = [
  { value: 'SHIFT', label: '班' },
  { value: 'DAY', label: '天' },
  { value: 'WEEK', label: '周' },
  { value: 'MONTH', label: '月' },
  { value: 'QUARTER', label: '季' },
  { value: 'YEAR', label: '年' },
  { value: 'RUN_HOUR', label: '运行小时' },
  { value: 'CYCLE_COUNT', label: '循环次数' },
  { value: 'EVENT', label: '事件触发' },
  { value: 'STATE', label: '状态触发' }
]

/** 需要计量来源 + 当前累计值的周期单位（FR-5.2） */
export const METER_UNITS = ['RUN_HOUR', 'CYCLE_COUNT', 'EVENT', 'STATE']

export function listStrategy(rcmId?: number, status?: string): Promise<RcmStrategy[]> {
  const q = new URLSearchParams()
  if (rcmId) q.set('rcmId', String(rcmId))
  if (status) q.set('status', status)
  return http.get<RcmStrategy[]>(`/rcm/strategies${q.toString() ? '?' + q.toString() : ''}`)
}

export function createStrategyFromRcm(rcmId: number, body: Partial<RcmStrategy>): Promise<RcmStrategy> {
  return http.post<RcmStrategy>(`/rcm/strategies/from-rcm/${rcmId}`, body)
}

export function updateStrategy(id: number, body: Partial<RcmStrategy>): Promise<RcmStrategy> {
  return http.put<RcmStrategy>(`/rcm/strategies/${id}`, body)
}

export function adjustStrategyCycle(id: number, newCycle: number, reason: string, source?: string): Promise<RcmStrategy> {
  const q = `?newCycle=${newCycle}&reason=${encodeURIComponent(reason)}&source=${source ?? 'MANUAL'}`
  return http.post<RcmStrategy>(`/rcm/strategies/${id}/cycle${q}`)
}

export interface StrategyCycleHist {
  id: number
  strategyId: number
  oldCycle: number | null
  newCycle: number
  cycleUnit: string
  reason: string
  source: string
  changedAt: string
}

export function strategyCycleHistory(id: number): Promise<StrategyCycleHist[]> {
  return http.get<StrategyCycleHist[]>(`/rcm/strategies/${id}/cycle-history`)
}

export function submitStrategy(id: number): Promise<RcmStrategy> {
  return http.post<RcmStrategy>(`/rcm/strategies/${id}/submit`)
}

/** 一键完成策略（M7）：跳过 PENDING，仍跑周期依据校验 */
export function finishStrategy(id: number): Promise<RcmStrategy> {
  return http.post<RcmStrategy>(`/rcm/strategies/${id}/finish`)
}

export function approveStrategy(id: number): Promise<RcmStrategy> {
  return http.post<RcmStrategy>(`/rcm/strategies/${id}/approve`)
}

export function rejectStrategy(id: number, reason: string): Promise<RcmStrategy> {
  return http.post<RcmStrategy>(`/rcm/strategies/${id}/reject?reason=${encodeURIComponent(reason)}`)
}

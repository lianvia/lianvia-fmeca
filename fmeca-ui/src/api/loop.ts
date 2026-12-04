import { http } from './http'

/** 试运行与数据闭环（M6）：试运行记录 + 按策略命中率 + 回审待办 */

export interface TrTrial {
  id?: number
  recordNo?: string
  equipmentId: number
  fmNo?: string | null
  rcmNo?: string | null
  stNo?: string | null
  docNo?: string | null
  recordType: string
  recordDate: string
  runHours?: number | null
  conditionDesc?: string | null
  phenomenon?: string | null
  measureValue?: number | null
  measureUnit?: string | null
  warnLeadTime?: string | null
  faultImpact?: string | null
  rootCause?: string | null
  actionTaken?: string | null
  hitFlag?: number | null
  manHours?: number | null
  cost?: number | null
  sourceRef?: string | null
  reviewerId?: number | null
  writebackConclusion?: string | null
  reviewDate?: string | null
  createdAt?: string
}

export const TRIAL_TYPE_TEXT: Record<string, string> = {
  PILOT: '试点运行',
  FAULT: '故障记录',
  TREND: '趋势观察',
  VERIFY: '验证测试',
  MANHOUR: '工时标定',
  FALSE_ALARM: '误报记录',
  MISS: '漏检记录',
  CYCLE_REVIEW: '周期复审'
}

export interface TrialStats {
  stNo: string
  totalRecords: number
  executed: number
  hit: number
  notHit: number
  falseAlarmCount: number
  missCount: number
  detectRate: string | number | null
  falseAlarmRate: string | number | null
  missRate: string | number | null
}

export function listTrials(params?: { equipmentId?: number; stNo?: string; recordType?: string }): Promise<TrTrial[]> {
  const q = new URLSearchParams()
  if (params?.equipmentId) q.set('equipmentId', String(params.equipmentId))
  if (params?.stNo) q.set('stNo', params.stNo)
  if (params?.recordType) q.set('recordType', params.recordType)
  return http.get<TrTrial[]>(`/loop/trial/list${q.toString() ? '?' + q.toString() : ''}`)
}

export function createTrial(body: TrTrial): Promise<TrTrial> {
  return http.post<TrTrial>('/loop/trial', body)
}

export function updateTrial(id: number, body: TrTrial): Promise<TrTrial> {
  return http.put<TrTrial>(`/loop/trial/${id}`, body)
}

export function deleteTrial(id: number): Promise<void> {
  return http.del<void>(`/loop/trial/${id}`)
}

export function trialStats(stNo: string): Promise<TrialStats> {
  return http.get<TrialStats>(`/loop/trial/stats?stNo=${encodeURIComponent(stNo)}`)
}

export function trialDue(days?: number): Promise<TrTrial[]> {
  return http.get<TrTrial[]>(`/loop/trial/due${days ? `?days=${days}` : ''}`)
}

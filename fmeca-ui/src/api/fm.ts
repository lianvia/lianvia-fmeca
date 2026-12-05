import { http } from './http'
import type { PageResult } from './md'

/**
 * 功能与 FMEA（fm_record）。
 * rpn / retest_rpn 是数据库生成列，riskLevel / needRcm / actionPriority / highSeverity
 * 由后端计算，前端只读回填，保存时**不传**这些字段。
 */
export interface FmRecord {
  id: number
  fmNo: string
  equipmentId: number
  componentId: number
  functionDesc: string
  perfStd: string
  functionFailure: string
  failureMode: string
  failureCause: string
  localEffect: string
  finalEffect: string
  severeConsequence: string
  prevention: string
  detection: string
  s: number | null
  o: number | null
  d: number | null
  rpn: number | null
  riskLevel: string | null
  needRcm: string | null
  actionPriority: string | null
  highSeverity: number
  scoreBasis: string | null
  oEvidence: string | null
  measure: string | null
  measureTarget: string | null
  targetScore: number | null
  deptId: number | null
  planDate: string | null
  retestS: number | null
  retestO: number | null
  retestD: number | null
  retestRpn: number | null
  reduceRate: number | null
  measureVerifiedDate: string | null
  conclusion: string | null
  rcmNo: string | null
  criteriaVersion: string | null
  status: string
  rev: number
  reviewRequired?: number
  returnReason?: string | null
}

/** 列表筛选参数（M2-09） */
export interface FmListParams {
  equipmentId?: number | null
  componentId?: number | null
  riskLevel?: string
  needRcm?: string
  status?: string
  keyword?: string
}

function queryString(params: FmListParams): string {
  const search = new URLSearchParams()
  for (const [key, value] of Object.entries(params)) {
    if (value === undefined || value === null || value === '') {
      continue
    }
    search.append(key, String(value))
  }
  const text = search.toString()
  return text ? `?${text}` : ''
}

/** 列表（不分页）：按"高严重度优先"排序，前端按设备分组折叠 */
export function listRecords(params: FmListParams): Promise<FmRecord[]> {
  return http.get<FmRecord[]>(`/fm/records/list${queryString(params)}`)
}

/** 分页列表：FMEA 录入页默认按设备加载本页数据（后端 /fm/records/page） */
export function pageRecords(params: FmListParams & { current?: number; size?: number }): Promise<PageResult<FmRecord>> {
  return http.get<PageResult<FmRecord>>(`/fm/records/page${queryString(params)}`)
}

/** 导出当前筛选结果为 Excel */
export function exportRecords(params: FmListParams): Promise<Blob> {
  return http.download(`/fm/records/export${queryString(params)}`)
}

/** 写接口只收业务字段；计算列与编号由后端维护 */
export type FmPayload = Record<string, unknown>

export function listByEquipment(equipmentId: number): Promise<FmRecord[]> {
  return http.get<FmRecord[]>(`/fm/records/by-equipment/${equipmentId}`)
}

export function createRecord(body: FmPayload): Promise<FmRecord> {
  return http.post<FmRecord>('/fm/records', body)
}

export function updateRecord(id: number, body: FmPayload): Promise<FmRecord> {
  return http.put<FmRecord>(`/fm/records/${id}`, body)
}

/** 逻辑删除（后端 @TableLogic），库内数据保留 */
export function deleteRecord(id: number): Promise<void> {
  return http.del<void>(`/fm/records/${id}`)
}

// ---------------------------------------------------------------- 状态流转（M2-08）
// 草稿 → 待评审 → 已批准；已退回可再次提交，已批准走修订回到草稿（rev+1）

/** 提交评审：DRAFT/RETURNED → PENDING，提交前跑 SAVE + SUBMIT 校验 */
export function submitRecord(id: number): Promise<FmRecord> {
  return http.post<FmRecord>(`/fm/records/${id}/submit`)
}

/** 一键完成（M7）：DRAFT/RETURNED → APPROVED，跳过 PENDING，仍跑全部校验 */
export function finishRecord(id: number): Promise<FmRecord> {
  return http.post<FmRecord>(`/fm/records/${id}/finish`)
}

/** 批准：PENDING → APPROVED（编制人不能批准自己编制的记录） */
export function approveRecord(id: number): Promise<FmRecord> {
  return http.post<FmRecord>(`/fm/records/${id}/approve`)
}

/** 退回：PENDING → RETURNED，理由必填 */
export function rejectRecord(id: number, reason: string): Promise<FmRecord> {
  return http.post<FmRecord>(`/fm/records/${id}/reject`, { reason })
}

/** 修订：APPROVED → DRAFT（rev+1，置待复核标记） */
export function reviseRecord(id: number): Promise<FmRecord> {
  return http.post<FmRecord>(`/fm/records/${id}/revise`)
}

/** 评分记录（M2-06）：每次打分一条，含评分人、依据与判据版本 */
export interface FmScore {
  id: number
  fmId: number
  /** 1 首次 / 2 复评 */
  scoreRound: number
  scorerId: number
  s: number
  o: number
  d: number
  basis: string
  criteriaVersion: string
  discussion?: string
  scoredAt: string
}

export function listScores(fmId: number): Promise<FmScore[]> {
  return http.get<FmScore[]>(`/fm/records/${fmId}/scores`)
}

/** 某设备下每条 FMEA 的评分记录数（fmId → 条数），双人打分提示用 */
export function scoreCounts(equipmentId: number): Promise<Record<string, number>> {
  return http.get<Record<string, number>>(`/fm/records/by-equipment/${equipmentId}/score-counts`)
}

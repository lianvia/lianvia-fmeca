import { http } from './http'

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

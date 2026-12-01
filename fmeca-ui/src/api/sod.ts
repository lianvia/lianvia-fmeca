import { http } from './http'

/** S/O/D 判据（sod_criteria，全局表；判据文本为企标，只读） */
export interface SodCriteria {
  id: number
  versionId: number
  /** S 严重度 / O 频度 / D 探测度 */
  kind: 'S' | 'O' | 'D'
  score: number
  levelName: string
  /** 处置要求（O 为定量参考，D 为 P-F 间隔关系） */
  actionReq?: string
  /** 判定标准 */
  criteria: string
  /** 典型设备场景 */
  example?: string
  /** 取证要求 */
  evidenceReq?: string
}

export interface SodVersion {
  id: number
  version: string
  effectiveDate?: string
  isActive?: number
  changeNote?: string
}

export interface SodRule {
  id: number
  versionId: number
  ruleNo: string
  topic: string
  appliesTo?: string
  requirement: string
  commonError?: string
  enforcement?: string
}

export function listCriteria(kind?: 'S' | 'O' | 'D'): Promise<SodCriteria[]> {
  return http.get<SodCriteria[]>(`/sod/criteria${kind ? `?kind=${kind}` : ''}`)
}

export function activeVersion(): Promise<SodVersion> {
  return http.get<SodVersion>('/sod/versions/active')
}

/** 打分纪律 R1~R14 */
export function listRules(): Promise<SodRule[]> {
  return http.get<SodRule[]>('/sod/rules')
}

import { http } from './http'

/** 模板库与套用（M6）：模板包查询 + 套用向导 + 留痕 */

export interface TplPackage {
  id: number
  tplNo: string
  tplName: string
  eqCategory: string | null
  eqModel: string | null
  version: string
  status: string
  sourceDoc: string | null
  itemFmeaCnt: number
  itemStdCnt: number
}

export interface TplPreview {
  tplNo: string
  tplVersion: string
  fmeaCount: number
  stdByType: Record<string, number>
  needReplaceCnt: number
  unresolved: Array<{ stdType: string; seqNo: number; itemName: string; field: string; vars: string[] }>
  needScoreBasisCnt: number
}

export interface TplApplyResult {
  applyLogId: number
  fmNos: string[]
  docs: Array<{ docNo: string; docType: string; items: number }>
  needScoreBasisCnt: number
  needReplaceCnt: number
  unresolved: Array<{ stdType: string; seqNo: number; itemName: string; field: string; vars: string[] }>
}

export interface TplApplyLog {
  id: number
  packageId: number
  tplVersion: string
  equipmentId: number
  appliedAt: string
  appliedBy: number
  generatedJson: string | null
  needReplaceCnt: number
  status: string
}

export function listPackages(params?: { status?: string; eqCategory?: string }): Promise<TplPackage[]> {
  const q = new URLSearchParams()
  if (params?.status) q.set('status', params.status)
  if (params?.eqCategory) q.set('eqCategory', params.eqCategory)
  return http.get<TplPackage[]>(`/tpl/packages${q.toString() ? '?' + q.toString() : ''}`)
}

export function getPackage(id: number): Promise<TplPackage> {
  return http.get<TplPackage>(`/tpl/packages/${id}`)
}

export function previewApply(body: { packageId: number; equipmentId: number; componentId?: number | null; vars?: Record<string, string> }): Promise<TplPreview> {
  return http.post<TplPreview>('/tpl/apply/preview', body)
}

export function applyTpl(body: { packageId: number; equipmentId: number; componentId?: number | null; vars?: Record<string, string> }): Promise<TplApplyResult> {
  return http.post<TplApplyResult>('/tpl/apply', body)
}

export function applyLogs(equipmentId?: number): Promise<TplApplyLog[]> {
  const q = equipmentId ? `?equipmentId=${equipmentId}` : ''
  return http.get<TplApplyLog[]>(`/tpl/apply/logs${q}`)
}

export function settleApplyLog(id: number, action: 'CONFIRMED' | 'ABANDONED'): Promise<TplApplyLog> {
  return http.post<TplApplyLog>(`/tpl/apply/logs/${id}/settle?action=${action}`, {})
}

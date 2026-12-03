import { http } from './http'

/** 发布批次（M4）：检查、会签、问题、统计与门禁 */

export interface ReleaseBatch {
  id: number
  batchNo: string
  batchName: string
  scopeJson: string
  statsJson: string | null
  status: string
  conclusion: string | null
  conclusionNote: string | null
  finalApproverId: number | null
  approveDate: string | null
  controlledLocation: string | null
  remark: string | null
  rev: number
  createdBy?: number
}

export interface ReleaseDoc {
  id: number
  batchId: number
  docNo: string
  docType: string
  version: string
  snapshotId: number | null
}

export interface CheckItem {
  id: number
  batchId: number
  itemNo: number
  itemName: string
  judgeStd: string
  result: string
  evidence: string | null
  ownerId: number | null
  checkedDate: string | null
}

export interface ApprovalItem {
  id: number
  batchId: number
  seqNo: number
  discipline: string
  approverId: number | null
  opinion: string | null
  result: string
  decidedAt: string | null
}

export interface IssueItem {
  id: number
  batchId: number | null
  issueNo: string
  issueDesc: string
  impact: string
  ownerId: number | null
  status: string
  closeEvidence: string | null
  closeDate: string | null
  acceptedBy: number | null
  reviewDate: string | null
}

export interface GateViolation {
  code: string
  field: string | null
  message: string
  action: string
}

export const BATCH_STATUS_TEXT: Record<string, string> = {
  DRAFT: '草稿',
  SIGNING: '会签中',
  APPROVING: '审批中',
  RELEASED: '已发布',
  RETURNED: '已退回'
}

export const DISCIPLINE_TEXT: Record<string, string> = {
  EQUIP: '设备工程',
  MAINTAIN: '维修',
  PRODUCTION: '生产',
  PROCESS: '工艺',
  QUALITY: '质量',
  SAFETY: '安全环境',
  FINAL: '最终批准'
}

export const RESULT_TEXT: Record<string, string> = {
  TBC: '待检查',
  PASS: '通过',
  FAIL: '不通过',
  NA: '不适用',
  PASS_COND: '有条件通过',
  REJECT: '不通过'
}

export const ISSUE_STATUS_TEXT: Record<string, string> = {
  OPEN: '未关闭',
  FIXING: '整改中',
  CLOSED: '已关闭',
  RISK_ACCEPTED: '接受风险'
}

export function listBatches(status?: string): Promise<ReleaseBatch[]> {
  return http.get<ReleaseBatch[]>(`/release/batches${status ? '?status=' + encodeURIComponent(status) : ''}`)
}

export function getBatch(id: number): Promise<ReleaseBatch> {
  return http.get<ReleaseBatch>(`/release/batches/${id}`)
}

export function createBatch(batchName: string): Promise<ReleaseBatch> {
  return http.post<ReleaseBatch>(`/release/batches?batchName=${encodeURIComponent(batchName)}`)
}

export function batchDocs(batchId: number): Promise<ReleaseDoc[]> {
  return http.get<ReleaseDoc[]>(`/release/batches/${batchId}/docs`)
}

export function includeDoc(batchId: number, docNo: string): Promise<ReleaseDoc> {
  return http.post<ReleaseDoc>(`/release/batches/${batchId}/docs/${encodeURIComponent(docNo)}`)
}

export function removeDoc(batchId: number, docNo: string): Promise<void> {
  return http.del<void>(`/release/batches/${batchId}/docs/${encodeURIComponent(docNo)}`)
}

export function batchChecks(batchId: number): Promise<CheckItem[]> {
  return http.get<CheckItem[]>(`/release/batches/${batchId}/checks`)
}

export function saveCheck(batchId: number, checkId: number, result: string, evidence: string, ownerId?: number): Promise<CheckItem> {
  const q = new URLSearchParams({ result, evidence })
  if (ownerId) q.set('ownerId', String(ownerId))
  return http.put<CheckItem>(`/release/batches/${batchId}/checks/${checkId}?${q.toString()}`)
}

export function batchApprovals(batchId: number): Promise<ApprovalItem[]> {
  return http.get<ApprovalItem[]>(`/release/batches/${batchId}/approvals`)
}

export function saveApproval(batchId: number, discipline: string, result: string, approverId?: number, opinion?: string): Promise<ApprovalItem> {
  const q = new URLSearchParams({ discipline, result })
  if (approverId) q.set('approverId', String(approverId))
  if (opinion) q.set('opinion', opinion)
  return http.put<ApprovalItem>(`/release/batches/${batchId}/approvals?${q.toString()}`)
}

export function batchIssues(batchId: number): Promise<IssueItem[]> {
  return http.get<IssueItem[]>(`/release/batches/${batchId}/issues`)
}

export function allIssues(): Promise<IssueItem[]> {
  return http.get<IssueItem[]>('/release/issues')
}

export function createIssue(batchId: number, issueDesc: string, impact: string): Promise<IssueItem> {
  const q = new URLSearchParams({ issueDesc, impact })
  return http.post<IssueItem>(`/release/batches/${batchId}/issues?${q.toString()}`)
}

export function updateIssue(issueId: number, status: string, closeEvidence?: string, acceptedBy?: number, reviewDate?: string): Promise<IssueItem> {
  const q = new URLSearchParams({ status })
  if (closeEvidence) q.set('closeEvidence', closeEvidence)
  if (acceptedBy) q.set('acceptedBy', String(acceptedBy))
  if (reviewDate) q.set('reviewDate', reviewDate)
  return http.put<IssueItem>(`/release/issues/${issueId}?${q.toString()}`)
}

export function releaseStats(): Promise<Record<string, number>> {
  return http.get<Record<string, number>>('/release/stats')
}

export function batchGate(batchId: number): Promise<GateViolation[]> {
  return http.get<GateViolation[]>(`/release/batches/${batchId}/gate`)
}

export function toSigning(batchId: number): Promise<ReleaseBatch> {
  return http.post<ReleaseBatch>(`/release/batches/${batchId}/to-signing`)
}

export function toApproving(batchId: number): Promise<ReleaseBatch> {
  return http.post<ReleaseBatch>(`/release/batches/${batchId}/to-approving`)
}

export function approveBatch(batchId: number, controlledLocation: string): Promise<ReleaseBatch> {
  return http.post<ReleaseBatch>(`/release/batches/${batchId}/approve?controlledLocation=${encodeURIComponent(controlledLocation)}`)
}

export function rejectBatch(batchId: number, reason: string): Promise<ReleaseBatch> {
  return http.post<ReleaseBatch>(`/release/batches/${batchId}/reject?reason=${encodeURIComponent(reason)}`)
}

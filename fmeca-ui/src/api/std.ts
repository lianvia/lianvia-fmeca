import { http } from './http'

/** 维护标准（M4）：四类正文、SOP、快照与影响分析 */

export interface StdDoc {
  id: number
  docNo: string
  docType: 'INSPECT' | 'PATROL' | 'LUBE' | 'PM' | 'SOP' | 'ROUTE'
  equipmentId: number
  componentId: number | null
  title: string
  currentVersion: string
  status: string
  effectiveDate: string | null
  ownerPostId: number | null
  releasedInBatch: number | null
  supersededBy: string | null
  remark: string | null
  rev: number
  count?: number
}

export type StdItem = Record<string, any> & {
  id?: number
  docNo: string
  version: string
  seqNo?: number
}

export interface StdSop {
  id: number
  docNo: string
  version: string
  pmDocNo: string
  equipmentId: number
  sopTitle: string
  status: string
  isCurrent: number
  rev: number
  stepCount?: number
}

export type StdSopStep = Record<string, any> & {
  id?: number
  sopId?: number
  stepNo?: number
  docNo?: string
  version?: string
}

export interface StdSnapshot {
  id: number
  docNo: string
  docType: string
  version: string
  snapshotJson: string
  criteriaVersion: string
  thresholdVersion: string
  checksum: string
  releaseBatchId: number
  approvedBy: number
  approvedAt: string
  effectiveDate: string
  supersededByVersion: string | null
  supersededAt: string | null
}

export const STD_STATUS_TEXT: Record<string, string> = {
  DRAFT: '草稿',
  PENDING: '待评审',
  PUBLISHED: '已发布',
  RETURNED: '已退回',
  OBSOLETE: '已作废'
}

export const DOC_TYPE_TEXT: Record<string, string> = {
  INSPECT: '点检',
  PATROL: '巡检',
  LUBE: '润滑',
  PM: '保养',
  SOP: 'SOP',
  ROUTE: '巡检路线'
}

export function listStdDocs(params?: { equipmentId?: number; docType?: string; status?: string }): Promise<StdDoc[]> {
  const q = new URLSearchParams()
  if (params?.equipmentId) q.set('equipmentId', String(params.equipmentId))
  if (params?.docType) q.set('docType', params.docType)
  if (params?.status) q.set('status', params.status)
  return http.get<StdDoc[]>(`/std/docs${q.toString() ? '?' + q.toString() : ''}`)
}

export function getStdDoc(id: number): Promise<StdDoc> {
  return http.get<StdDoc>(`/std/docs/${id}`)
}

export function stdItems(docNo: string, version?: string): Promise<{ doc: StdDoc; rows: StdItem[] }> {
  const q = version ? `?version=${encodeURIComponent(version)}` : ''
  return http.get<{ doc: StdDoc; rows: StdItem[] }>(`/std/docs/no/${encodeURIComponent(docNo)}/items${q}`)
}

export function createStdFromStrategy(stId: number): Promise<StdDoc> {
  return http.post<StdDoc>(`/std/docs/from-strategy/${stId}`)
}

export function updateStdDoc(id: number, body: Partial<StdDoc>): Promise<StdDoc> {
  return http.put<StdDoc>(`/std/docs/${id}`, body)
}

export function submitStdDoc(id: number): Promise<StdDoc> {
  return http.post<StdDoc>(`/std/docs/${id}/submit`)
}

/** 一键完成标准（M7）：草稿 → 已发布，跳过 PENDING 与发布批次 */
export function finishStdDoc(id: number): Promise<StdDoc> {
  return http.post<StdDoc>(`/std/docs/${id}/finish`)
}

export function rejectStdDoc(id: number, reason: string): Promise<StdDoc> {
  return http.post<StdDoc>(`/std/docs/${id}/reject?reason=${encodeURIComponent(reason)}`)
}

export function reviseStdDoc(id: number): Promise<StdDoc> {
  return http.post<StdDoc>(`/std/docs/${id}/revise`)
}

export function obsoleteStdDoc(id: number): Promise<StdDoc> {
  return http.post<StdDoc>(`/std/docs/${id}/obsolete`)
}

/** docType → 正文接口路径 */
const ITEM_PATH: Record<string, string> = {
  INSPECT: 'inspection',
  PATROL: 'patrol',
  LUBE: 'lube',
  PM: 'pm'
}

export function saveStdItem(docType: string, row: StdItem): Promise<StdItem> {
  const path = ITEM_PATH[docType]
  if (!path) return Promise.reject(new Error(`不支持的标准类型：${docType}`))
  return http.post<StdItem>(`/std/${path}`, row)
}

export function deleteStdItem(docType: string, itemId: number): Promise<void> {
  return http.del<void>(`/std/${docType}/${itemId}`)
}

export function listSop(params?: { equipmentId?: number; status?: string }): Promise<StdSop[]> {
  const q = new URLSearchParams()
  if (params?.equipmentId) q.set('equipmentId', String(params.equipmentId))
  if (params?.status) q.set('status', params.status)
  return http.get<StdSop[]>(`/std/sop${q.toString() ? '?' + q.toString() : ''}`)
}

export function getSopSteps(sopId: number): Promise<StdSopStep[]> {
  return http.get<StdSopStep[]>(`/std/sop/${sopId}/steps`)
}

export function createSopFromPm(pmId: number): Promise<StdSop> {
  return http.post<StdSop>(`/std/sop/from-pm/${pmId}`)
}

export function addSopStep(sopId: number, body: Partial<StdSopStep>): Promise<StdSopStep> {
  return http.post<StdSopStep>(`/std/sop/${sopId}/steps`, body)
}

export function updateSopStep(sopId: number, stepNo: number, body: Partial<StdSopStep>): Promise<StdSopStep> {
  return http.put<StdSopStep>(`/std/sop/${sopId}/steps/${stepNo}`, body)
}

export function deleteSopStep(sopId: number, stepNo: number): Promise<void> {
  return http.del<void>(`/std/sop/${sopId}/steps/${stepNo}`)
}

/** 一键完成 SOP（M7）：草稿 → 已发布，跳过 PENDING */
export function finishSop(sopId: number): Promise<StdSop> {
  return http.post<StdSop>(`/std/sop/${sopId}/finish`)
}

export function submitSop(sopId: number): Promise<StdSop> {
  return http.post<StdSop>(`/std/sop/${sopId}/submit`)
}

export function listSnapshots(docNo: string, version?: string): Promise<StdSnapshot[]> {
  const q = new URLSearchParams({ docNo })
  if (version) q.set('version', version)
  return http.get<StdSnapshot[]>(`/std/snapshots?${q.toString()}`)
}

export function verifySnapshot(id: number): Promise<boolean> {
  return http.get<boolean>(`/std/snapshots/${id}/verify`)
}

export function impactAnalysis(params: { fmNo?: string; rcmNo?: string; stNo?: string }): Promise<Array<Record<string, any>>> {
  const q = new URLSearchParams()
  if (params.fmNo) q.set('fmNo', params.fmNo)
  if (params.rcmNo) q.set('rcmNo', params.rcmNo)
  if (params.stNo) q.set('stNo', params.stNo)
  return http.get<Array<Record<string, any>>>(`/std/impact?${q.toString()}`)
}

/** 四类标准正文编辑字段配置（抽屉动态渲染） */
export const ITEM_FIELDS: Record<string, Array<{ key: string; label: string; type?: 'text' | 'textarea' | 'number' | 'select'; options?: Array<{ value: string; label: string }>; required?: boolean; span?: number }>> = {
  INSPECT: [
    { key: 'itemName', label: '检查项目', required: true },
    { key: 'method', label: '检查方法/工具', required: true },
    { key: 'measurePos', label: '测量位置', required: true },
    { key: 'timing', label: '检查时机' },
    { key: 'cycleDesc', label: '频次/周期', required: true },
    { key: 'postId', label: '责任岗位 ID', type: 'number' },
    { key: 'judgeType', label: '判据类型', type: 'select', options: [{ value: 'NUMERIC', label: '数值型' }, { value: 'QUALITATIVE', label: '定性' }] },
    { key: 'lowerLimit', label: '下限', type: 'number' },
    { key: 'upperLimit', label: '上限', type: 'number' },
    { key: 'unit', label: '单位' },
    { key: 'judgeText', label: '合格标准/限值', type: 'textarea', required: true, span: 2 },
    { key: 'abnormal', label: '异常值/现象', type: 'textarea', span: 2 },
    { key: 'disposal', label: '异常处置/升级', type: 'textarea', required: true, span: 2 },
    { key: 'recordReq', label: '记录要求', required: true, span: 2 },
    { key: 'safetyNote', label: '安全注意事项', type: 'textarea', span: 2 },
    { key: 'sourceDoc', label: '标准来源/版本', required: true, span: 2 }
  ],
  PATROL: [
    { key: 'itemName', label: '巡检项目', required: true },
    { key: 'measurePoint', label: '测点/传感器', required: true },
    { key: 'method', label: '方法/工具', required: true },
    { key: 'runCondition', label: '运行工况' },
    { key: 'cycleDesc', label: '周期', required: true },
    { key: 'postId', label: '责任岗位 ID', type: 'number' },
    { key: 'normalLow', label: '正常下限', type: 'number' },
    { key: 'normalHigh', label: '正常上限', type: 'number' },
    { key: 'warnValue', label: '预警值', type: 'number' },
    { key: 'stopValue', label: '停机值', type: 'number' },
    { key: 'unit', label: '单位', required: true },
    { key: 'trendJudge', label: '趋势判断', type: 'textarea', span: 2 },
    { key: 'disposal', label: '异常处置/升级', type: 'textarea', required: true, span: 2 },
    { key: 'recordReq', label: '记录要求', required: true, span: 2 },
    { key: 'sourceDoc', label: '标准来源/版本', required: true, span: 2 }
  ],
  LUBE: [
    { key: 'lubeAttr', label: '润滑属性', type: 'select', options: [{ value: 'LUBE', label: '需润滑' }, { value: 'NO_OIL', label: '禁油' }, { value: 'MAINT_FREE', label: '免润滑' }, { value: 'TBC', label: '待确认' }] },
    { key: 'lubeMethod', label: '润滑方式', type: 'select', options: [{ value: 'GREASE', label: '脂' }, { value: 'OIL', label: '油' }, { value: 'OIL_BATH', label: '油浴' }, { value: 'SPLASH', label: '飞溅' }, { value: 'CENTRAL', label: '集中' }, { value: 'OTHER', label: '其他' }] },
    { key: 'lubePoint', label: '润滑点/位置' },
    { key: 'oilType', label: '油品/脂品' },
    { key: 'oilBrand', label: '牌号' },
    { key: 'oilSpec', label: '规格' },
    { key: 'firstFill', label: '首次加注量', type: 'number' },
    { key: 'refillCycle', label: '补油周期' },
    { key: 'refillQty', label: '补油量', type: 'number' },
    { key: 'refillUnit', label: '补油单位' },
    { key: 'refillMethod', label: '补油方法/工具' },
    { key: 'oilLevelStd', label: '油位/油膜标准', span: 2 },
    { key: 'changeCycle', label: '换油周期' },
    { key: 'changeQty', label: '换油量', type: 'number' },
    { key: 'changeMethod', label: '换油方法/工具' },
    { key: 'ownerId', label: '责任人 ID', type: 'number' },
    { key: 'disposal', label: '异常处置', type: 'textarea', span: 2 },
    { key: 'recordReq', label: '记录要求', span: 2 },
    { key: 'sourceDoc', label: '标准来源/版本', required: true, span: 2 }
  ],
  PM: [
    { key: 'taskType', label: '任务类型', required: true },
    { key: 'taskName', label: '任务名称', required: true },
    { key: 'taskContent', label: '任务内容', type: 'textarea', required: true, span: 2 },
    { key: 'triggerType', label: '触发方式', type: 'select', options: [{ value: 'TIME', label: '时间' }, { value: 'RUN_HOUR', label: '运行小时' }, { value: 'CYCLE_COUNT', label: '循环次数' }, { value: 'STATE', label: '状态' }] },
    { key: 'triggerValue', label: '周期值', type: 'number' },
    { key: 'triggerUnit', label: '周期单位' },
    { key: 'stopRequirement', label: '停机要求', type: 'select', options: [{ value: 'NONE', label: '不停机' }, { value: 'SHORT', label: '短停' }, { value: 'STOP', label: '需停机' }, { value: 'LOTO', label: '断电挂牌' }] },
    { key: 'postId', label: '责任岗位 ID', type: 'number' },
    { key: 'tools', label: '工具/材料' },
    { key: 'processParam', label: '工艺参数' },
    { key: 'qualityCheck', label: '质量检查', required: true, span: 2 },
    { key: 'acceptStd', label: '合格标准', required: true, span: 2 },
    { key: 'disposal', label: '异常处置', type: 'textarea', required: true, span: 2 },
    { key: 'safetyReq', label: '安全要求', type: 'textarea', required: true, span: 2 },
    { key: 'needSop', label: '是否需要 SOP', type: 'select', options: [{ value: 'Y', label: '是' }, { value: 'N', label: '否' }] },
    { key: 'sopDocNo', label: 'SOP 编号' },
    { key: 'recordReq', label: '记录要求', required: true, span: 2 },
    { key: 'sourceDoc', label: '标准来源/版本', required: true, span: 2 }
  ]
}

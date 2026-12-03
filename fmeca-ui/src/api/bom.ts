import { http } from './http'
import type { Component, Equipment } from './md'
import type { FmRecord } from './fm'

/** 工位（md_workshop nodeLevel=3，设备创建必选） */
export interface Workshop {
  id: number
  nodeCode: string
  nodeName: string
  nodeLevel: number
  parentId?: number
  enabled?: boolean
}

export function listStations(): Promise<Workshop[]> {
  return http.get<Workshop[]>('/md/workshop/list?nodeLevel=3')
}

/**
 * 设备 BOM 拆解（评审 v3.0 UI 设计 · B2）。
 *
 * 数据流：设备 → 系统（内置模板自动关联元件 / 自定义）→ 元件；
 * 从元件库（tpl_package TPL-CMP-*）套用元件时，后端自动为每条内置
 * 失效模式生成一条草稿 FMEA（含建议 S/O/D 与评分依据）。
 */

/** 内置系统模板（key → 名称 + 推荐元件清单） */
export interface SysTemplate {
  key: string
  name: string
  suggestions: string[]
  /** 展示用：推荐元件文案 */
  suggestionText: string
}

/** 元件库模板包（TPL-CMP-*，eq_category = 元件名） */
export interface LibPackage {
  id: number
  tplNo: string
  tplName: string
  /** 元件名，如"伺服电机" */
  eqCategory: string
  version: string
  status: string
  sourceType: string
  sourceDoc?: string
  itemFmeaCnt: number
}

/** 元件库失效模式（内置默认数据，查看弹窗用） */
export interface LibFmeaItem {
  id: number
  seqNo: number
  functionDesc: string
  perfStd: string
  functionFailure: string
  failureMode: string
  failureCause: string
  localEffect: string
  finalEffect: string
  severeConsequence: string
  prevention?: string
  detection?: string
  oEvidence?: string
  suggestS: number | null
  suggestO: number | null
  suggestD: number | null
  recStrategy?: string
  scoreHint?: string
  /** 内置 RCM 决策 JSON（7 步默认答案，M3-06；套用元件时生成 DRAFT 决策） */
  rcmDecisionJson?: string
}

/** BOM 树节点：系统 → 元件 */
export interface BomComponentNode {
  cmp: Component
  libCategory?: string
  fmeaCount: number
}

export interface BomSystemNode {
  id: number
  sysName: string
  tplKey?: string
  sortNo: number
  comps: BomComponentNode[]
}

export interface CreateSystemResult {
  system: { id: number; sysName: string; tplKey?: string }
  comps: Component[]
  fmeaCount: number
}

export interface DeleteResult {
  components: number
  fmeaRecords: number
}

export function listBomSystems(equipmentId: number): Promise<BomSystemNode[]> {
  return http.get<BomSystemNode[]>(`/md/bom/systems?equipmentId=${equipmentId}`)
}

export function createSystem(body: {
  equipmentId: number
  tplKey?: string
  sysName?: string
}): Promise<CreateSystemResult> {
  return http.post<CreateSystemResult>('/md/bom/systems', body)
}

export function deleteSystem(id: number): Promise<DeleteResult> {
  return http.del<DeleteResult>(`/md/bom/systems/${id}`)
}

export function addComponent(
  systemId: number,
  body: { category?: string; cmpName?: string; positionNo?: string }
): Promise<Component> {
  return http.post<Component>(`/md/bom/systems/${systemId}/components`, body)
}

export function deleteComponent(id: number): Promise<DeleteResult> {
  return http.del<DeleteResult>(`/md/bom/components/${id}`)
}

export function componentFmea(componentId: number): Promise<FmRecord[]> {
  return http.get<FmRecord[]>(`/md/bom/components/${componentId}/fmea`)
}

export function listLibPackages(): Promise<LibPackage[]> {
  return http.get<LibPackage[]>('/md/bom/lib')
}

export function listLibItems(packageId: number): Promise<LibFmeaItem[]> {
  return http.get<LibFmeaItem[]>(`/md/bom/lib/${packageId}/items`)
}

// ---------------------------------------------------------------- 元件库维护（内置 FMEA / RCM 决策可编辑）
// 种子脚本为「存在即跳过」，界面编辑不会被服务重启覆盖。

/** 编辑内置 FMEA 条目：非 null 字段才覆盖；校验与 fm_record SAVE 校验器同口径 */
export function updateLibItem(packageId: number, itemId: number, body: Partial<LibFmeaItem>): Promise<LibFmeaItem> {
  return http.put<LibFmeaItem>(`/md/bom/lib/${packageId}/items/${itemId}`, body)
}

/** 新增内置 FMEA 条目（seq_no 自动取包内最大值 +1） */
export function createLibItem(packageId: number, body: Partial<LibFmeaItem>): Promise<LibFmeaItem> {
  return http.post<LibFmeaItem>(`/md/bom/lib/${packageId}/items`, body)
}

/** 删除内置 FMEA 条目（逻辑删除，已套用到设备的草稿不受影响） */
export function deleteLibItem(packageId: number, itemId: number): Promise<void> {
  return http.del<void>(`/md/bom/lib/${packageId}/items/${itemId}`)
}

/** 编辑元件库包信息（名称 / 类别 / 来源文档） */
export function updateLibPackage(
  packageId: number,
  body: { tplName?: string; eqCategory?: string; sourceDoc?: string }
): Promise<LibPackage> {
  return http.put<LibPackage>(`/md/bom/lib/${packageId}`, body)
}

export function listSysTemplates(): Promise<SysTemplate[]> {
  return http.get<SysTemplate[]>('/md/bom/sys-templates')
}

/** 设备创建（BOM 页新增设备弹窗复用，字段约束见 EquipmentService.create） */
export interface EquipmentCreatePayload {
  eqName: string
  functionDesc: string
  perfStd: string
  sourceDoc: string
  commissionDate: string
  workshopId: number
  criticality?: string
}

export function createEquipment(body: EquipmentCreatePayload): Promise<Equipment> {
  return http.post<Equipment>('/md/equipment', body)
}

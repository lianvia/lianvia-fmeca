import { http } from './http'

/**
 * 数据交换（M5-01~05）：两阶段 Excel 导入 / 多类型导出 / 种子差异包。
 *
 * - 导入两阶段：preview（不落库，行级错误报告）→ commit（整批一个事务）；
 * - 幂等策略 CREATE/UPDATE/SKIP（按业务编号），onlyPassed 控制错误行是否阻断；
 * - 导出统一返回二进制（附件下载），模板 4 个 / 列表 5 类 / 标准卡 / 发布包；
 * - 种子差异包：导出 zip → 预检 diff → ADD_ONLY/MERGE 提交。
 */

export type SheetCode = '01E' | '01C' | '02' | '03' | '04'

export const SHEET_OPTIONS: { code: SheetCode; label: string }[] = [
  { code: '01E', label: '01 设备' },
  { code: '01C', label: '01 部件' },
  { code: '02', label: '02 功能与 FMEA' },
  { code: '03', label: '03 RCM 决策' },
  { code: '04', label: '04 策略与周期' }
]

export const SHEET_LABELS: Record<SheetCode, string> = Object.fromEntries(
  SHEET_OPTIONS.map((o) => [o.code, o.label])
) as Record<SheetCode, string>

export interface RowError {
  row: number
  column: string
  reason: string
}

export interface ImportPreview {
  sheet: SheetCode
  sheetLabel: string
  totalRows: number
  validRows: number
  errors: RowError[]
}

export type ImportStrategy = 'CREATE' | 'UPDATE' | 'SKIP'

export interface ImportCommitResult {
  sheet: SheetCode
  inserted: number
  updated: number
  skipped: number
  failed: number
  errors: RowError[]
  rolledBack: boolean
}

/** 单表表头（前端向导与后端模板共用口径） */
export function importHeaders(): Promise<Record<SheetCode, string[]>> {
  return http.get<Record<SheetCode, string[]>>('/import/headers')
}

/** 导入预检：multipart 上传，不落库 */
export function importPreview(sheet: SheetCode, file: File): Promise<ImportPreview> {
  const form = new FormData()
  form.append('file', file)
  return uploadForm(`/import/${sheet}/preview`, form)
}

/** 导入提交：整批一个事务 */
export function importCommit(
  sheet: SheetCode,
  file: File,
  strategy: ImportStrategy,
  onlyPassed: boolean
): Promise<ImportCommitResult> {
  const form = new FormData()
  form.append('file', file)
  form.append('strategy', strategy)
  form.append('onlyPassed', String(onlyPassed))
  return uploadForm(`/import/${sheet}/commit?strategy=${strategy}&onlyPassed=${onlyPassed}`, form)
}

async function uploadForm<T>(url: string, form: FormData): Promise<T> {
  const headers: Record<string, string> = {}
  const token = readStorage('fmeca:token')
  if (token) headers.Authorization = token
  const factoryId = readStorage('fmeca:factoryId')
  if (factoryId) headers['X-Factory-Id'] = factoryId
  let response: Response
  try {
    response = await fetch(url, { method: 'POST', headers, body: form })
  } catch {
    throw apiError('无法连接服务，请检查后端是否启动', 'NETWORK_ERROR')
  }
  const text = await response.text()
  let payload: { code?: string; msg?: string; data?: unknown } | null = null
  try {
    payload = text ? JSON.parse(text) : null
  } catch {
    payload = null
  }
  if (!response.ok || !payload || payload.code !== '0') {
    throw apiError(payload?.msg || '请求失败', payload?.code || 'UNKNOWN', payload?.data)
  }
  return payload.data as T
}

function readStorage(key: string): string {
  try {
    return localStorage.getItem(key) ?? ''
  } catch {
    return ''
  }
}

function apiError(message: string, code: string, data?: unknown): Error & { code: string; data?: unknown } {
  const error = new Error(message) as Error & { code: string; data?: unknown }
  error.code = code
  error.data = data
  return error
}

// ---------------------------------------------------------------- 导出

export const TEMPLATE_SHEETS: { code: SheetCode; label: string; filename: string }[] = [
  { code: '01E', label: '01 设备导入模板', filename: '01_设备.xlsx' },
  { code: '01C', label: '01 部件导入模板', filename: '01_部件.xlsx' },
  { code: '02', label: '02 功能与 FMEA 导入模板', filename: '02_功能与FMEA.xlsx' },
  { code: '03', label: '03 RCM 决策导入模板', filename: '03_RCM决策.xlsx' },
  { code: '04', label: '04 策略与周期导入模板', filename: '04_策略与周期.xlsx' }
]

export const LIST_EXPORTS: { entity: SheetCode; label: string; filename: string }[] = [
  { entity: '01E', label: '设备列表', filename: '设备列表.xlsx' },
  { entity: '01C', label: '部件列表', filename: '部件列表.xlsx' },
  { entity: '02', label: 'FMEA 列表', filename: 'FMEA列表.xlsx' },
  { entity: '03', label: 'RCM 决策列表', filename: 'RCM决策列表.xlsx' },
  { entity: '04', label: '策略与周期列表', filename: '策略与周期列表.xlsx' }
]

/** 附件下载并触发浏览器保存 */
export async function downloadExport(url: string, filename: string): Promise<void> {
  const blob = await http.download(url)
  saveBlob(blob, filename)
}

export function downloadTemplate(sheet: SheetCode, filename: string): Promise<void> {
  return downloadExport(`/import/template/${sheet}`, filename)
}

export function downloadList(entity: SheetCode, filename: string, query?: string): Promise<void> {
  const q = query ? (query.startsWith('?') ? query : '?' + query) : ''
  return downloadExport(`/export/${entity}${q}`, filename)
}

export function downloadStdCard(equipmentId: number, types: string, filename: string): Promise<void> {
  return downloadExport(`/std/export/card?equipmentId=${equipmentId}&types=${types}`, filename)
}

export function downloadReleasePackage(batchId: number, filename: string): Promise<void> {
  return downloadExport(`/release/export/${batchId}`, filename)
}

export function saveBlob(blob: Blob, filename: string) {
  const url = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = url
  a.download = filename
  document.body.appendChild(a)
  a.click()
  a.remove()
  URL.revokeObjectURL(url)
}

// ---------------------------------------------------------------- 种子差异包

export interface SeedPackTableDiff {
  table: string
  added: number
  updated: number
  unchanged: number
  actions: string[]
}

export interface SeedPackPreview {
  totalRows: number
  tables: SeedPackTableDiff[]
}

export interface SeedPackTableResult {
  table: string
  inserted: number
  updated: number
}

export interface SeedPackResult {
  mode: 'ADD_ONLY' | 'MERGE'
  inserted: number
  updated: number
  tables: SeedPackTableResult[]
}

export function seedPackExport(): Promise<void> {
  return downloadExport('/support/seedpack/export', `seed-pack-${stamp()}.zip`)
}

export function seedPackPreview(file: File): Promise<SeedPackPreview> {
  const form = new FormData()
  form.append('file', file)
  return uploadForm('/support/seedpack/preview', form)
}

export function seedPackCommit(file: File, mode: 'ADD_ONLY' | 'MERGE'): Promise<SeedPackResult> {
  const form = new FormData()
  form.append('file', file)
  return uploadForm(`/support/seedpack/commit?mode=${mode}`, form)
}

function stamp(): string {
  const d = new Date()
  const p = (n: number) => String(n).padStart(2, '0')
  return `${d.getFullYear()}${p(d.getMonth() + 1)}${p(d.getDate())}${p(d.getHours())}${p(d.getMinutes())}`
}

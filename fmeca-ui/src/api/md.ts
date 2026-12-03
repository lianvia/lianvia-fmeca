import { http } from './http'

/** 与后端实体同名的精简类型：页面只用到这些字段 */
export interface Equipment {
  id: number
  eqNo: string
  eqName: string
  criticality?: string
  commissionDate?: string
  status?: string
}

export interface Component {
  id: number
  cmpNo: string
  equipmentId: number
  positionNo?: string
  cmpCategory?: string
  functionDesc?: string
  perfStd?: string
  criticality?: string
}

export interface Factory {
  id: number
  factoryCode: string
  factoryName: string
}

/** MyBatis-Plus 分页结构 */
export interface PageResult<T> {
  records: T[]
  total: number
  current: number
  size: number
}

function queryString(params: Record<string, unknown>): string {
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

export function pageEquipment(params: {
  current?: number
  size?: number
  keyword?: string
  status?: string
}): Promise<PageResult<Equipment>> {
  return http.get<PageResult<Equipment>>(`/md/equipment/page${queryString(params)}`)
}

/** 删除设备：后端校验 FMEA / BOM 引用，有引用会返回业务错误 */
export function deleteEquipment(id: number): Promise<void> {
  return http.del<void>(`/md/equipment/${id}`)
}

export function listComponents(equipmentId: number, keyword?: string): Promise<Component[]> {
  return http.get<Component[]>(`/md/component/list${queryString({ equipmentId, keyword })}`)
}

export function listFactories(): Promise<Factory[]> {
  return http.get<Factory[]>('/md/factory/list')
}

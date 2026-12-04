import { http } from './http'

/** 巡检路线（M6）：路线编排 + 受控发布 */

export interface PtRoute {
  id: number
  docNo: string
  version: string
  routeName: string
  area: string | null
  shiftCode: string | null
  postId: number | null
  estMinutes: number | null
  scopeDesc: string | null
  itemCount: number
  status: string
  isCurrent: number
  rev: number
}

export interface PtRouteItem {
  id?: number
  routeId?: number
  routeDocNo?: string
  routeVersion?: string
  seqNo?: number
  stdDocNo: string
  stdType: 'INSPECT' | 'PATROL'
  equipmentId?: number
  dwellNote?: string | null
}

export function listRoutes(params?: { status?: string; keyword?: string }): Promise<PtRoute[]> {
  const q = new URLSearchParams()
  if (params?.status) q.set('status', params.status)
  if (params?.keyword) q.set('keyword', params.keyword)
  return http.get<PtRoute[]>(`/route/list${q.toString() ? '?' + q.toString() : ''}`)
}

export function getRoute(id: number): Promise<PtRoute> {
  return http.get<PtRoute>(`/route/${id}`)
}

export function routeDetail(id: number): Promise<{ route: PtRoute; items: PtRouteItem[] }> {
  return http.get<{ route: PtRoute; items: PtRouteItem[] }>(`/route/${id}/detail`)
}

export function createRoute(body: Partial<PtRoute>): Promise<PtRoute> {
  return http.post<PtRoute>('/route', body)
}

export function updateRouteHead(id: number, body: Partial<PtRoute>): Promise<PtRoute> {
  return http.put<PtRoute>(`/route/${id}`, body)
}

export function addRouteItem(id: number, body: Partial<PtRouteItem>): Promise<PtRouteItem> {
  return http.post<PtRouteItem>(`/route/${id}/items`, body)
}

export function removeRouteItem(id: number, itemId: number): Promise<void> {
  return http.del<void>(`/route/${id}/items/${itemId}`)
}

export function moveRouteItem(id: number, itemId: number, direction: 'UP' | 'DOWN'): Promise<PtRouteItem[]> {
  return http.put<PtRouteItem[]>(`/route/${id}/items/${itemId}/move?direction=${direction}`, {})
}

export function submitRoute(id: number): Promise<PtRoute> {
  return http.post<PtRoute>(`/route/${id}/submit`)
}

export function rejectRoute(id: number, reason: string): Promise<PtRoute> {
  return http.post<PtRoute>(`/route/${id}/reject?reason=${encodeURIComponent(reason)}`)
}

export function editRoute(id: number): Promise<PtRoute> {
  return http.post<PtRoute>(`/route/${id}/edit`)
}

/** 一键完成路线（M7）：草稿 → 已发布，跳过 PENDING，仍生成快照 */
export function finishRoute(id: number): Promise<PtRoute> {
  return http.post<PtRoute>(`/route/${id}/finish`)
}

export function approveRoute(id: number, approverId?: number): Promise<PtRoute> {
  const q = approverId ? `?approverId=${approverId}` : ''
  return http.post<PtRoute>(`/route/${id}/approve${q}`)
}

export function reviseRoute(id: number): Promise<PtRoute> {
  return http.post<PtRoute>(`/route/${id}/revise`)
}

export function obsoleteRoute(id: number): Promise<PtRoute> {
  return http.post<PtRoute>(`/route/${id}/obsolete`)
}

export function routesOfStd(stdDocNo: string): Promise<Array<Record<string, any>>> {
  return http.get<Array<Record<string, any>>>(`/route/by-std?stdDocNo=${encodeURIComponent(stdDocNo)}`)
}

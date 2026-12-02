/**
 * 极简 HTTP 封装（fetch）。
 *
 * - 统一附加登录 token（Authorization）与当前工厂（X-Factory-Id）；
 * - 按后端 Result 约定解包：`code == '0'` 返回 data，否则抛 ApiError（带 code / data）；
 * - 401 时清掉本地 token，由路由守卫把用户送回登录页。
 *
 * 单机内网系统，不引 axios：少一层依赖，行为也更可控。
 */

export interface ApiError extends Error {
  /** 后端业务码（VALIDATION_FAILED / FM_FIELD_REQUIRED 等）或 HTTP_xxx */
  code: string
  /** 业务码附带的明细（校验失败时为 Violation 列表） */
  data?: unknown
}

const TOKEN_KEY = 'fmeca:token'
const FACTORY_KEY = 'fmeca:factoryId'
const USER_KEY = 'fmeca:userKey'

function read(key: string): string {
  try {
    return localStorage.getItem(key) ?? ''
  } catch {
    return ''
  }
}

function write(key: string, value: string) {
  try {
    if (value) {
      localStorage.setItem(key, value)
    } else {
      localStorage.removeItem(key)
    }
  } catch {
    // 隐私模式或配额满：忽略，本次会话仍可用
  }
}

export function getToken(): string {
  return read(TOKEN_KEY)
}

export function setToken(token: string) {
  write(TOKEN_KEY, token)
}

export function getFactoryId(): number | null {
  const raw = read(FACTORY_KEY)
  if (!raw) {
    return null
  }
  const value = Number(raw)
  return Number.isFinite(value) ? value : null
}

export function setFactoryId(id: number | null) {
  write(FACTORY_KEY, id === null || id === undefined ? '' : String(id))
}

/** 宽表列配置的「用户」维度：登录后写 userId */
export function getUserKey(): string {
  return read(USER_KEY)
}

export function setUserKey(key: string) {
  write(USER_KEY, key)
}

const PROFILE_KEY = 'fmeca:profile'

/**
 * 当前请求应带的工厂：优先 fmeca:factoryId；
 * 若用户已登录但本机还没写过工厂（例如刷新后 App 尚未挂载），
 * 从登录档案里取第一个可访问工厂兜底，避免业务查询因缺 X-Factory-Id 直接 500。
 */
function resolveFactoryId(): number | null {
  const direct = getFactoryId()
  if (direct !== null) {
    return direct
  }
  try {
    const raw = localStorage.getItem(PROFILE_KEY)
    if (!raw) {
      return null
    }
    const parsed = JSON.parse(raw) as { factoryIds?: unknown }
    const ids = Array.isArray(parsed.factoryIds) ? parsed.factoryIds.map(Number) : []
    const first = ids.find((id) => Number.isFinite(id))
    if (first === undefined) {
      return null
    }
    setFactoryId(first)
    return first
  } catch {
    return null
  }
}

function toApiError(message: string, code: string, data?: unknown): ApiError {
  const error = new Error(message) as ApiError
  error.code = code
  error.data = data
  return error
}

/** 登录态失效：清 token 并回到登录页（hash 路由），避免业务页停在错误的空态 */
function redirectToLogin() {
  if (window.location.hash !== '#/login') {
    window.location.hash = '#/login'
  }
}

async function request<T>(method: string, url: string, body?: unknown): Promise<T> {
  const headers: Record<string, string> = {}
  const token = getToken()
  if (token) {
    headers.Authorization = token
  }
  const factoryId = resolveFactoryId()
  if (factoryId !== null) {
    headers['X-Factory-Id'] = String(factoryId)
  }
  if (body !== undefined) {
    headers['Content-Type'] = 'application/json'
  }

  let response: Response
  try {
    response = await fetch(url, {
      method,
      headers,
      body: body === undefined ? undefined : JSON.stringify(body)
    })
  } catch {
    throw toApiError('无法连接服务，请检查后端是否启动', 'NETWORK_ERROR')
  }

  const text = await response.text()
  let payload: { code?: string; msg?: string; data?: unknown } | null = null
  try {
    payload = text ? JSON.parse(text) : null
  } catch {
    payload = null
  }

  if (!response.ok) {
    if (response.status === 401) {
      setToken('')
      redirectToLogin()
    }
    throw toApiError(
      payload?.msg || `请求失败（HTTP ${response.status}）`,
      payload?.code || `HTTP_${response.status}`,
      payload?.data
    )
  }
  if (!payload || payload.code !== '0') {
    throw toApiError(payload?.msg || '请求失败', payload?.code || 'UNKNOWN', payload?.data)
  }
  return payload.data as T
}

export const http = {
  get: <T>(url: string) => request<T>('GET', url),
  post: <T>(url: string, body?: unknown) => request<T>('POST', url, body),
  put: <T>(url: string, body?: unknown) => request<T>('PUT', url, body),
  del: <T>(url: string) => request<T>('DELETE', url),
  download: (url: string) => download(url)
}

/** 文件下载：与业务请求共用 token / 工厂头；失败时尽量解析后端的 JSON 错误体 */
async function download(url: string): Promise<Blob> {
  const headers: Record<string, string> = {}
  const token = getToken()
  if (token) {
    headers.Authorization = token
  }
  const factoryId = resolveFactoryId()
  if (factoryId !== null) {
    headers['X-Factory-Id'] = String(factoryId)
  }
  let response: Response
  try {
    response = await fetch(url, { method: 'GET', headers })
  } catch {
    throw toApiError('无法连接服务，请检查后端是否启动', 'NETWORK_ERROR')
  }
  if (!response.ok) {
    if (response.status === 401) {
      setToken('')
      redirectToLogin()
    }
    const text = await response.text()
    let payload: { code?: string; msg?: string; data?: unknown } | null = null
    try {
      payload = text ? JSON.parse(text) : null
    } catch {
      payload = null
    }
    throw toApiError(
      payload?.msg || `下载失败（HTTP ${response.status}）`,
      payload?.code || `HTTP_${response.status}`,
      payload?.data
    )
  }
  return response.blob()
}

import { reactive } from 'vue'
import { getFactoryId, getToken, setFactoryId, setToken, setUserKey } from '@/api/http'
import type { LoginResult } from '@/api/auth'

/**
 * 登录态与当前工厂（M0-05 前端侧）。
 * token 与工厂 id 分开存 localStorage：刷新后仍保持，请求头由 http 统一附加。
 */
export interface SessionProfile {
  userId: number
  nickName: string
  factoryIds: number[]
}

const PROFILE_KEY = 'fmeca:profile'

function loadProfile(): SessionProfile | null {
  try {
    const raw = localStorage.getItem(PROFILE_KEY)
    if (!raw) {
      return null
    }
    const parsed = JSON.parse(raw) as Partial<SessionProfile>
    return {
      userId: Number(parsed.userId) || 0,
      nickName: parsed.nickName ?? '',
      factoryIds: Array.isArray(parsed.factoryIds) ? parsed.factoryIds.map(Number) : []
    }
  } catch {
    return null
  }
}

const profile = loadProfile()

export const session = reactive({
  userId: profile?.userId ?? 0,
  nickName: profile?.nickName ?? '',
  factoryIds: profile?.factoryIds ?? [],
  factoryId: getFactoryId()
})

export function isLoggedIn(): boolean {
  return Boolean(getToken())
}

export function saveLogin(result: LoginResult) {
  setToken(result.token)
  setUserKey(String(result.userId))
  session.userId = result.userId
  session.nickName = result.nickName
  session.factoryIds = [...result.factoryIds]
  const first = result.factoryIds[0] ?? null
  session.factoryId = first
  setFactoryId(first)
  try {
    localStorage.setItem(
      PROFILE_KEY,
      JSON.stringify({ userId: result.userId, nickName: result.nickName, factoryIds: result.factoryIds })
    )
  } catch {
    // 忽略存储异常
  }
}

export function clearLogin() {
  setToken('')
  setUserKey('')
  setFactoryId(null)
  session.userId = 0
  session.nickName = ''
  session.factoryIds = []
  session.factoryId = null
  try {
    localStorage.removeItem(PROFILE_KEY)
  } catch {
    // 忽略
  }
}

export function switchFactory(factoryId: number) {
  session.factoryId = factoryId
  setFactoryId(factoryId)
}

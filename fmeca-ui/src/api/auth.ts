import { http } from './http'

/** 登录成功返回：token + 可访问工厂（前端据此渲染工厂切换） */
export interface LoginResult {
  token: string
  userId: number
  nickName: string
  factoryIds: number[]
}

export function login(username: string, password: string): Promise<LoginResult> {
  return http.post<LoginResult>('/auth/login', { username, password })
}

export function logout(): Promise<void> {
  return http.post<void>('/auth/logout')
}

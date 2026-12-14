import { reactive } from 'vue'
import { fetchCurrentUser, login as loginApi, register as registerApi } from '../api/auth'
import { clearToken, getToken, setToken } from '../api/http'

export const authState = reactive({
  token: getToken(),
  user: null,
})

function applyLogin(data) {
  if (data?.accessToken) {
    setToken(data.accessToken)
    authState.token = data.accessToken
  }
  authState.user = data?.user || null
}

export async function login(credentials) {
  const data = await loginApi(credentials)
  applyLogin(data)
  return data
}

export async function register(payload) {
  const data = await registerApi(payload)
  applyLogin(data)
  return data
}

export async function loadCurrentUser() {
  if (!authState.token) return null
  authState.user = await fetchCurrentUser()
  return authState.user
}

export function logout() {
  clearToken()
  authState.token = ''
  authState.user = null
}

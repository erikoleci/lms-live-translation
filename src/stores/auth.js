import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import { authApi } from '../services/accountApi.js'
import { readLogin, writeLogin, clearLogin } from '../services/loginStorage.js'
import { useSessionStore } from './session.js'

export const ROLE_LABEL = { SUPERADMIN: 'Superadmin', ADMIN: 'Administrator', TEACHER: 'Mësues' }

/** The signed-in staff member. Roles only decide what is shown; the server checks every request. */
export const useAuthStore = defineStore('auth', () => {
  const user = ref(readLogin()?.user ?? null)

  const role = computed(() => user.value?.role ?? null)
  const isSuperadmin = computed(() => role.value === 'SUPERADMIN')
  const homePath = computed(() => (role.value === 'TEACHER' ? '/teacher' : role.value ? '/admin' : '/login'))

  function accept({ token, user: account }) {
    writeLogin({ token, user: account })
    user.value = account
    return account
  }

  async function login(email, password) {
    return accept(await authApi.login(email, password))
  }

  async function changePassword(current, next) {
    return accept(await authApi.changePassword(current, next))
  }

  /** Picks up a changed name or institution; a rejected login is handled by whenSignedOut. */
  async function refresh() {
    const login = readLogin()
    if (!login) return
    const account = await authApi.me()
    accept({ token: login.token, user: account })
  }

  function logout() {
    clearLogin()
    user.value = null
    useSessionStore().sessions = []
  }

  return { user, role, isSuperadmin, homePath, login, changePassword, refresh, logout }
})

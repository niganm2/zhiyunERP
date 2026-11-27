import { defineStore } from 'pinia'
import { login as loginApi, logout as logoutApi } from '@/api/platform'
import type { LoginForm } from '@/api/platform'

export const useUserStore = defineStore('user', {
  state: () => ({
    token: localStorage.getItem('erp-token') || '',
    username: localStorage.getItem('erp-username') || '',
    nickname: localStorage.getItem('erp-nickname') || '',
    roles: JSON.parse(localStorage.getItem('erp-roles') || '[]') as string[],
    permissions: JSON.parse(localStorage.getItem('erp-permissions') || '[]') as string[]
  }),

  actions: {
    async login(form: LoginForm) {
      let token: string
      let nickname = form.username
      let roles: string[] = []
      let permissions: string[] = []

      if (import.meta.env.VITE_MOCK_LOGIN === 'true') {
        // 后端登录接口不可用时的本地模拟登录，联调时把 VITE_MOCK_LOGIN 置为 false
        token = `mock-token-${Date.now()}`
      } else {
        const result = await loginApi(form)
        token = result.token
        nickname = result.nickname || form.username
        roles = result.roles || []
        permissions = result.permissions || []
      }

      this.token = token
      this.username = form.username
      this.nickname = nickname
      this.roles = roles
      this.permissions = permissions
      localStorage.setItem('erp-token', token)
      localStorage.setItem('erp-username', form.username)
      localStorage.setItem('erp-nickname', nickname)
      localStorage.setItem('erp-roles', JSON.stringify(roles))
      localStorage.setItem('erp-permissions', JSON.stringify(permissions))
    },

    async logout() {
      // 先注销服务端令牌，失败也要清本地，避免停留在已失效状态
      try {
        if (this.token) {
          await logoutApi()
        }
      } catch {
        // 令牌已过期时注销接口会返回 401，本地照常清理
      }
      this.token = ''
      this.username = ''
      this.nickname = ''
      this.roles = []
      this.permissions = []
      localStorage.removeItem('erp-token')
      localStorage.removeItem('erp-username')
      localStorage.removeItem('erp-nickname')
      localStorage.removeItem('erp-roles')
      localStorage.removeItem('erp-permissions')
    },

    /** 是否拥有某个权限标识（超级管理员视为拥有全部权限） */
    hasPermission(perms: string) {
      if (this.roles.includes('admin')) {
        return true
      }
      return this.permissions.includes(perms)
    }
  }
})

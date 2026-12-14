import { createContext, useContext } from 'react'

export type Permission = 'READ' | 'EDIT_CATALOG' | 'EXECUTE_RUN' | 'MANAGE_POLICY'
export type Access = {
  mode: 'DEMO' | 'OIDC'
  authenticated: boolean
  actorRef: string | null
  displayName: string | null
  role: 'VIEWER' | 'TESTER' | 'ADMIN' | null
  permissions: Permission[]
}
export const SessionContext = createContext<Access | null>(null)
export function usePermission(value: Permission) {
  return useContext(SessionContext)?.permissions.includes(value) ?? false
}

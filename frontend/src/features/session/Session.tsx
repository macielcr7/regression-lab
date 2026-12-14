import { FlaskConical, LogOut, Settings2, UserRound } from 'lucide-react'
import { Activity, useCallback, useContext, useEffect, useRef, useState } from 'react'
import type { ReactNode } from 'react'
import { Link } from 'react-router-dom'
import { api, apiResponse, setSessionToken } from '../../shared/api'
import { Loading, Modal } from '../../shared/components'
import { SessionContext } from './access'
import type { Access } from './access'

const roleNames = { ADMIN: 'Administrador', TESTER: 'Testador', VIEWER: 'Leitor' }

async function logout() {
  await api<void>('/session/logout', { method: 'POST' })
  setSessionToken(null)
  const channel = new BroadcastChannel('lab-access')
  channel.postMessage('logout')
  channel.close()
  window.location.replace('/')
}

export function Session({ children }: { children: ReactNode }) {
  const [access, setAccess] = useState<Access>()
  const [expired, setExpired] = useState(false)
  const [offline, setOffline] = useState(false)
  const [failed, setFailed] = useState(() => new URLSearchParams(location.search).get('login') === 'failed')
  const check = useRef(0)
  const invalidate = useCallback(() => { ++check.current }, [])
  const refresh = useCallback(async () => {
    const index = ++check.current
    try {
      const { data, headers } = await apiResponse<Access>('/session', { cache: 'no-store' })
      if (check.current !== index) return
      setSessionToken(headers.get('X-CSRF-Token'))
      setOffline(false)
      if (data.mode === 'OIDC' && !data.authenticated) {
        setExpired(true)
        return
      }
      setExpired(false)
      setAccess(data)
    } catch {
      if (check.current === index) setOffline(true)
    }
  }, [])

  useEffect(() => {
    const channel = new BroadcastChannel('lab-access')
    channel.onmessage = () => {
      setAccess(undefined)
      setSessionToken(null)
      void refresh()
    }
    function receive(event: MessageEvent) {
      if (event.origin !== location.origin) return
      if (event.data === 'lab:returned') void refresh()
      if (event.data === 'lab:failed') setFailed(true)
    }
    function focus() { if (!document.hidden) void refresh() }
    window.addEventListener('lab:check-session', refresh)
    window.addEventListener('message', receive)
    document.addEventListener('visibilitychange', focus)
    void refresh()
    const poll = setInterval(focus, 60000)
    return () => {
      invalidate()
      clearInterval(poll)
      channel.close()
      window.removeEventListener('lab:check-session', refresh)
      window.removeEventListener('message', receive)
      document.removeEventListener('visibilitychange', focus)
    }
  }, [refresh, invalidate])

  function enter() {
    setFailed(false)
    if (access && window.open('/auth/login', 'lab-restore', 'popup,width=520,height=700')) return
    sessionStorage.setItem('lab:return', location.pathname + location.search + location.hash)
    location.assign('/auth/login')
  }
  if (!access && !expired && !offline) return <main className="frame main-content"><Loading /></main>
  const missing = access && !access.permissions.includes('READ')
  const locked = expired || offline || missing
  const unavailable = failed || offline
  return <>
    {locked && <main className="access-page">
      <section className="panel access-card">
        <span className="brand-icon"><FlaskConical aria-hidden="true" /></span>
        <p className="eyebrow">Regression Lab</p>
        <h1>{unavailable ? 'Serviço de acesso indisponível' : missing ? 'Perfil sem acesso' : access ? 'Sessão expirada' : 'Acesso da equipe'}</h1>
        <p className="muted">{unavailable ? 'Verifique a conexão e tente novamente.' : missing
          ? 'Solicite um perfil de leitura, teste ou administração a quem gerencia sua conta.'
          : access ? 'Entre com a mesma conta para retomar seu trabalho. Nenhum dado será reenviado automaticamente.'
          : 'Entre para consultar as rodadas e acompanhar a qualidade das versões.'}</p>
        <button className="button primary" type="button" onClick={offline ? refresh : missing ? logout : enter}>
          {unavailable ? 'Tentar novamente' : missing ? 'Sair desta aplicação' : 'Entrar com a conta da equipe'}
        </button>
      </section>
    </main>}
    {access && !missing && <SessionContext.Provider key={access.actorRef ?? 'demo'} value={access}>
      <Activity mode={locked ? 'hidden' : 'visible'}>{children}</Activity>
    </SessionContext.Provider>}
  </>
}

export function Account() {
  const access = useContext(SessionContext)
  const [opened, setOpened] = useState(false)
  const [error, setError] = useState(false)
  if (!access) return null
  const demo = access.mode === 'DEMO'
  return <>
    <button type="button" className="tool-button account-tool" aria-label="Conta e política de qualidade" onClick={() => setOpened(true)}>
      <UserRound size={18} aria-hidden="true" /><span>{demo ? 'Conta' : access.displayName}</span>
    </button>
    {opened && <Modal title={demo ? 'Demonstração local' : 'Minha conta'} onClose={() => setOpened(false)}>
      <p>{demo ? 'Acesso livre neste ambiente local.' : access.displayName + ' · ' + (access.role ? roleNames[access.role] : '')}</p>
      <Link className="button secondary" to="/policy" onClick={() => setOpened(false)}>
        <Settings2 size={16} />Política de qualidade
      </Link>
      {!demo && <>
        <p className="muted">Sair encerra a sessão desta aplicação. A conta ainda pode estar conectada ao provedor.</p>
        <button className="button secondary" type="button" onClick={() => logout().catch(() => setError(true))}>
          <LogOut size={16} />Sair desta aplicação
        </button>
        {error && <p role="alert">Não foi possível sair. Tente novamente.</p>}
      </>}
    </Modal>}
  </>
}

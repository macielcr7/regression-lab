import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { BrowserRouter } from 'react-router-dom'
import '@fontsource-variable/inter'
import './app/styles.css'
import { App } from './app/App'

import { Session } from './features/session/Session'
import './features/quality-gates/quality.css'

if (window.name === 'lab-restore' && window.opener && location.pathname === '/') {
  window.opener.postMessage(location.search ? 'lab:failed' : 'lab:returned', location.origin)
  window.close()
}
if (location.pathname === '/' && !location.search) {
  const next = sessionStorage.getItem('lab:return')
  sessionStorage.removeItem('lab:return')
  if (next && /^\/(runs|test-cases|compare|policy)([/?#]|$)/.test(next)) history.replaceState(null, '', next)
}

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <BrowserRouter>
      <Session><App /></Session>
    </BrowserRouter>
  </StrictMode>,
)

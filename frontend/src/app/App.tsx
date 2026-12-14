import { BookOpen, ClipboardList, FlaskConical, GitCompareArrows, Layers3, Moon, Sun } from 'lucide-react'
import { useContext, useEffect, useState } from 'react'
import { Link, NavLink, Navigate, Route, Routes, useLocation } from 'react-router-dom'
import { ImportDetailPage } from '../features/imports/ImportDetailPage'
import { ImportFormPage } from '../features/imports/ImportFormPage'
import { CaseFormPage } from '../features/test-cases/CaseFormPage'
import { CaseListPage } from '../features/test-cases/CaseListPage'
import { NewRunPage } from '../features/test-runs/NewRunPage'
import { RunListPage } from '../features/test-runs/RunListPage'
import { TestRunPage } from '../features/test-runs/TestRunPage'
import { ComparisonPage } from '../features/comparison/ComparisonPage'
import { Account } from '../features/session/Session'
import { SessionContext, usePermission } from '../features/session/access'
import { PolicyPage } from '../features/quality-gates/PolicyPage'
import { Modal } from '../shared/components'

const themeKey = 'regression-lab-theme'

function readTheme() {
  try {
    return localStorage.getItem(themeKey) === 'dark'
  } catch {
    return false
  }
}

export function App() {
  const canRun = usePermission('EXECUTE_RUN')
  const canEdit = usePermission('EDIT_CATALOG')
  const access = useContext(SessionContext)
  const denied = <section className="empty"><h1>Acesso restrito</h1><p>Seu perfil não permite esta ação.</p>
    <Link to="/runs">Voltar para rodadas</Link></section>
  const { pathname, hash } = useLocation()
  const [guide, setGuide] = useState(false)
  const [dark, setDark] = useState(readTheme)

  useEffect(() => {
    if (!hash) window.scrollTo(0, 0)
  }, [pathname, hash])

  useEffect(() => {
    document.documentElement.dataset.theme = dark ? 'dark' : 'light'
    try {
      localStorage.setItem(themeKey, dark ? 'dark' : 'light')
    } catch {
      // Browsers can disable storage. The preference still applies to this tab.
    }
  }, [dark])

  return (
    <>
      <a className="skip-link" href="#main">Ir para o conteúdo</a>
      <header className="topbar">
        <div className="frame topbar-inner">
          <Link to="/runs" className="brand">
            <span className="brand-icon"><FlaskConical size={22} aria-hidden="true" /></span>
            Regression Lab
          </Link>
          <nav aria-label="Principal" className="navigation">
            <NavLink to="/runs"><Layers3 size={17} aria-hidden="true" />Rodadas</NavLink>
            <NavLink to="/test-cases"><ClipboardList size={17} aria-hidden="true" />Casos de teste</NavLink>
            <NavLink to="/compare"><GitCompareArrows size={17} aria-hidden="true" />Comparar</NavLink>
          </nav>
          <div className="topbar-tools">
            <Account />
            <button type="button" className="tool-button" aria-label="Guia rápido" onClick={() => setGuide(true)}>
              <BookOpen size={17} aria-hidden="true" /><span>Guia rápido</span>
            </button>
            <button type="button" className="tool-button" aria-label={dark ? 'Ativar tema claro' : 'Ativar tema escuro'}
              onClick={() => setDark(!dark)}>
              {dark ? <Sun size={19} aria-hidden="true" /> : <Moon size={18} aria-hidden="true" />}
            </button>
          </div>
        </div>
      </header>
      <main id="main" tabIndex={-1} className="frame main-content" key={pathname}>
        {access?.mode === 'DEMO' && <div className="demo-access">
          <span>Demonstração local · acesso livre</span><Link to="/policy">Política de qualidade</Link>
        </div>}
        <Routes>
          <Route path="/policy" element={<PolicyPage />} />
          <Route index element={<Navigate to="/runs" replace />} />
          <Route path="/runs" element={<RunListPage />} />
          <Route path="/compare" element={<ComparisonPage />} />
          <Route path="/runs/new" element={canRun ? <NewRunPage /> : denied} />
          <Route path="/runs/:runId" element={<TestRunPage />} />
          <Route path="/runs/:runId/imports/new" element={canRun ? <ImportFormPage /> : denied} />
          <Route path="/runs/:runId/imports/:importId" element={<ImportDetailPage />} />
          <Route path="/test-cases" element={<CaseListPage />} />
          <Route path="/test-cases/new" element={canEdit ? <CaseFormPage /> : denied} />
          <Route path="/test-cases/:caseId/edit" element={<CaseFormPage />} />
          <Route path="*" element={
            <section className="empty">
              <h1>Página indisponível</h1>
              <Link className="button primary" to="/runs">Voltar para rodadas</Link>
            </section>
          } />
        </Routes>
      </main>
      {guide && <Modal title="Guia rápido" onClose={() => setGuide(false)} className="guide">
        <h3>Prepare a rodada</h3>
        <p>Em Casos de teste, cadastre os passos e o resultado esperado. Em Nova rodada, informe a versão e escolha até 50 casos.</p>
        <h3>Registre os resultados</h3>
        <p>Preencha uma observação para reprovar ou bloquear um caso. Cada nova tentativa fica no histórico.
          Para importar JUnit XML, associe a classe e o nome do teste ao caso antes de abrir a rodada.</p>
        <h3>Compare duas versões</h3>
        <p>Em Comparar, escolha a base e a rodada atual. Uma aprovação seguida de reprovação no mesmo caso
          indica regressão. Casos alterados ficam separados para revisão.</p>
        <div className="actions">
          <button className="button primary" type="button" onClick={() => setGuide(false)}>Entendi</button>
        </div>
      </Modal>}
    </>
  )
}

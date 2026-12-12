import { ClipboardList, FlaskConical, ListChecks } from 'lucide-react'
import { Link, NavLink, Navigate, Route, Routes, useLocation } from 'react-router-dom'
import { ImportDetailPage } from '../features/imports/ImportDetailPage'
import { ImportFormPage } from '../features/imports/ImportFormPage'
import { CaseFormPage } from '../features/test-cases/CaseFormPage'
import { CaseListPage } from '../features/test-cases/CaseListPage'
import { NewRunPage } from '../features/test-runs/NewRunPage'
import { RunListPage } from '../features/test-runs/RunListPage'
import { TestRunPage } from '../features/test-runs/TestRunPage'

export function App() {
  const { pathname } = useLocation()

  return (
    <>
      <a className="skip-link" href="#main">Ir para o conteúdo</a>
      <header className="topbar">
        <div className="frame topbar-inner">
          <Link to="/runs" className="brand">
            <span className="brand-icon"><FlaskConical size={19} aria-hidden="true" /></span>
            Regression Lab
          </Link>
          <nav aria-label="Principal" className="navigation">
            <NavLink to="/runs"><ListChecks size={17} aria-hidden="true" />Rodadas</NavLink>
            <NavLink to="/test-cases"><ClipboardList size={17} aria-hidden="true" />Casos de teste</NavLink>
          </nav>
        </div>
      </header>
      <main id="main" tabIndex={-1} className="frame main-content" key={pathname}>
        <Routes>
          <Route index element={<Navigate to="/runs" replace />} />
          <Route path="/runs" element={<RunListPage />} />
          <Route path="/runs/new" element={<NewRunPage />} />
          <Route path="/runs/:runId" element={<TestRunPage />} />
          <Route path="/runs/:runId/imports/new" element={<ImportFormPage />} />
          <Route path="/runs/:runId/imports/:importId" element={<ImportDetailPage />} />
          <Route path="/test-cases" element={<CaseListPage />} />
          <Route path="/test-cases/new" element={<CaseFormPage />} />
          <Route path="/test-cases/:caseId/edit" element={<CaseFormPage />} />
          <Route path="*" element={
            <section className="empty">
              <h1>Página indisponível</h1>
              <Link className="button primary" to="/runs">Voltar para rodadas</Link>
            </section>
          } />
        </Routes>
      </main>
    </>
  )
}

import { ArrowLeft, ChevronLeft, ChevronRight, CircleAlert, LoaderCircle } from 'lucide-react'
import { useEffect, useRef } from 'react'
import type { ReactNode } from 'react'
import { Link } from 'react-router-dom'

export function BackLink({ to, children }: { to: string; children: ReactNode }) {
  return <Link to={to} className="back-link"><ArrowLeft size={16} aria-hidden="true" />{children}</Link>
}

export function PageHeading({ title, description, action }: {
  title: string
  description?: string
  action?: ReactNode
}) {
  return (
    <div className="page-heading">
      <div>
        <h1>{title}</h1>
        {description && <p className="muted">{description}</p>}
      </div>
      {action}
    </div>
  )
}

export function Loading() {
  return <p role="status" className="empty loading"><LoaderCircle size={18} aria-hidden="true" />Carregando…</p>
}

export function Empty({ title, children }: { title: string; children?: ReactNode }) {
  return <div className="empty"><p className="empty-title">{title}</p>{children}</div>
}

export function ErrorNotice({ children, retry }: { children: ReactNode; retry?: () => void }) {
  return (
    <div className="notice error" role="alert">
      <CircleAlert size={18} aria-hidden="true" />
      <div>{children}{retry && <button type="button" className="text-button" onClick={retry}>Tentar novamente</button>}</div>
    </div>
  )
}

export function FieldError({ id, message }: { id: string; message?: string }) {
  return message ? <p id={id} className="field-error" role="alert">{message}</p> : null
}

export function Pagination({ page, totalPages, onChange }: {
  page: number
  totalPages: number
  onChange: (page: number) => void
}) {
  if (totalPages <= 1 && page === 0) return null
  return (
    <nav aria-label="Paginação" className="pagination">
      <button type="button" className="button secondary icon-button" aria-label="Página anterior"
        disabled={page === 0} onClick={() => onChange(page - 1)}>
        <ChevronLeft size={17} aria-hidden="true" />
      </button>
      <span aria-live="polite">Página {page + 1}{totalPages > 0 && <> de {totalPages}</>}</span>
      <button type="button" className="button secondary icon-button" aria-label="Próxima página"
        disabled={page + 1 >= totalPages} onClick={() => onChange(page + 1)}>
        <ChevronRight size={17} aria-hidden="true" />
      </button>
    </nav>
  )
}

export function ConfirmDialog({ title, children, confirmLabel, onCancel, onConfirm }: {
  title: string
  children: ReactNode
  confirmLabel: string
  onCancel: () => void
  onConfirm: () => void
}) {
  const dialog = useRef<HTMLDialogElement>(null)
  useEffect(() => {
    const element = dialog.current
    element?.showModal()
    return () => element?.close()
  }, [])

  return (
    <dialog ref={dialog} aria-labelledby="confirm-title" aria-describedby="confirm-body"
      onCancel={(event) => { event.preventDefault(); onCancel() }}>
      <h2 id="confirm-title">{title}</h2>
      <p className="muted" id="confirm-body">{children}</p>
      <div className="actions">
        <button type="button" className="button secondary" onClick={onCancel} autoFocus>Cancelar</button>
        <button type="button" className="button primary" onClick={onConfirm}>{confirmLabel}</button>
      </div>
    </dialog>
  )
}

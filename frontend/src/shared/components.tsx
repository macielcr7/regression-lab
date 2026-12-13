import { ArrowLeft, ChevronLeft, ChevronRight, CircleAlert, LoaderCircle, Search, X } from 'lucide-react'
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

export function SearchField({ label, value, onChange }: {
  label: string
  value: string
  onChange: (query: string) => void
}) {
  const field = useRef<HTMLInputElement>(null)
  return (
    <div className="search-field">
      <Search size={16} aria-hidden="true" />
      <input ref={field} type="search" aria-label={label} placeholder={label} value={value} maxLength={120}
        onKeyDown={(event) => { if (event.key === 'Enter') event.preventDefault() }}
        onChange={(event) => onChange(event.target.value)} />
      {value && <button type="button" aria-label="Limpar busca" onClick={() => {
        onChange('')
        field.current?.focus()
      }}><X size={15} aria-hidden="true" /></button>}
    </div>
  )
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
  return (
    <Modal title={title} onClose={onCancel} descriptionId="confirm-body">
      <p id="confirm-body" className="muted">{children}</p>
      <div className="actions">
        <button type="button" className="button secondary" onClick={onCancel} autoFocus>Cancelar</button>
        <button type="button" className="button primary" onClick={onConfirm}>{confirmLabel}</button>
      </div>
    </Modal>
  )
}

export function Modal({ title, children, onClose, className, descriptionId }: {
  title: string
  children: ReactNode
  onClose: () => void
  className?: string
  descriptionId?: string
}) {
  const dialog = useRef<HTMLDialogElement>(null)
  useEffect(() => {
    const element = dialog.current
    const opener = document.activeElement
    element?.showModal()
    return () => {
      element?.close()
      if (opener instanceof HTMLElement && opener.isConnected) opener.focus({ preventScroll: true })
    }
  }, [])

  return (
    <dialog ref={dialog} className={className} aria-labelledby="modal-title" aria-describedby={descriptionId}
      onCancel={(event) => { event.preventDefault(); onClose() }}>
      <div className="section-heading">
        <h2 id="modal-title">{title}</h2>
        <button aria-label="Fechar" className="tool-button" type="button" onClick={onClose}>
          <X size={18} aria-hidden="true" />
        </button>
      </div>
      {children}
    </dialog>
  )
}

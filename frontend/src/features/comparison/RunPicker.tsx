import { Check } from 'lucide-react'
import { useCallback, useState } from 'react'
import { Empty, ErrorNotice, Loading, Modal, Pagination, SearchField } from '../../shared/components'
import { formatDate } from '../../shared/format'
import { useDebouncedSearch } from '../../shared/useDebouncedSearch'
import { useResource } from '../../shared/useResource'
import { RunBadge } from '../test-runs/RunIndicators'
import { testRunsApi } from '../test-runs/testRunsApi'

export function RunPicker({ title, selected, excluded, closedOnly, onSelect, onClose }: {
  title: string
  selected?: string
  excluded: string
  closedOnly?: boolean
  onSelect: (id: string, version: string) => void
  onClose: () => void
}) {
  const [text, setText] = useState('')
  const query = useDebouncedSearch(text)
  const [page, setPage] = useState(0)
  const load = useCallback((signal: AbortSignal) => testRunsApi.list(closedOnly ? 'CLOSED' : undefined, page, signal, query, 8), [page, query, closedOnly])
  const { state, retry } = useResource(load)
  return (
    <Modal title={title} onClose={onClose} className="run-picker">
      <SearchField label="Buscar por versão" value={text} onChange={(value) => {
        setPage(0)
        setText(value)
      }} />
      {state.status === 'loading' && <Loading />}
      {state.status === 'error' && <ErrorNotice retry={retry}>Não foi possível consultar as rodadas.</ErrorNotice>}
      {state.status === 'ready' && <>
        {state.data.items.length === 0 && <Empty title="Nenhuma rodada encontrada" />}
        {!closedOnly && state.data.totalElements === 1 && !query && <p className="muted">Abra uma segunda rodada para comparar os resultados.</p>}
        {state.data.items.map((run) => (
          <button type="button" className="picker-option" key={run.id}
            disabled={run.id === excluded} aria-pressed={run.id === selected} onClick={() => onSelect(run.id, run.version)}>
            <span>
              <strong>{run.version}</strong>
              <small>{formatDate(run.openedAt)} · {run.id.slice(0, 8)}</small>
            </span>
            <RunBadge status={run.status} />
            {run.id === selected && <Check size={17} aria-hidden="true" />}
          </button>
        ))}
        <Pagination page={page} totalPages={state.data.totalPages} onChange={setPage} />
      </>}
    </Modal>
  )
}

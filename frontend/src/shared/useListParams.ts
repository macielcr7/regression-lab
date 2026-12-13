import { useSearchParams } from 'react-router-dom'

export function useListParams<T extends string>(defaultStatus: T, validStatuses: readonly T[]) {
  const [params, setParams] = useSearchParams()
  const searchText = params.get('q') ?? ''
  const status = validStatuses.find((item) => item === params.get('status')) ?? defaultStatus
  const requestedPage = Number(params.get('page') ?? 0)
  const page = Number.isInteger(requestedPage) && requestedPage >= 0 && requestedPage <= 100_000
    ? requestedPage
    : 0

  function update(nextStatus: T, nextPage: number, nextText = searchText, replace = false) {
    const query = new URLSearchParams()
    if (nextText) query.set('q', nextText)
    if (nextStatus !== defaultStatus) query.set('status', nextStatus)
    if (nextPage > 0) query.set('page', String(nextPage))
    setParams(query, { replace })
  }

  return {
    status,
    page,
    searchText,
    setSearchText: (next: string) => update(status, 0, next, true),
    setStatus: (next: T) => update(next, 0),
    setPage: (next: number) => update(status, next),
  }
}

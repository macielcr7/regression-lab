import { useCallback, useEffect, useState } from 'react'

type Resource<T> =
  | { status: 'loading' }
  | { status: 'ready'; data: T }
  | { status: 'error'; error: unknown }

export function useResource<T>(load: (signal: AbortSignal) => Promise<T>) {
  const [state, setState] = useState<Resource<T>>({ status: 'loading' })
  const [revision, setRevision] = useState(0)

  useEffect(() => {
    const control = new AbortController()
    setState({ status: 'loading' })
    load(control.signal).then(
      (data) => { if (!control.signal.aborted) setState({ status: 'ready', data }) },
      (error: unknown) => { if (!control.signal.aborted) setState({ status: 'error', error }) },
    )
    return () => control.abort()
  }, [load, revision])

  const retry = useCallback(() => setRevision((current) => current + 1), [])
  const replace = useCallback((data: T) => setState({ status: 'ready', data }), [])

  return {
    state,
    retry,
    replace,
  }
}

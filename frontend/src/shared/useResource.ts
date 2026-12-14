import { useCallback, useEffect, useRef, useState } from 'react'

type Resource<T> =
  | { status: 'loading' }
  | { status: 'ready'; data: T }
  | { status: 'error'; error: unknown }

export function useResource<T>(load: (signal: AbortSignal) => Promise<T>, { preserveDraft = false } = {}) {
  const loaded = useRef<typeof load | null>(null)
  const [state, setState] = useState<Resource<T>>({ status: 'loading' })
  const [revision, setRevision] = useState(0)

  useEffect(() => {
    // React Activity reconnects effects after authentication. Keep the original form and
    // its revision until the user retries. A different actor mounts a new session subtree.
    if (preserveDraft && loaded.current === load) return
    loaded.current = null
    const control = new AbortController()
    setState({ status: 'loading' })
    load(control.signal).then(
      (data) => {
        if (control.signal.aborted) return
        loaded.current = load
        setState({ status: 'ready', data })
      },
      (error: unknown) => { if (!control.signal.aborted) setState({ status: 'error', error }) },
    )
    return () => control.abort()
  }, [load, revision, preserveDraft])

  const retry = useCallback(() => {
    loaded.current = null
    setRevision((current) => current + 1)
  }, [])
  const replace = useCallback((data: T) => setState({ status: 'ready', data }), [])

  return {
    state,
    retry,
    replace,
  }
}

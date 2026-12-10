import { useRef } from 'react'

export function useWriteKey() {
  const key = useRef<{ revision?: string; value: string } | null>(null)
  return {
    get: (revision?: string) => {
      if (!key.current || key.current.revision !== revision) {
        key.current = { revision, value: crypto.randomUUID() }
      }
      return key.current.value
    },
    reset: () => { key.current = null },
  }
}

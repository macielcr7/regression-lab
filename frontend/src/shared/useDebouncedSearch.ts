import { useEffect, useState } from 'react'

export function useDebouncedSearch(text: string) {
  const [search, setSearch] = useState(text.trim())
  useEffect(() => {
    const timer = window.setTimeout(() => setSearch(text.trim()), 250)
    return () => window.clearTimeout(timer)
  }, [text])
  return search
}

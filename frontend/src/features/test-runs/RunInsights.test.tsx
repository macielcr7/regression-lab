import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, expect, it, vi } from 'vitest'
import { MemoryRouter } from 'react-router-dom'
import { RunInsights } from './RunInsights'
import { RunListPage } from './RunListPage'
import { testRunsApi } from './testRunsApi'
import type { RunOverview, RunSummary } from './testRunsApi'

afterEach(() => vi.restoreAllMocks())

function runs(summary: RunSummary, count: number): RunOverview[] {
  return Array.from({ length: count }, (_, i) => ({
    id: String(i), version: 'v' + (count - i), summary, status: 'OPEN', qualityGateDecision: 'PENDING',
    openedAt: '2026-01-15T13:00:00Z', closedAt: null,
  }))
}

it('calcula a taxa só entre resultados conclusivos e mantém os totais na mesma janela', async () => {
  const items = runs({ total: 10, passed: 3, failed: 1, blocked: 2, pending: 4 }, 9)
  const load = vi.spyOn(testRunsApi, 'list').mockResolvedValue({
    items, page: 0, totalElements: items.length, totalPages: 1, size: 20,
  })
  const user = userEvent.setup()
  render(<MemoryRouter><RunListPage /></MemoryRouter>)
  expect(await screen.findByText('80')).toBeInTheDocument()
  expect(screen.getByRole('img', { name: 'v9 · 75%' })).toBeInTheDocument()
  expect(screen.queryByRole('img', { name: 'v1 · 75%' })).not.toBeInTheDocument()
  await user.selectOptions(screen.getByRole('combobox'), '4')
  expect(screen.getByText('40')).toBeInTheDocument()
  expect(screen.getAllByRole('img')).toHaveLength(4)
  expect(load).toHaveBeenCalledTimes(1)
})

it('sinaliza a falta de resultados conclusivos em vez de atribuir zero à taxa', async () => {
  const items = runs({ total: 2, passed: 0, failed: 0, blocked: 0, pending: 2 }, 1)
  render(<RunInsights recent={items} />)
  expect(await screen.findByText(/primeira aprovação ou reprovação/)).toBeInTheDocument()
  expect(screen.getByText('100%')).toBeInTheDocument()
})

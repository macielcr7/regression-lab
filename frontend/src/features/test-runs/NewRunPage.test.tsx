import * as qualityApi from '../quality-gates/qualityApi'
import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router-dom'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from '../../shared/api'
import type { TestCase } from '../test-cases/testCasesApi'
import { testCasesApi } from '../test-cases/testCasesApi'
import { NewRunPage } from './NewRunPage'
import { testRunsApi } from './testRunsApi'

function testCase(id: string, title: string): TestCase {
  return {
    id, title, steps: ['Passo'], expectedResult: 'Resultado', status: 'ACTIVE',
    createdAt: '2026-01-15T13:00:00Z', updatedAt: '2026-01-15T13:00:00Z',
  }
}

describe('Nova rodada', () => {
  afterEach(() => { vi.restoreAllMocks() })

  it('mantém a seleção entre páginas e retira apenas o caso que ficou indisponível', async () => {
    const first = testCase('first', 'Primeiro caso')
    const second = testCase('second', 'Segundo caso')
    vi.spyOn(testCasesApi, 'list')
      .mockImplementation(async (_, page) => ({
        items: [page === 0 ? first : second], page, size: 1, totalPages: 2, totalElements: 2,
      }))
    vi.spyOn(qualityApi, 'getPolicy').mockResolvedValue({
      data: { revision: 1, minPassPercent: 95, maxBlocked: 0, maxRegressions: 0, requireBaseline: false },
      headers: new Headers(),
    })
    const open = vi.spyOn(testRunsApi, 'open').mockRejectedValue(
      new ApiError(422, { code: 'TEST_CASE_UNAVAILABLE', unavailableCaseIds: ['second'] }),
    )
    const user = userEvent.setup()
    render(<MemoryRouter><NewRunPage /></MemoryRouter>)

    await user.type(screen.getByLabelText('Versão'), 'v1.2.0')
    await user.click(await screen.findByRole('checkbox', { name: /Primeiro caso/ }))
    await user.click(screen.getByRole('button', { name: 'Próxima página' }))
    await user.click(await screen.findByRole('checkbox', { name: /Segundo caso/ }))
    expect(screen.getByText('2 selecionados')).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'Abrir rodada' }))
    await waitFor(() => expect(open).toHaveBeenCalledWith('v1.2.0', ['first', 'second'], expect.any(String), undefined))
    expect(await screen.findByRole('alert')).toHaveTextContent('Segundo caso')
    expect(screen.getByLabelText('Versão')).toHaveValue('v1.2.0')
    expect(screen.getByText('1 selecionado')).toBeInTheDocument()

    await user.click(await screen.findByRole('button', { name: 'Página anterior' }))
    expect(await screen.findByRole('checkbox', { name: /Primeiro caso/ })).toBeChecked()
  })
})

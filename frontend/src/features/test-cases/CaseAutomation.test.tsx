import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { afterEach, expect, it, vi } from 'vitest'
import { ApiError } from '../../shared/api'
import { SessionContext } from '../session/access'
import { CaseFormPage } from './CaseFormPage'
import { testCasesApi } from './testCasesApi'
import type { TestCaseDetail } from './testCasesApi'

const original: TestCaseDetail = {
  id: 'case', title: 'Aplicar cupom', steps: ['Aplicar cupom'], expectedResult: 'Desconto aplicado',
  status: 'ACTIVE', createdAt: '2026-01-01T00:00:00Z', updatedAt: '2026-01-01T00:00:00Z', etag: '"case-1"',
  automationRef: { className: 'CheckoutTest', testName: 'appliesValidCoupon' },
}

afterEach(() => { vi.restoreAllMocks() })

function renderForm() {
  render(<SessionContext.Provider value={{ mode: 'OIDC', authenticated: true, actorRef: 'user', displayName: 'QA',
    role: 'TESTER', permissions: ['READ', 'EDIT_CATALOG'] }}><MemoryRouter initialEntries={['/test-cases/case/edit']}><Routes>
    <Route path="/test-cases/:caseId/edit" element={<CaseFormPage />} />
    <Route path="/test-cases" element={<p>Catálogo</p>} />
  </Routes></MemoryRouter></SessionContext.Provider>)
}

it('omite uma referência não alterada ao reaplicar o rascunho sobre outra revisão', async () => {
  const latest = { ...original, etag: '"case-2"', automationRef: { className: 'NovaClasse', testName: 'novoTeste' } }
  vi.spyOn(testCasesApi, 'get').mockResolvedValueOnce(original).mockResolvedValueOnce(latest)
  const update = vi.spyOn(testCasesApi, 'update')
    .mockRejectedValueOnce(new ApiError(412, { code: 'REVISION_CONFLICT' })).mockResolvedValueOnce(latest)
  const user = userEvent.setup()
  renderForm()
  await user.clear(await screen.findByLabelText('Título'))
  await user.type(screen.getByLabelText('Título'), 'Título revisto')
  await user.click(screen.getByRole('button', { name: 'Salvar caso' }))
  await user.click(await screen.findByRole('button', { name: 'Consultar versão atual' }))
  expect(await screen.findByText(/NovaClasse \/ novoTeste/)).toBeInTheDocument()
  await user.click(screen.getByRole('button', { name: 'Reaplicar alteração' }))
  await screen.findByText('Catálogo')
  expect(update.mock.calls[0][1]).not.toHaveProperty('automationRef')
  expect(update.mock.calls[1][1]).not.toHaveProperty('automationRef')
  expect(update.mock.calls[1][2]).toBe('"case-2"')
})

it('exige os dois campos e envia nulo ao remover a referência', async () => {
  vi.spyOn(testCasesApi, 'get').mockResolvedValue(original)
  const update = vi.spyOn(testCasesApi, 'update').mockResolvedValue(original)
  const user = userEvent.setup()
  renderForm()
  const classInput = await screen.findByLabelText('Classe')
  await user.clear(classInput)
  await user.click(screen.getByRole('button', { name: 'Salvar caso' }))
  expect(classInput).toHaveAttribute('aria-invalid', 'true')
  expect(classInput).toHaveFocus()
  expect(update).not.toHaveBeenCalled()
  await user.clear(screen.getByLabelText('Nome do teste'))
  await user.click(screen.getByRole('button', { name: 'Salvar caso' }))
  await waitFor(() => expect(update).toHaveBeenCalledOnce())
  expect(update.mock.calls[0][1].automationRef).toBeNull()
})

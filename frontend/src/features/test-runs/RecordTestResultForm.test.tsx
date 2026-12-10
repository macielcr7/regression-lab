import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { expect, it, vi } from 'vitest'
import { RecordTestResultForm } from './RecordTestResultForm'
import type { TestRunItem } from './testRunsApi'

const pending: TestRunItem = {
  id: 'item', caseId: 'case', position: 1, status: 'PENDING', title: 'Cupom',
  steps: ['Passo'], expectedResult: 'Resultado', note: null, recordedAt: null,
  resultEtag: '"result-item-0"', attemptCount: 0,
}

it('valida a observação de um bloqueio e mantém os dados preenchidos', async () => {
  const user = userEvent.setup()
  const save = vi.fn().mockResolvedValue(undefined)
  render(<RecordTestResultForm item={pending} onSave={save}
    onConsult={async () => ({ item: pending, closed: false })} onCancel={() => {}}
    onClosed={() => {}} onBusy={() => {}} />)

  await user.selectOptions(screen.getByLabelText('Resultado'), 'BLOCKED')
  await user.click(screen.getByRole('button', { name: 'Salvar resultado' }))
  expect(screen.getByRole('alert')).toHaveTextContent('Preencha a observação')
  expect(save).not.toHaveBeenCalled()
  await user.type(screen.getByLabelText(/Observação/), 'Ambiente indisponível')
  await user.click(screen.getByRole('button', { name: 'Salvar resultado' }))
  await waitFor(() => expect(save).toHaveBeenCalledWith(
    { status: 'BLOCKED', note: 'Ambiente indisponível', defectUrl: null }, pending.resultEtag, expect.any(String),
  ))
})

import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { afterEach, expect, it, vi } from 'vitest'
import { testRunsApi } from '../test-runs/testRunsApi'
import type { TestRun } from '../test-runs/testRunsApi'
import { ImportFormPage } from './ImportFormPage'
import { importsApi } from './importsApi'
import type { TestRunImport } from './importsApi'

afterEach(() => { vi.restoreAllMocks() })

it('preserva a intenção após perder a resposta e cria outra quando o link muda', async () => {
  vi.spyOn(testRunsApi, 'get').mockResolvedValue({ id: 'run', version: 'v1', status: 'OPEN' } as TestRun)
  const submit = vi.spyOn(importsApi, 'submit')
    .mockRejectedValueOnce(new TypeError('network'))
    .mockRejectedValueOnce(new TypeError('network'))
    .mockResolvedValueOnce({ id: 'import' } as TestRunImport)
  const user = userEvent.setup()
  render(<MemoryRouter initialEntries={['/runs/run/imports/new']}><Routes>
    <Route path="/runs/:runId/imports/new" element={<ImportFormPage />} />
    <Route path="/runs/:runId/imports/:importId" element={<p>Importação recebida</p>} />
  </Routes></MemoryRouter>)

  const fileInput = await screen.findByLabelText('Arquivo JUnit XML')
  const buildInput = screen.getByLabelText(/Link do build/)
  const file = new File(['<testsuite/>'], 'relatorio.xml', { type: 'application/xml' })
  await user.upload(fileInput, file)
  await user.type(buildInput, 'https://example.com/build/1')
  await user.click(screen.getByRole('button', { name: 'Importar resultados' }))
  expect(await screen.findByRole('alert')).toHaveTextContent('Você pode reenviar os mesmos dados.')
  expect(fileInput).toHaveProperty('files', expect.objectContaining({ 0: file }))
  expect(buildInput).toHaveValue('https://example.com/build/1')
  await user.click(screen.getByRole('button', { name: 'Importar resultados' }))
  await waitFor(() => expect(submit).toHaveBeenCalledTimes(2))
  expect(submit.mock.calls[1][3]).toBe(submit.mock.calls[0][3])
  await user.clear(buildInput)
  await user.type(buildInput, 'https://example.com/build/2')
  await user.click(screen.getByRole('button', { name: 'Importar resultados' }))
  expect(await screen.findByText('Importação recebida')).toBeInTheDocument()
  expect(submit.mock.calls[2][3]).not.toBe(submit.mock.calls[0][3])
  expect(submit.mock.calls[2].slice(0, 3)).toEqual(['run', file, 'https://example.com/build/2'])
})

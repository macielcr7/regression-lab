export type Page<T> = {
  items: T[]
  page: number
  size: number
  totalElements: number
  totalPages: number
}

type Problem = {
  code?: string
  fieldErrors?: { field: string; message: string }[]
  unavailableCaseIds?: string[]
}

export class ApiError extends Error {
  constructor(public status: number, public problem: Problem) {
    super(problem.code ?? 'HTTP_ERROR')
  }
}

let csrfToken: string | null = null
export function setSessionToken(token: string | null) { csrfToken = token }

const errorMessages: Record<string, string> = {
  GATE_BASELINE_REQUIRED: 'Esta política exige uma rodada de referência. Atualize a política e escolha a referência.',
  GATE_BASELINE_OPEN: 'Escolha uma rodada encerrada como referência.',
  GATE_BASELINE_UNAVAILABLE: 'Encerre uma rodada antes de tornar a referência obrigatória.',
  ACCESS_DENIED: 'Seu perfil não permite esta ação.',
  AUTHENTICATION_REQUIRED: 'Entre novamente para continuar.',
  CSRF_INVALID: 'Sessão alterada. Confira sua conta antes de tentar novamente.',
  IDENTITY_UNAVAILABLE: 'Serviço de acesso indisponível. Tente novamente.',

  TEST_CASE_NOT_FOUND: 'Caso de teste não encontrado.',
  TEST_CASE_ARCHIVED: 'Este caso foi arquivado. Abra o catálogo para consultá-lo.',
  TEST_CASE_UNAVAILABLE: 'Alguns casos ficaram indisponíveis. Revise a seleção e tente novamente.',
  TEST_RUN_NOT_FOUND: 'Rodada não encontrada.',
  TEST_RUN_ITEM_NOT_FOUND: 'Item não encontrado nesta rodada.',
  TEST_RUN_IMPORT_NOT_FOUND: 'Importação não encontrada nesta rodada.',
  TEST_RUN_PENDING_ITEMS: 'Resolva todos os itens para encerrar esta rodada.',
  TEST_RUN_CLOSED: 'Esta rodada já foi encerrada.',
  RESULT_NOTE_REQUIRED: 'Preencha a observação para este resultado.',
  VALIDATION_ERROR: 'Confira os dados preenchidos e tente novamente.',
  REVISION_CONFLICT: 'Outra alteração foi salva. Consulte a versão atual para revisar seu rascunho.',
  WRITE_RETRYABLE: 'A gravação ainda pode estar em andamento. Aguarde um momento e reenvie os mesmos dados.',
  IDEMPOTENCY_KEY_REUSED: 'Este envio já foi registrado com outros dados. Revise a operação antes de tentar novamente.',
  IMPORT_PAYLOAD_TOO_LARGE: 'O arquivo deve ter no máximo 5 MiB.',
}

export function getErrorMessage(error: unknown, fallback: string): string {
  if (error instanceof ApiError && error.problem.code) {
    return errorMessages[error.problem.code] ?? fallback
  }
  return fallback
}

export async function api<T>(path: string, options: RequestInit = {}): Promise<T> {
  return (await apiResponse<T>(path, options)).data
}

export async function apiResponse<T>(path: string, options: RequestInit = {}): Promise<{ data: T; headers: Headers }> {
  const headers = new Headers(options.headers)
  headers.set('Accept', 'application/json, application/problem+json')
  if (options.body && !(options.body instanceof FormData)) {
    headers.set('Content-Type', 'application/json')
  }

  if (csrfToken && options.method && options.method !== 'GET') headers.set('X-CSRF-Token', csrfToken)
  const response = await fetch('/api/v1' + path, { ...options, headers })
  if (!response.ok) {
    const problem: Problem = await response.json().catch(() => ({}))
    if (path !== '/session' && (response.status === 401 || response.status === 403)) {
      window.dispatchEvent(new Event('lab:check-session'))
    }
    throw new ApiError(response.status, problem ?? {})
  }
  return { data: (response.status === 204 ? undefined : await response.json()) as T, headers: response.headers }
}

export function fieldValidationMessage(error: unknown, field: string): string | undefined {
  return error instanceof ApiError && error.problem.code === 'VALIDATION_ERROR'
    && error.problem.fieldErrors?.some((item) => item.field === field)
    ? 'Confira os caracteres e o comprimento deste campo.'
    : undefined
}

export function pageQuery(status: string | undefined, page: number, search?: string, size?: number): string {
  const query = new URLSearchParams({ page: String(page) })
  if (search) query.set('q', search)
  if (size) query.set('size', String(size))
  if (status) {
    query.set('status', status)
  }
  return '?' + query
}

const dateTime = new Intl.DateTimeFormat('pt-BR', { dateStyle: 'medium', timeStyle: 'short' })

export function formatDate(value: string): string {
  return dateTime.format(new Date(value))
}

export function isRequiredText(value: string, limit: number): boolean {
  return value.trim().length > 0 && textLength(value) <= limit
}

export function textLength(value: string): number {
  return [...value].length
}

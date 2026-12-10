const dateTime = new Intl.DateTimeFormat('pt-BR', { dateStyle: 'medium', timeStyle: 'short' })

export function formatDate(value: string): string {
  return dateTime.format(new Date(value))
}

export function isRequiredText(value: string, limit: number): boolean {
  return trimmedText(value).length > 0 && isAllowedText(value, limit)
}

export function trimmedText(value: string): string {
  return value.replace(/^\p{White_Space}+|\p{White_Space}+$/gu, '')
}

export function isAllowedText(value: string, limit: number): boolean {
  let length = 0
  for (const char of value) {
    const point = char.codePointAt(0)!
    const control = point <= 0x1f || (point >= 0x7f && point <= 0x9f)
    if ((control && point !== 9 && point !== 10 && point !== 13) || (point >= 0xd800 && point <= 0xdfff)) {
      return false
    }
    if (++length > limit) return false
  }
  return true
}

export function isDefectUrl(value: string): boolean {
  if (!isAllowedText(value, 500) || /[\p{White_Space}\\]/u.test(value)) return false
  const authority = /^https?:\/\/([^/?#]+)/i.exec(value)?.[1]
  if (!authority || authority.includes('@')) return false
  try {
    return new URL(value).hostname !== ''
  } catch {
    return false
  }
}

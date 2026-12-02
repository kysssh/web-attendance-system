/** Mismas reglas que AccountPasswords del backend: 12+ caracteres, letras y un dígito o símbolo, ≤ 72 bytes. */
export function passwordProblem(p: string): string {
  if ([...p].length < 12) return 'Usa al menos 12 caracteres.'
  if (new TextEncoder().encode(p).length > 72) return 'Es demasiado larga (máximo 72 bytes).'
  if (!/\p{L}/u.test(p)) return 'Incluye al menos una letra.'
  if (!/[^\p{L}\s]/u.test(p)) return 'Incluye al menos un dígito o símbolo.'
  return ''
}

/** Contraseña temporal legible: sin caracteres que se confunden (0/O, 1/l). */
export function temporaryPassword() {
  const letters = 'abcdefghjkmnpqrstuvwxyzABCDEFGHJKMNPQRSTUVWXYZ'
  const digits = '23456789'
  const pick = (set: string, n: number) => Array.from(crypto.getRandomValues(new Uint32Array(n)), (v) => set[v % set.length]).join('')
  return `${pick(letters, 5)}-${pick(digits, 4)}-${pick(letters, 4)}`
}

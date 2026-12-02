import type { ButtonHTMLAttributes } from 'react'

type Variant = 'primary' | 'secondary' | 'ghost' | 'danger'
type Size = 'md' | 'sm'

const VARIANTS: Record<Variant, string> = {
  primary: 'border-transparent bg-primary-700 text-white hover:bg-primary-800',
  secondary: 'border-border bg-surface text-ink hover:bg-primary-50',
  ghost: 'border-transparent text-primary-700 hover:bg-primary-50',
  danger: 'border-error-200 bg-surface text-error-700 hover:bg-error-50',
}
const SIZES: Record<Size, string> = {
  md: 'min-h-[44px] md:min-h-[38px] px-3.5 text-body',
  sm: 'min-h-[44px] md:min-h-[30px] px-2.5 text-label',
}

interface Props extends ButtonHTMLAttributes<HTMLButtonElement> {
  variant?: Variant
  size?: Size
}

export function Button({ variant = 'secondary', size = 'md', className = '', type = 'button', ...rest }: Props) {
  return (
    <button
      type={type}
      className={`inline-flex items-center justify-center gap-2 whitespace-nowrap rounded-control border font-semibold disabled:cursor-not-allowed disabled:border-transparent disabled:bg-primary-100 disabled:text-subtle ${VARIANTS[variant]} ${SIZES[size]} ${className}`}
      {...rest}
    />
  )
}

export function IconButton({ label, className = '', ...rest }: ButtonHTMLAttributes<HTMLButtonElement> & { label: string }) {
  return (
    <button
      type="button"
      aria-label={label}
      title={label}
      className={`grid size-[44px] md:size-[30px] place-items-center rounded-chip text-muted hover:bg-canvas hover:text-ink ${className}`}
      {...rest}
    />
  )
}

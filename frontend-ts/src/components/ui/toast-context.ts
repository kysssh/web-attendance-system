import { createContext, useContext } from 'react'

export type ShowToast = (title: string, detail?: string) => void
export const ToastContext = createContext<ShowToast>(() => {})
export const useToast = () => useContext(ToastContext)

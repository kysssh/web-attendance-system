/**
 * Cliente HTTP del backend. Las vistas todavía usan src/mocks/data.ts; al conectar una vista,
 * reemplazar la función del mock por la de aquí con la misma forma de datos.
 */
import type { DailyAttendanceRow, Session, Worker } from '../types/api'

const BASE = import.meta.env.VITE_API_URL ?? 'http://localhost:8080'
let authHeader: string | null = null

export function setCredentials(username: string, password: string) {
  authHeader = `Basic ${btoa(`${username}:${password}`)}`
}

async function request<T>(path: string, init: RequestInit = {}): Promise<T> {
  const write = init.method && init.method !== 'GET'
  const res = await fetch(`${BASE}${path}`, {
    ...init,
    headers: {
      Accept: 'application/json',
      ...(init.body ? { 'Content-Type': 'application/json' } : {}),
      ...(write ? { 'X-Attendance-Request': '1' } : {}),
      ...(authHeader ? { Authorization: authHeader } : {}),
      ...init.headers,
    },
  })
  if (!res.ok) {
    const problem = await res.json().catch(() => null)
    throw new Error(problem?.detail ?? `Error ${res.status}`)
  }
  return res.status === 204 ? (undefined as T) : res.json()
}

export const api = {
  session: () => request<Session>('/api/v1/session'),
  workers: () => request<Worker[]>('/api/v1/workers'),
  attendanceOn: (date: string) => request<DailyAttendanceRow[]>(`/api/v1/attendance?date=${date}`),
  checkIn: (workerId: string, at?: string) =>
    request('/api/v1/attendance/check-in', { method: 'POST', body: JSON.stringify({ workerId, at }) }),
  checkOut: (attendanceId: string, body: { at?: string; earlyDepartureAuthorized: boolean; overtimeRequested: boolean }) =>
    request('/api/v1/attendance/check-out', { method: 'POST', body: JSON.stringify({ attendanceId, ...body }) }),
  correctMark: (id: string, body: { field: 'ENTRY' | 'EXIT'; at: string; reason: string }) =>
    request(`/api/v1/attendance/${id}/marks`, { method: 'PATCH', body: JSON.stringify(body) }),
  dailyReportCsvUrl: (date: string) => `${BASE}/api/v1/reports/daily.csv?date=${date}`,
}

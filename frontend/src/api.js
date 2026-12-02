const configuredBase = import.meta.env?.VITE_API_BASE_URL || 'http://localhost:8080/api/v1';
const writeMethods = new Set(['POST', 'PUT', 'PATCH', 'DELETE']);
const SESSION_STORAGE_KEY = 'web-attendance.session';
const VALID_ROLES = new Set(['ADMINISTRATOR', 'WORKER']);

/**
 * @typedef {'ADMINISTRATIVE' | 'TEACHER' | 'LABORER'} WorkerType
 * @typedef {'ADMINISTRATOR' | 'WORKER'} UserRole
 * @typedef {'APPLIED' | 'PROVISIONAL_PARTIAL' | 'PROVISIONAL_REMAINDER' | 'ALREADY_APPLIED'} LunchStatus
 * @typedef {'BELOW_THRESHOLD' | 'PENDING_APPROVAL' | 'PROVISIONAL'} OvertimeStatus
 * @typedef {'PENDING' | 'FULL' | 'EXCESS' | 'ACTA'} OvertimePolicy
 *
 * @typedef {Object} SessionResponse
 * @property {string} username
 * @property {UserRole} role
 *
 * @typedef {Object} ScheduleResponse
 * @property {string} startTime
 * @property {string} endTime
 *
 * @typedef {Object} WorkerResponse
 * @property {string} id
 * @property {string} name
 * @property {WorkerType} type
 *
 * @typedef {Object} WorkerRegistrationResponse
 * @property {string} id
 * @property {string} name
 * @property {WorkerType} type
 * @property {string} initialPassword
 *
 * @typedef {Object} Calculations
 * @property {number} presenceSeconds
 * @property {number} computableSeconds
 * @property {number} lunchDeductionSeconds
 * @property {LunchStatus} lunchStatus
 * @property {number} earlyDepartureSeconds
 * @property {number} potentialOvertimeSeconds
 * @property {number | null} recognizedOvertimeSeconds
 * @property {OvertimeStatus} overtimeStatus
 * @property {OvertimePolicy} overtimePolicy
 *
 * @typedef {Object} AttendanceResponse
 * @property {string} id
 * @property {string} workerId
 * @property {WorkerType} workerType
 * @property {string} formalStartTime
 * @property {string} formalEndTime
 * @property {string} entryAt
 * @property {string | null} exitAt
 * @property {Calculations | null} calculations
 *
 * @typedef {Object} StoredSession
 * @property {SessionResponse} session
 * @property {string} authorization
 *
 * @typedef {Object} RequestOptions
 * @property {'GET' | 'POST' | 'PUT' | 'PATCH' | 'DELETE'} [method]
 * @property {unknown} [body]
 * @property {AbortSignal} [signal]
 *
 * @typedef {Object} ApiClientOptions
 * @property {() => void} [onUnauthorized]
 *
 * @typedef {(<T = unknown>(path: string, options?: RequestOptions) => Promise<T>) & { authorization: string }} ApiClient
 */

/**
 * Error HTTP normalizado con el código de estado y el detalle devuelto por ProblemDetail.
 */
export class ApiError extends Error {
  /**
   * @param {number} status Código HTTP o 0 cuando falla la conexión de red.
   * @param {string} message Mensaje legible para mostrar en la interfaz.
   */
  constructor(status, message) {
    super(message);
    this.name = 'ApiError';
    /** @type {number} */
    this.status = status;
  }
}

/**
 * Codifica credenciales en formato HTTP Basic usando UTF-8 para soportar caracteres no ASCII.
 * @param {string} username
 * @param {string} password
 * @returns {string}
 */
function encodeBasicAuthorization(username, password) {
  const bytes = new TextEncoder().encode(username + ':' + password);
  return 'Basic ' + btoa(Array.from(bytes, byte => String.fromCharCode(byte)).join(''));
}

/**
 * Crea un cliente HTTP autenticado usando una cabecera Authorization Basic ya codificada.
 * @param {string} authorization
 * @param {string} [base]
 * @param {ApiClientOptions} [options]
 * @returns {ApiClient}
 */
export function createApiClient(authorization, base = configuredBase, options = {}) {
  const endpoint = base.replace(/\/+$/, '');
  const { onUnauthorized } = options;

  /**
   * Ejecuta una petición contra el backend agregando la cabecera de protección CSRF en escrituras.
   * @template [T=unknown]
   * @param {string} path
   * @param {RequestOptions} [requestOptions]
   * @returns {Promise<T>}
   */
  async function request(path, { method = 'GET', body, signal } = {}) {
    const headers = { Accept: 'application/json', Authorization: authorization };
    if (writeMethods.has(method)) headers['X-Attendance-Request'] = '1';
    if (body !== undefined) headers['Content-Type'] = 'application/json';

    let response;
    try {
      response = await fetch(endpoint + path, {
        method,
        headers,
        signal,
        cache: 'no-store',
        credentials: 'omit',
        body: body === undefined ? undefined : JSON.stringify(body),
      });
    } catch (error) {
      if (error.name === 'AbortError') throw error;
      throw new ApiError(0, 'No se pudo conectar con el servidor de asistencia.');
    }
    const payload = await response.json().catch(() => null);
    if (!response.ok) {
      if (response.status === 401 && typeof onUnauthorized === 'function') {
        onUnauthorized();
      }
      const fallback = ({
        401: 'Revisa tus credenciales e inténtalo de nuevo.',
        403: 'Tu cuenta no tiene permiso para realizar esta operación.',
        404: 'El recurso solicitado no está disponible.',
      })[response.status] ?? 'No se pudo completar la operación.';
      throw new ApiError(response.status, typeof payload?.detail === 'string' ? payload.detail : fallback);
    }
    return payload;
  }

  request.authorization = authorization;
  return request;
}

/**
 * Crea un cliente HTTP autenticado con HTTP Basic a partir de usuario y contraseña.
 * @param {string} username
 * @param {string} password
 * @param {string} [base]
 * @param {ApiClientOptions} [options]
 * @returns {ApiClient}
 */
export function createApi(username, password, base = configuredBase, options = {}) {
  return createApiClient(encodeBasicAuthorization(username, password), base, options);
}

/**
 * Recupera la sesión persistida en sessionStorage validando su estructura.
 * @param {Storage | undefined} [storage]
 * @returns {StoredSession | null}
 */
export function loadStoredSession(storage = globalThis.sessionStorage) {
  if (!storage) return null;
  try {
    const raw = storage.getItem(SESSION_STORAGE_KEY);
    if (!raw) return null;
    const parsed = JSON.parse(raw);
    const valid = parsed
      && typeof parsed.authorization === 'string'
      && parsed.authorization.startsWith('Basic ')
      && parsed.session
      && typeof parsed.session.username === 'string'
      && VALID_ROLES.has(parsed.session.role);
    if (!valid) {
      storage.removeItem(SESSION_STORAGE_KEY);
      return null;
    }
    return {
      session: { username: parsed.session.username, role: parsed.session.role },
      authorization: parsed.authorization,
    };
  } catch {
    return null;
  }
}

/**
 * Persiste la sesión activa en sessionStorage para mantenerla al recargar la pestaña.
 * @param {StoredSession} access
 * @param {Storage | undefined} [storage]
 */
export function saveStoredSession(access, storage = globalThis.sessionStorage) {
  if (!storage || !access?.session || !access?.authorization) return;
  try {
    storage.setItem(SESSION_STORAGE_KEY, JSON.stringify({
      session: { username: access.session.username, role: access.session.role },
      authorization: access.authorization,
    }));
  } catch {
    // Ignora errores de cuota o modos privados restringidos.
  }
}

/**
 * Limpia la sesión almacenada en sessionStorage.
 * @param {Storage | undefined} [storage]
 */
export function clearStoredSession(storage = globalThis.sessionStorage) {
  if (!storage) return;
  try {
    storage.removeItem(SESSION_STORAGE_KEY);
  } catch {
    // Ignora errores de acceso a almacenamiento.
  }
}

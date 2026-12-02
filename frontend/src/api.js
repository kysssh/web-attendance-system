const configuredBase = import.meta.env?.VITE_API_BASE_URL || 'http://localhost:8080/api/v1';
const writeMethods = new Set(['POST', 'PUT', 'PATCH', 'DELETE']);

export class ApiError extends Error {
  constructor(status, message) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
  }
}

export function createApi(username, password, base = configuredBase) {
  const bytes = new TextEncoder().encode(username + ':' + password);
  const authorization = 'Basic ' + btoa(Array.from(bytes, byte => String.fromCharCode(byte)).join(''));
  const endpoint = base.replace(/\/+$/, '');

  return async function request(path, { method = 'GET', body, signal } = {}) {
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
      const fallback = ({
        401: 'Revisa tus credenciales e inténtalo de nuevo.',
        403: 'Tu cuenta no tiene permiso para realizar esta operación.',
        404: 'El recurso solicitado no está disponible.',
      })[response.status] ?? 'No se pudo completar la operación.';
      throw new ApiError(response.status, typeof payload?.detail === 'string' ? payload.detail : fallback);
    }
    return payload;
  };
}

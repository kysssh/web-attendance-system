import { useEffect, useState } from 'react';

/**
 * @typedef {import('./api.js').ApiClient} ApiClient
 * @typedef {import('./api.js').ScheduleResponse} ScheduleResponse
 * @typedef {import('./api.js').WorkerResponse} WorkerResponse
 * @typedef {import('./api.js').AttendanceResponse} AttendanceResponse
 *
 * @typedef {Object} WorkspaceData
 * @property {ScheduleResponse | null} [schedule]
 * @property {WorkerResponse[]} [workers]
 * @property {AttendanceResponse[]} [attendance]
 *
 * @typedef {Object} WorkspaceErrors
 * @property {string} [schedule]
 * @property {string} [workers]
 * @property {string} [attendance]
 *
 * @typedef {Object} WorkspaceState
 * @property {WorkspaceData} data
 * @property {WorkspaceErrors} errors
 * @property {boolean} loading
 * @property {() => void} refresh
 */

const administratorResources = [
  ['schedule', '/schedule'],
  ['workers', '/workers'],
  ['attendance', '/attendance'],
];

/**
 * Carga y sincroniza los recursos iniciales del espacio de trabajo según el rol autenticado.
 * @param {ApiClient} api
 * @param {boolean} administrator
 * @returns {WorkspaceState}
 */
export function useWorkspace(api, administrator) {
  /** @type {[WorkspaceData, import('react').Dispatch<import('react').SetStateAction<WorkspaceData>>]} */
  const [data, setData] = useState({});
  /** @type {[WorkspaceErrors, import('react').Dispatch<import('react').SetStateAction<WorkspaceErrors>>]} */
  const [errors, setErrors] = useState({});
  const [loading, setLoading] = useState(true);
  const [revision, setRevision] = useState(0);

  useEffect(() => {
    const controller = new AbortController();
    const resources = administrator ? administratorResources : [['schedule', '/schedule']];
    setLoading(true);
    Promise.allSettled(resources.map(([, path]) => api(path, { signal: controller.signal }))).then(results => {
      if (controller.signal.aborted) return;
      if (results.some(result => result.status === 'rejected' && result.reason?.status === 401)) {
        return;
      }
      /** @type {WorkspaceData} */
      const updates = {};
      /** @type {WorkspaceErrors} */
      const problems = {};
      resources.forEach(([name], index) => {
        const result = results[index];
        if (result.status === 'fulfilled') {
          updates[name] = result.value;
        } else if (name === 'schedule' && result.reason.status === 404) {
          updates.schedule = null;
        } else {
          problems[name] = result.reason.message;
        }
      });
      setData(previous => ({ ...previous, ...updates }));
      setErrors(problems);
      setLoading(false);
    });
    return () => controller.abort();
  }, [administrator, api, revision]);

  function refresh() {
    setLoading(true);
    setRevision(previous => previous + 1);
  }

  return { data, errors, loading, refresh };
}

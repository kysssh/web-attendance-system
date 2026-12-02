import { useEffect, useState } from 'react';

const administratorResources = [
  ['schedule', '/schedule'],
  ['workers', '/workers'],
  ['attendance', '/attendance'],
];

export function useWorkspace(api, administrator) {
  const [data, setData] = useState({});
  const [errors, setErrors] = useState({});
  const [loading, setLoading] = useState(true);
  const [revision, setRevision] = useState(0);

  useEffect(() => {
    const controller = new AbortController();
    const resources = administrator ? administratorResources : [['schedule', '/schedule']];
    setLoading(true);
    Promise.allSettled(resources.map(([, path]) => api(path, { signal: controller.signal }))).then(results => {
      if (controller.signal.aborted) return;
      const updates = {};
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

import { useEffect, useState } from 'react';
import { CalendarClock, Copy, UserRound, UserRoundPlus, X } from 'lucide-react';
import { categories, timeLabel } from './format.js';
import { EmptyState, Notice, PageTitle } from './components.jsx';

export function Schedule({ api, schedule, error, loading, refresh }) {
  const [starts, setStarts] = useState('');
  const [ends, setEnds] = useState('');
  const [busy, setBusy] = useState(false);
  const [problem, setProblem] = useState('');
  const [saved, setSaved] = useState(false);

  useEffect(() => {
    setStarts(schedule ? timeLabel(schedule.startTime) : '');
    setEnds(schedule ? timeLabel(schedule.endTime) : '');
  }, [schedule]);

  async function save(event) {
    event.preventDefault();
    setSaved(false);
    setProblem('');
    if (starts >= ends) {
      setProblem('La salida debe ser posterior a la entrada en el mismo día.');
      return;
    }
    setBusy(true);
    try {
      await api('/schedule', {
        method: schedule ? 'PUT' : 'POST',
        body: { startTime: starts, endTime: ends },
      });
      setSaved(true);
      refresh();
    } catch (error) {
      setProblem(error.message);
    } finally {
      setBusy(false);
    }
  }

  return <>
    <PageTitle title="Horario formal" description="Define las horas base que se aplicarán a las nuevas asistencias." />
    <section className="card form-card schedule-card">
      <div className="section-intro"><span className="section-icon"><CalendarClock size={21} /></span>
        <div><h2>Jornada vigente</h2><p>{schedule ? 'Horario compartido por todos los trabajadores.' : 'Aún no hay un horario configurado.'}</p></div>
      </div>
      <Notice>{error || problem}</Notice>
      <Notice kind="success">{saved && 'Horario guardado.'}</Notice>
      <form className="control-form" onSubmit={save}>
        <fieldset className="time-fields" disabled={busy || loading || Boolean(error)}>
          <div className="field"><label htmlFor="startTime">Hora de entrada</label>
            <input type="time" name="startTime" id="startTime" step="60" required value={starts} onChange={event => setStarts(event.target.value)} />
          </div>
          <div className="field"><label htmlFor="endTime">Hora de salida</label>
            <input type="time" name="endTime" id="endTime" step="60" required value={ends} onChange={event => setEnds(event.target.value)} />
          </div>
        </fieldset>
        <button className="button button-primary" disabled={busy || loading || Boolean(error)}>
          {busy ? 'Guardando…' : 'Guardar horario'}
        </button>
      </form>
    </section>
  </>;
}

function WorkerCredentials({ worker, dismiss }) {
  const [copied, setCopied] = useState('');

  async function copy(text, label) {
    try {
      await navigator.clipboard.writeText(text);
      setCopied(label + ' copiado.');
    } catch {
      setCopied('Selecciona el texto para copiarlo manualmente.');
    }
  }

  return <section className="credentials" aria-label="Credenciales iniciales">
    <div className="credentials-title">
      <h3>Credenciales iniciales</h3>
      <button className="icon-button" type="button" aria-label="Ocultar credenciales" onClick={dismiss}>
        <X size={18} />
      </button>
    </div>
    <p>Comparte estos datos de forma segura con {worker.name}. La contraseña se muestra una sola vez.</p>
    <label htmlFor="worker-id">ID de trabajador</label>
    <div className="copy-field"><input id="worker-id" readOnly value={worker.id} />
      <button type="button" className="icon-button" aria-label="Copiar ID" onClick={() => copy(worker.id, 'ID')}>
        <Copy size={18} />
      </button>
    </div>
    <label htmlFor="worker-password">Contraseña inicial</label>
    <div className="copy-field"><input id="worker-password" readOnly value={worker.initialPassword} />
      <button type="button" className="icon-button" aria-label="Copiar contraseña" onClick={() => copy(worker.initialPassword, 'Contraseña')}>
        <Copy size={18} />
      </button>
    </div>
    {copied && <p role="status">{copied}</p>}
  </section>;
}

export function Workers({ api, workers, error, loading, refresh }) {
  const [credentials, setCredentials] = useState(null);
  const [busy, setBusy] = useState(false);
  const [problem, setProblem] = useState('');

  async function register(event) {
    event.preventDefault();
    const formElement = event.currentTarget;
    const form = new FormData(formElement);
    setBusy(true);
    setProblem('');
    try {
      const created = await api('/workers', {
        method: 'POST',
        body: { name: form.get('name').trim(), type: form.get('type') },
      });
      setCredentials(created);
      formElement.reset();
      refresh();
    } catch (error) {
      setProblem(error.message);
    } finally {
      setBusy(false);
    }
  }

  return <>
    <PageTitle title="Trabajadores" description="Registra al personal y consulta su categoría." />
    <div className="management-grid">
      <section className="card form-card">
        <div className="section-intro"><span className="section-icon"><UserRoundPlus size={21} /></span><h2>Nuevo trabajador</h2></div>
        <Notice>{problem}</Notice>
        <form className="control-form" onSubmit={register}>
          <div className="field"><label htmlFor="worker-name">Nombre</label>
            <input id="worker-name" name="name" maxLength={120} autoComplete="off" required disabled={busy} />
          </div>
          <div className="field"><label htmlFor="worker-type">Categoría</label>
            <select id="worker-type" name="type" defaultValue="" required disabled={busy}>
              <option value="" disabled>Selecciona una categoría</option>
              {Object.entries(categories).map(([code, name]) => <option key={code} value={code}>{name}</option>)}
            </select>
          </div>
          <button className="button button-primary" disabled={busy}>
            {busy ? 'Registrando…' : 'Registrar trabajador'}
          </button>
        </form>
        {credentials && <WorkerCredentials key={credentials.id} worker={credentials} dismiss={() => setCredentials(null)} />}
      </section>
      <section className="card list-card">
        <div className="list-heading"><h2>Personal registrado</h2>{workers && <span>{workers.length}</span>}</div>
        <Notice>{error}</Notice>
        {workers?.length ? <ul className="people-list">
          {workers.map(worker => <li key={worker.id}>
            <span className="person-icon"><UserRound size={19} /></span>
            <div><strong>{worker.name}</strong><p>{categories[worker.type] ?? worker.type}</p></div>
          </li>)}
        </ul> : !error && <EmptyState icon={UserRound} title={loading ? 'Consultando trabajadores…' : 'Aún no hay trabajadores'} />}
      </section>
    </div>
  </>;
}

import { useEffect, useRef, useState } from 'react';
import { CalendarCheck, ClipboardList, Clock3, LogIn, RotateCw, Search, UsersRound } from 'lucide-react';
import { DialogClose, EmptyState, Notice, PageTitle } from './components.jsx';
import { categories, durationLabel, markLabel, overtimePolicyLabel, statusLabel, timeLabel } from './format.js';

const filters = [
  ['all', 'Todas'],
  ['open', 'Abiertas'],
  ['closed', 'Cerradas'],
];

function FormalTime({ record }) {
  return <span>{timeLabel(record.formalStartTime)}–{timeLabel(record.formalEndTime)}</span>;
}

function Stat({ label, value, icon: Icon, tone }) {
  return <div className="card stat-card">
    <span className={'stat-icon ' + tone}><Icon size={22} aria-hidden="true" /></span>
    <div><span>{label}</span><strong>{value ?? '—'}</strong></div>
  </div>;
}

function RecordStatus({ closed }) {
  return <span className={'status-label ' + (closed ? 'closed' : 'open')}>{closed ? 'Cerrada' : 'Abierta'}</span>;
}

function Result({ label, seconds, note }) {
  return <div className="result">
    <dt>{label}</dt><dd>{durationLabel(seconds)}</dd>
    {note && <small>{note}</small>}
  </div>;
}

function Calculations({ result }) {
  if (!result) return <Notice kind="info">Los cálculos estarán disponibles al validar la salida.</Notice>;
  const overtimeNote = [statusLabel(result.overtimeStatus), overtimePolicyLabel(result.overtimePolicy)].filter(Boolean).join(' · ');
  return <dl className="results-grid">
    <Result label="Permanencia" seconds={result.presenceSeconds} />
    <Result label="Tiempo computable" seconds={result.computableSeconds} />
    <Result label="Refrigerio descontado" seconds={result.lunchDeductionSeconds} note={statusLabel(result.lunchStatus)} />
    <Result label="Salida anticipada" seconds={result.earlyDepartureSeconds} />
    <Result label="Extra potencial" seconds={result.potentialOvertimeSeconds} />
    <Result label="Extra reconocido" seconds={result.recognizedOvertimeSeconds} note={overtimeNote} />
  </dl>;
}

function AttendanceDetail({ api, record, worker, close, updated }) {
  const dialog = useRef(null);
  const [current, setCurrent] = useState(record);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');

  useEffect(() => {
    const element = dialog.current;
    if (!element.open) element.showModal();
    return () => element.close();
  }, []);

  async function checkout() {
    setBusy(true);
    setError('');
    try {
      const response = await api('/attendance/check-out', { method: 'POST', body: { attendanceId: current.id } });
      setCurrent(response);
      setSuccess('Salida registrada y validada.');
      updated();
    } catch (error) {
      setError(error.message);
    } finally {
      setBusy(false);
    }
  }

  return <dialog ref={dialog} className="attendance-dialog" aria-labelledby="detail-title" onCancel={event => {
    event.preventDefault();
    if (!busy) close();
  }}>
    <div className="dialog-heading">
      <div><h2 id="detail-title">Detalle de asistencia</h2><p>{worker?.name ?? current.workerId}</p></div>
      {!busy && <DialogClose onClose={close} />}
    </div>
    <dl className="marks-list">
      <div><dt>Horario formal</dt><dd><FormalTime record={current} /></dd></div>
      <div><dt>Estado</dt><dd><RecordStatus closed={Boolean(current.exitAt)} /></dd></div>
      <div><dt>Entrada real</dt><dd title={current.entryAt}>{markLabel(current.entryAt)}</dd></div>
      <div><dt>Salida real</dt><dd title={current.exitAt ?? ''}>{markLabel(current.exitAt)}</dd></div>
    </dl>
    <Notice>{error}</Notice>
    <Notice kind="success">{success}</Notice>
    <h3>Resultados de la jornada</h3>
    <Calculations result={current.calculations} />
    {!current.exitAt && <div className="dialog-actions">
      <button className="button button-primary" type="button" disabled={busy} onClick={checkout}>
        {busy ? 'Registrando…' : 'Registrar y validar salida'}
      </button>
    </div>}
  </dialog>;
}

export function Attendance({ api, records, workers, errors, loading, refresh }) {
  const [filter, setFilter] = useState('all');
  const [query, setQuery] = useState('');
  const [selected, setSelected] = useState(null);
  const byId = new Map((workers ?? []).map(worker => [worker.id, worker]));
  const search = query.trim().toLocaleLowerCase('es');
  const filtered = (records ?? []).filter(record => {
    const included = filter === 'all' || (filter === 'closed' ? Boolean(record.exitAt) : !record.exitAt);
    const name = byId.get(record.workerId)?.name ?? record.workerId;
    return included && name.toLocaleLowerCase('es').includes(search);
  });

  return <>
    <PageTitle title="Registro de asistencia" description="Revisa las marcaciones y valida las salidas.">
      <button className="button button-secondary refresh-button" type="button" disabled={loading} onClick={refresh}>
        <RotateCw size={17} aria-hidden="true" /> {loading ? 'Actualizando…' : 'Actualizar'}
      </button>
    </PageTitle>
    <div className="stats-grid">
      <Stat label="Asistencias abiertas" value={records?.filter(record => !record.exitAt).length} icon={Clock3} tone="orange" />
      <Stat label="Asistencias cerradas" value={records?.filter(record => record.exitAt).length} icon={CalendarCheck} tone="mint" />
      <Stat label="Trabajadores registrados" value={workers?.length} icon={UsersRound} tone="blue" />
    </div>
    <section className="card records-card">
      <div className="records-toolbar">
        <h2>Marcaciones</h2>
        <label className="search-field" htmlFor="record-search">
          <Search size={17} aria-hidden="true" /><span className="visually-hidden">Buscar trabajador</span>
          <input id="record-search" type="search" value={query} placeholder="Buscar trabajador" onChange={event => setQuery(event.target.value)} />
        </label>
      </div>
      <div className="records-filters" aria-label="Filtrar por estado">
        {filters.map(([id, label]) => <button key={id} type="button" className="filter-button"
          aria-pressed={filter === id} onClick={() => setFilter(id)}>{label}</button>)}
      </div>
      <Notice>{errors.attendance || errors.workers}</Notice>
      {filtered.length > 0 ? <div className="table-wrap">
        <table>
          <thead><tr><th>Trabajador</th><th>Horario formal</th><th>Entrada real</th><th>Salida real</th><th>Estado</th><th><span className="visually-hidden">Acciones</span></th></tr></thead>
          <tbody>{filtered.map(record => {
            const worker = byId.get(record.workerId);
            return <tr key={record.id}>
              <td data-label="Trabajador"><strong>{worker?.name ?? record.workerId}</strong><small>{categories[record.workerType] ?? record.workerType}</small></td>
              <td data-label="Horario formal"><FormalTime record={record} /></td>
              <td data-label="Entrada real" title={record.entryAt}>{markLabel(record.entryAt)}</td>
              <td data-label="Salida real" title={record.exitAt ?? ''}>{markLabel(record.exitAt)}</td>
              <td data-label="Estado"><RecordStatus closed={Boolean(record.exitAt)} /></td>
              <td className="row-action"><button type="button" className="button button-secondary button-small"
                onClick={() => setSelected(record)}>Ver detalle</button></td>
            </tr>;
          })}</tbody>
        </table>
      </div> : !errors.attendance && <EmptyState icon={ClipboardList}
        title={loading ? 'Consultando marcaciones…' : records?.length ? 'No hay coincidencias' : 'Aún no hay marcaciones'}>
        {!loading && (records?.length ? 'Prueba con otro nombre o estado.' : 'Las entradas registradas por los trabajadores aparecerán aquí.')}
      </EmptyState>}
    </section>
    {selected && <AttendanceDetail key={selected.id} api={api} record={selected} worker={byId.get(selected.workerId)}
      close={() => setSelected(null)} updated={refresh} />}
  </>;
}

export function WorkerEntry({ api, schedule, error, loading, refresh }) {
  const [entry, setEntry] = useState(null);
  const [problem, setProblem] = useState('');
  const [busy, setBusy] = useState(false);
  const shiftStart = entry?.formalStartTime ?? schedule?.startTime;
  const shiftEnd = entry?.formalEndTime ?? schedule?.endTime;

  async function checkIn() {
    setBusy(true);
    setProblem('');
    try {
      setEntry(await api('/attendance/check-in', { method: 'POST' }));
    } catch (error) {
      setProblem(error.message);
    } finally {
      setBusy(false);
    }
  }

  return <>
    <PageTitle title="Mi marcación" description="Registra tu entrada con la hora del servidor.">
      <button className="button button-secondary refresh-button" type="button" disabled={loading} onClick={refresh}>
        <RotateCw size={17} aria-hidden="true" /> {loading ? 'Actualizando…' : 'Actualizar'}
      </button>
    </PageTitle>
    <section className="card form-card schedule-card">
      <div className="section-intro"><span className="section-icon"><Clock3 size={22} /></span><h2>Entrada</h2></div>
      <dl className="marks-list worker-marks">
        <div><dt>Horario formal</dt><dd>{shiftStart && shiftEnd
          ? timeLabel(shiftStart) + '–' + timeLabel(shiftEnd) : 'Sin configurar'}</dd></div>
        {entry && <div><dt>Entrada real</dt><dd title={entry.entryAt}>{markLabel(entry.entryAt)}</dd></div>}
      </dl>
      <Notice>{error || problem}</Notice>
      <Notice kind="success">{entry && !problem && 'Entrada registrada.'}</Notice>
      <button type="button" className="button button-primary" disabled={busy || loading || !schedule || Boolean(error)} onClick={checkIn}>
        <LogIn size={19} aria-hidden="true" /> {busy ? 'Registrando…' : 'Marcar entrada'}
      </button>
    </section>
  </>;
}

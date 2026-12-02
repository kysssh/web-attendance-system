import { StrictMode, useCallback, useMemo, useState } from 'react';
import { createRoot } from 'react-dom/client';
import { CalendarClock, ClipboardList, LogOut, UsersRound } from 'lucide-react';
import SessionForm from './SessionForm.jsx';
import { Attendance, WorkerEntry } from './Attendance.jsx';
import { Schedule, Workers } from './Management.jsx';
import { Brand } from './components.jsx';
import { clearStoredSession, createApiClient, loadStoredSession, saveStoredSession } from './api.js';
import { useWorkspace } from './useWorkspace.js';
import './styles.css';

const sections = [
  ['attendance', 'Asistencia', ClipboardList],
  ['workers', 'Trabajadores', UsersRound],
  ['schedule', 'Horario formal', CalendarClock],
];

function Workspace({ session, api, signOut }) {
  const [tab, setTab] = useState('attendance');
  const administrator = session.role === 'ADMINISTRATOR';
  const { data, errors, loading, refresh } = useWorkspace(api, administrator);
  const name = administrator ? 'Administrador' : 'Trabajador';

  return <div className="app-shell">
    <aside className="sidebar">
      <Brand />
      <nav className="navigation" aria-label="Navegación principal">
        {(administrator ? sections : [['attendance', 'Mi marcación', ClipboardList]]).map(([id, label, Icon]) =>
          <button type="button" key={id} aria-current={tab === id ? 'page' : undefined} onClick={() => setTab(id)}>
            <Icon size={20} aria-hidden="true" /> {label}
          </button>)}
      </nav>
      <div className="sidebar-footer">
        <div className="identity">
          <span className="avatar" aria-hidden="true">{administrator ? 'A' : 'T'}</span>
          <div><strong>{name}</strong><span title={session.username}>{session.username}</span></div>
        </div>
        <button type="button" className="sign-out" onClick={signOut}><LogOut size={19} aria-hidden="true" /> Cerrar sesión</button>
      </div>
    </aside>
    <main className="workspace">
      {!administrator && <WorkerEntry api={api} schedule={data.schedule} error={errors.schedule} loading={loading} refresh={refresh} />}
      {administrator && tab === 'attendance' && <Attendance api={api} records={data.attendance} workers={data.workers} errors={errors} loading={loading} refresh={refresh} />}
      {administrator && tab === 'workers' && <Workers api={api} workers={data.workers} error={errors.workers} loading={loading} refresh={refresh} />}
      {administrator && tab === 'schedule' && <Schedule api={api} schedule={data.schedule} error={errors.schedule} loading={loading} refresh={refresh} />}
    </main>
  </div>;
}

function App() {
  const [access, setAccess] = useState(() => loadStoredSession());
  const [sessionNotice, setSessionNotice] = useState('');

  const handleSignIn = useCallback(({ session, api }) => {
    const stored = { session, authorization: api.authorization };
    saveStoredSession(stored);
    setSessionNotice('');
    setAccess(stored);
  }, []);

  const signOut = useCallback(() => {
    clearStoredSession();
    setSessionNotice('');
    setAccess(null);
  }, []);

  const handleUnauthorized = useCallback(() => {
    clearStoredSession();
    setSessionNotice('Tu sesión expiró o las credenciales ya no son válidas.');
    setAccess(null);
  }, []);

  const api = useMemo(
    () => (access ? createApiClient(access.authorization, undefined, { onUnauthorized: handleUnauthorized }) : null),
    [access?.authorization, handleUnauthorized],
  );

  return access && api
    ? <Workspace session={access.session} api={api} signOut={signOut} />
    : <SessionForm onSignIn={handleSignIn} notice={sessionNotice} />;
}

createRoot(document.getElementById('root')).render(<StrictMode><App /></StrictMode>);

import { useState } from 'react';
import { Clock3, Eye, EyeOff } from 'lucide-react';
import { createApi } from './api.js';
import { Brand, Notice } from './components.jsx';

export default function SessionForm({ onSignIn, notice = '' }) {
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const [showPassword, setShowPassword] = useState(false);

  async function submit(event) {
    event.preventDefault();
    const formElement = event.currentTarget;
    const form = new FormData(formElement);
    const api = createApi(form.get('username').trim(), form.get('password'));
    setError('');
    setBusy(true);
    try {
      const session = await api('/session');
      if (!['ADMINISTRATOR', 'WORKER'].includes(session?.role)) {
        throw new Error('El servidor devolvió una sesión no compatible.');
      }
      formElement.reset();
      onSignIn({ session, api });
    } catch (problem) {
      setError(problem.message);
    } finally {
      setBusy(false);
    }
  }

  const VisibilityIcon = showPassword ? EyeOff : Eye;
  return <main className="login-shell">
    <section className="login-identity" aria-label="Control de asistencia">
      <Brand />
      <div className="login-clock" aria-hidden="true"><Clock3 size={150} strokeWidth={1} /></div>
      <p>Horarios, marcaciones y resultados de cada jornada.</p>
    </section>
    <div className="login-form-wrap">
      <form className="login-form" onSubmit={submit}>
        <h1>Iniciar sesión</h1>
        <p>Usa tu usuario de administrador o el ID de trabajador que recibiste.</p>
        <Notice>{error || notice}</Notice>
        <label htmlFor="username">Usuario o ID de trabajador</label>
        <input id="username" name="username" autoComplete="username" autoCapitalize="none"
          spellCheck="false" required disabled={busy} />
        <label htmlFor="password">Contraseña</label>
        <div className="password-field">
          <input id="password" name="password" type={showPassword ? 'text' : 'password'}
            autoComplete="current-password" required disabled={busy} />
          <button type="button" className="icon-button" aria-label={showPassword ? 'Ocultar contraseña' : 'Mostrar contraseña'}
            onClick={() => setShowPassword(!showPassword)}>
            <VisibilityIcon size={19} aria-hidden="true" />
          </button>
        </div>
        <button className="button button-primary login-submit" disabled={busy}>
          {busy ? 'Ingresando…' : 'Ingresar'}
        </button>
      </form>
    </div>
  </main>;
}

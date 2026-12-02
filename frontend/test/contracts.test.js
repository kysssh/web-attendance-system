import assert from 'node:assert/strict';
import { test } from 'node:test';
import { ApiError, createApi } from '../src/api.js';
import { durationLabel, markLabel, overtimePolicyLabel, statusLabel, timeLabel } from '../src/format.js';

test('formatting distinguishes a pending duration from zero', () => {
  assert.equal(durationLabel(null), 'Pendiente');
  assert.equal(durationLabel(0), '0 min');
  assert.equal(durationLabel(3600 + 15 * 60 + 30), '1 h 15 min 30 s');
});

test('local dates and times are displayed without a browser timezone conversion', () => {
  assert.equal(timeLabel('08:00:00'), '08:00');
  assert.equal(markLabel('2026-12-01T08:00:20.000021'), '01/12/2026 · 08:00:20');
  assert.equal(markLabel(null), '—');
});

test('daily lunch deductions and provisional overtime keep their distinct labels', () => {
  assert.equal(statusLabel('ALREADY_APPLIED'), 'Ya descontado en el día');
  assert.match(statusLabel('PROVISIONAL_PARTIAL'), /Provisional/);
  assert.equal(statusLabel('PENDING_APPROVAL'), 'Pendiente de aprobación');
  assert.equal(overtimePolicyLabel('EXCESS'), 'Excedente del umbral');
});

test('the API client encodes non-ASCII passwords and adds the mutation header', async context => {
  const sent = context.mock.method(globalThis, 'fetch', async (_url, options) => {
    assert.equal(atob(options.headers.Authorization.replace('Basic ', '')),
      Buffer.from('admin:contraseña-ñ', 'utf8').toString('latin1'));
    assert.equal(options.headers['X-Attendance-Request'], '1');
    assert.equal(options.credentials, 'omit');
    assert.deepEqual(JSON.parse(options.body), { attendanceId: 'record-id' });
    return Response.json({ id: 'record-id' });
  });
  const api = createApi('admin', 'contraseña-ñ', 'http://localhost:8080/api/v1/');
  assert.deepEqual(await api('/attendance/check-out', {
    method: 'POST', body: { attendanceId: 'record-id' },
  }), { id: 'record-id' });
  assert.equal(sent.mock.calls[0].arguments[0], 'http://localhost:8080/api/v1/attendance/check-out');
});

test('the API client exposes the Problem Detail and its HTTP status', async context => {
  context.mock.method(globalThis, 'fetch', async (_url, options) => {
    assert.equal(options.headers['X-Attendance-Request'], undefined);
    return Response.json({ detail: 'Horario sin configurar.' }, { status: 404 });
  });
  const api = createApi('admin', 'password-example');
  await assert.rejects(api('/schedule'), error =>
    error instanceof ApiError && error.status === 404 && error.message === 'Horario sin configurar.');
});

test('the API client identifies a failed connection', async context => {
  context.mock.method(globalThis, 'fetch', async () => { throw new TypeError('Connection refused'); });
  const api = createApi('admin', 'password-example');
  await assert.rejects(api('/session'), error => error instanceof ApiError && error.status === 0);
});

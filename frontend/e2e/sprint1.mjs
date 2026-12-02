import assert from 'node:assert/strict';
import { mkdir } from 'node:fs/promises';
import { createRequire } from 'node:module';
import { join, resolve } from 'node:path';

const require = createRequire(import.meta.url);
const { chromium } = process.env.PLAYWRIGHT_MODULES
  ? require(join(process.env.PLAYWRIGHT_MODULES, 'playwright'))
  : require('playwright');
const ui = process.env.ATTENDANCE_E2E_URL ?? 'http://127.0.0.1:5173';
const api = process.env.ATTENDANCE_E2E_API ?? 'http://127.0.0.1:8080/api/v1';
const password = process.env.ATTENDANCE_ADMIN_PASSWORD;
const run = process.env.ATTENDANCE_E2E_RUN;
assert(password && run, 'Define ATTENDANCE_ADMIN_PASSWORD y ATTENDANCE_E2E_RUN para la base de pruebas.');
const names = ['ADMINISTRATIVE', 'TEACHER', 'LABORER'].map(type => [type, 'Prueba ' + type + ' ' + run]);
const browser = await chromium.launch({
  executablePath: process.env.ATTENDANCE_BROWSER,
  args: ['--disable-background-networking']
});
const page = await browser.newPage({ viewport: { width: 1440, height: 960 } });
page.setDefaultTimeout(15000);
const output = resolve(process.env.ATTENDANCE_E2E_ARTIFACTS ?? '../.dev-tools/sprint1-e2e');
const button = name => page.getByRole('button', { name, exact: true });
const label = name => page.getByLabel(name, { exact: true });
const auth = (user, pass) => 'Basic ' + Buffer.from(user + ':' + pass, 'utf8').toString('base64');
async function request(path, { user = 'admin', secret = password, method = 'GET', body, header = true } = {}) {
  const headers = { Authorization: auth(user, secret) };
  if (header) headers['X-Attendance-Request'] = '1';
  if (body !== undefined) headers['Content-Type'] = 'application/json';
  return fetch(api + path, { method, headers, body: body === undefined ? undefined : JSON.stringify(body) });
}
async function login(user, secret) {
  await label('Usuario o ID de trabajador').fill(user);
  await label('Contraseña').fill(secret);
  await button('Ingresar').click();
  await button('Cerrar sesión').waitFor();
}
async function submit(name, method, suffix) {
  const response = page.waitForResponse(r => r.request().method() === method && new URL(r.url()).pathname.endsWith(suffix));
  await button(name).click();
  const result = await response;
  assert(result.ok(), method + ' ' + suffix + ' devolvió ' + result.status() + ': ' + await result.text());
  return result.json();
}
async function fits(width, height) {
  await page.setViewportSize({ width, height });
  assert(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth + 1),
    'Hay desbordamiento horizontal en ' + width + ' px.');
}
async function fitsMobileAndTablet() {
  for (const [width, height] of [[768, 1024], [375, 812], [320, 568]]) {
    await fits(width, height);
  }
  await page.setViewportSize({ width: 1440, height: 960 });
}

try {
  await page.goto(ui);
  await fitsMobileAndTablet();
  await login('admin', password);
  if (process.argv.includes('--after-restart')) {
    const workers = await (await request('/workers')).json();
    for (const [, name] of names) assert(workers.some(worker => worker.name === name), 'Trabajador perdido tras reinicio.');
    const records = await (await request('/attendance')).json();
    const demo = workers.find(worker => worker.name === names[0][1]);
    assert(records.some(record => record.workerId === demo.id && record.exitAt && record.calculations),
      'Asistencia cerrada perdida tras reinicio.');
    assert.equal((await (await request('/schedule')).json()).startTime.slice(0, 5), '09:00');
    console.log('E2E reinicio: horario, tres trabajadores y asistencia cerrada persistieron.');
  } else {
    await button('Horario formal').click();
    await label('Hora de entrada').fill('08:00');
    await label('Hora de salida').fill('17:00');
    const schedule = await submit('Guardar horario', 'POST', '/schedule');
    assert.equal(schedule.startTime.slice(0, 5), '08:00');

    await button('Trabajadores').click();
    let worker;
    for (const [type, name] of names) {
      await label('Nombre').fill(name);
      await label('Categoría').selectOption(type);
      const registered = await submit('Registrar trabajador', 'POST', '/workers');
      assert.equal(registered.type, type);
      assert(registered.id && registered.initialPassword);
      worker ??= registered;
    }
    await button('Cerrar sesión').click();
    await login(worker.id, worker.initialPassword);
    const opened = await submit('Marcar entrada', 'POST', '/attendance/check-in');
    assert.equal(opened.workerId, worker.id);
    assert.equal(opened.exitAt, null);
    assert.equal(opened.calculations, null);
    await fitsMobileAndTablet();
    const workerAuth = { user: worker.id, secret: worker.initialPassword };
    assert.equal((await request('/attendance/check-in', { method: 'POST', ...workerAuth })).status, 409);
    assert.equal((await request('/attendance/check-out', { method: 'POST', body: { attendanceId: opened.id }, ...workerAuth })).status, 403);
    assert.equal((await request('/workers', { method: 'POST', body: { name: 'Sin cabecera', type: 'TEACHER' }, header: false })).status, 403);
    await button('Cerrar sesión').click();

    await login('admin', password);
    await button('Horario formal').click();
    await label('Hora de entrada').fill('09:00');
    await label('Hora de salida').fill('18:00');
    await submit('Guardar horario', 'PUT', '/schedule');
    await button('Asistencia').click();
    await page.getByRole('row').filter({ hasText: names[0][1] }).getByRole('button', { name: 'Ver detalle' }).click();
    const closed = await submit('Registrar y validar salida', 'POST', '/attendance/check-out');
    assert.equal(closed.id, opened.id);
    assert.equal(closed.formalStartTime.slice(0, 5), '08:00');
    assert.equal(closed.formalEndTime.slice(0, 5), '17:00');
    assert(closed.exitAt && Number.isInteger(closed.calculations.earlyDepartureSeconds));
    assert(closed.calculations.lunchDeductionSeconds <= 2700 && closed.calculations.computableSeconds >= 0);
    assert.equal((await request('/attendance/check-out', { method: 'POST', body: { attendanceId: opened.id } })).status, 409);
    await page.getByText(/Tiempo perdido|Salida anticipada|Horas perdidas/i).first().waitFor();

    await mkdir(output, { recursive: true });
    await page.screenshot({ path: join(output, 'asistencia.png') });
    await fits(768, 1024);
    await fits(375, 812);
    await fits(320, 568);
    await fits(390, 844);
    await page.screenshot({ path: join(output, 'movil.png') });
    await button('Cerrar detalle').click();
    await fitsMobileAndTablet();
    await button('Trabajadores').click();
    await fitsMobileAndTablet();
    await button('Horario formal').click();
    await fitsMobileAndTablet();
    await page.reload();
    await button('Cerrar sesión').waitFor();
    console.log('E2E navegador: tres categorías, horario, entrada, salida, cálculos, límites de autorización, recarga de sesión y vistas 1440 / 768 / 375 / 320 px.');
  }
} finally {
  await browser.close();
}

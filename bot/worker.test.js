import { test, mock } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { createHash } from 'node:crypto';
import { DatabaseSync } from 'node:sqlite';
import worker from './worker.js';

/** D1 minimo sobre node:sqlite: ejecuta el SQL de verdad. */
function d1() {
  const db = new DatabaseSync(':memory:');
  db.exec(readFileSync(new URL('./schema.sql', import.meta.url), 'utf8'));
  const prepare = sql => {
    let args = [];
    const s = {
      bind: (...a) => { args = a; return s; },
      first: async () => db.prepare(sql).get(...args) ?? null,
      all: async () => ({ results: db.prepare(sql).all(...args) }),
      run: async () => db.prepare(sql).run(...args),
    };
    return s;
  };
  return { db, prepare, batch: async ss => { for (const s of ss) await s.run(); } };
}

function montar() {
  const DB = d1();
  const env = { DB, BOT_TOKEN: 'prueba' };
  const enviados = [];
  const estado = { respuesta: { ok: true } };
  globalThis.fetch = async (_url, o) => {
    enviados.push(JSON.parse(o.body));
    return Response.json(estado.respuesta);
  };
  const pedir = (metodo, ruta, cuerpo, headers = {}) => worker.fetch(new Request(`https://bot.test${ruta}`, {
    method: metodo, headers, body: cuerpo === undefined ? undefined : JSON.stringify(cuerpo),
  }), env);
  const firma = createHash('sha256').update('webhook:prueba').digest('hex');
  const escribir = (text, id = 7) => pedir('POST', '/telegram',
    { message: { text, chat: { id, type: 'private', first_name: 'Ana' } } },
    { 'x-telegram-bot-api-secret-token': firma });
  const codigo = async id => {
    await escribir('/codigo', id);
    return enviados.at(-1).text.match(/[A-Z2-9]{4}-[A-Z2-9]{4}/)[0];
  };
  const vincular = async id => {
    const r = await (await pedir('POST', '/vincular', { codigo: await codigo(id) })).json();
    return { authorization: `Bearer ${r.secreto}` };
  };
  return { DB, env, enviados, estado, pedir, escribir, codigo, vincular, cron: () => worker.scheduled({}, env) };
}

const enHoras = h => Math.floor(Date.now() / 1000) + h * 3600;
const entrega = (due, uid = 'TAREA:1') => ({
  uid, curso: 'Cálculo', titulo: 'Taller', due, url: 'https://www.virtual.fesc.edu.co/moodle/mod/assign/view.php?id=1',
});

test('el código sirve una sola vez y vence', async () => {
  const b = montar();
  const c = await b.codigo();
  const r = await b.pedir('POST', '/vincular', { codigo: c.toLowerCase() });
  assert.equal(r.status, 200);
  assert.equal((await r.json()).nombre, 'Ana');
  assert.equal((await b.pedir('POST', '/vincular', { codigo: c })).status, 404);

  const c2 = await b.codigo();
  b.DB.db.exec('UPDATE codigos SET vence = 1');
  assert.equal((await b.pedir('POST', '/vincular', { codigo: c2 })).status, 404);
});

test('rechaza webhook sin firma, secretos falsos y datos malos', async () => {
  const b = montar();
  assert.equal((await b.pedir('POST', '/telegram', { message: {} })).status, 401);
  assert.equal((await b.pedir('PUT', '/pendientes', { entregas: [] })).status, 401);
  const auth = await b.vincular();
  assert.equal((await b.pedir('PUT', '/pendientes', { entregas: [{ uid: 'x' }] }, auth)).status, 400);
  await b.pedir('PUT', '/pendientes', { entregas: [{ ...entrega(enHoras(5)), url: 'https://malo.test' }] }, auth);
  assert.equal(b.DB.db.prepare('SELECT url FROM entregas').get().url, '');
});

test('recuerda una vez por umbral y otra vez si cambia la fecha', async () => {
  const b = montar();
  const auth = await b.vincular();
  const due = enHoras(5);
  await b.pedir('PUT', '/pendientes', { entregas: [entrega(due)] }, auth);
  const antes = b.enviados.length;
  await b.cron();
  await b.cron();
  assert.equal(b.enviados.length, antes + 1);
  assert.match(b.enviados.at(-1).text, /menos de 6 h/);

  await b.pedir('PUT', '/pendientes', { entregas: [entrega(due)] }, auth);
  await b.cron();
  assert.equal(b.enviados.length, antes + 1, 'resincronizar igual no repite');

  await b.pedir('PUT', '/pendientes', { entregas: [entrega(enHoras(20))] }, auth);
  await b.cron();
  assert.match(b.enviados.at(-1).text, /menos de 24 h/);
});

test('no toca las entregas de otro y quita las ya entregadas', async () => {
  const b = montar();
  const ana = await b.vincular(1);
  const leo = await b.vincular(2);
  await b.pedir('PUT', '/pendientes', { entregas: [entrega(enHoras(90))] }, ana);
  await b.pedir('PUT', '/pendientes', { entregas: [entrega(enHoras(90))] }, leo);
  await b.pedir('PUT', '/pendientes', { entregas: [] }, ana);
  assert.deepEqual(b.DB.db.prepare('SELECT chat_id FROM entregas').all().map(f => f.chat_id), ['2']);
});

test('si Telegram falla reintenta; si bloquearon el bot borra todo', async () => {
  const b = montar();
  const auth = await b.vincular();
  await b.pedir('PUT', '/pendientes', { entregas: [entrega(enHoras(5))] }, auth);
  b.estado.respuesta = { ok: false, error_code: 500 };
  await b.cron();
  assert.equal(b.DB.db.prepare('SELECT aviso FROM entregas').get().aviso, 999);
  b.estado.respuesta = { ok: false, error_code: 403 };
  await b.cron();
  assert.equal(b.DB.db.prepare('SELECT count(*) n FROM vinculos').get().n, 0);
  assert.equal(b.DB.db.prepare('SELECT count(*) n FROM entregas').get().n, 0);
});

// el reloj va en UTC: 12:00Z = 7 a. m. en Bogota
const aLas = iso => mock.timers.setTime(Date.parse(iso));
const conReloj = (nombre, fn) => test(nombre, async () => {
  mock.timers.enable({ apis: ['Date'] });
  try { await fn(); } finally { mock.timers.reset(); }
});

conReloj('el ultimo dia de matricula llega a las 7 a. m., una vez y con las entregas de hoy', async () => {
  const b = montar();
  aLas('2026-12-31T11:00:00Z');
  const auth = await b.vincular();
  await b.pedir('PUT', '/pendientes', { entregas: [
    { ...entrega(enHoras(12)), titulo: 'Para hoy' }, { ...entrega(enHoras(60), 'TAREA:2'), titulo: 'Para luego' },
  ] }, auth);
  await b.cron(); // 6 a. m.: solo el recordatorio por horas
  b.enviados.length = 0;
  aLas('2026-12-31T12:00:00Z');
  b.estado.respuesta = { ok: false, error_code: 500 };
  await b.cron();
  b.estado.respuesta = { ok: true };
  b.enviados.length = 0;
  await b.cron();
  await b.cron();
  assert.equal(b.enviados.length, 1);
  const { text } = b.enviados[0];
  assert.match(text, /ÚLTIMO DÍA: Matrícula financiera con 10%/);
  assert.match(text, /Mañana: Matrícula financiera ordinaria/);
  assert.match(text, />Para hoy</);
  assert.doesNotMatch(text, /Para luego/);
});

conReloj('sin nada que decir no escribe; el domingo en la noche manda la semana', async () => {
  const b = montar();
  aLas('2026-12-20T12:00:00Z');
  const auth = await b.vincular(1);
  await b.vincular(2);
  await b.pedir('PUT', '/pendientes', { entregas: [entrega(enHoras(100))] }, auth);
  b.enviados.length = 0;
  await b.cron();
  assert.equal(b.enviados.length, 0);
  aLas('2026-12-21T00:00:00Z'); // domingo 20, 7 p. m.
  await b.cron();
  await b.cron();
  assert.deepEqual(b.enviados.map(e => e.chat_id), ['1'], 'quien no tiene nada no recibe');
  assert.match(b.enviados[0].text, /esta semana[^]*Taller/);
});

conReloj('comandos: pendientes propios, semana y fechas', async () => {
  const b = montar();
  aLas('2026-12-13T15:00:00Z');
  await b.escribir('/pendientes', 1);
  assert.match(b.enviados.at(-1).text, /Primero vincula/);
  const auth = await b.vincular(1);
  await b.vincular(2);
  await b.pedir('PUT', '/pendientes', { entregas: [entrega(enHoras(300))] }, auth);
  await b.escribir('📝 Pendientes', 1);
  assert.match(b.enviados.at(-1).text, /Taller/);
  await b.escribir('/pendientes', 2);
  assert.match(b.enviados.at(-1).text, /No tienes entregas/);
  await b.escribir('/semana', 1);
  assert.match(b.enviados.at(-1).text, /Matrícula académica/);
  assert.doesNotMatch(b.enviados.at(-1).text, /Taller/);
  await b.escribir('/fechas', 3);
  assert.match(b.enviados.at(-1).text, /Próximas fechas FESC[^]*Matrícula financiera ordinaria/);
});

conReloj('agrupa por urgencia, escapa lo ajeno y cabe en un mensaje', async () => {
  const b = montar();
  aLas('2026-12-13T15:00:00Z');
  const auth = await b.vincular();
  await b.pedir('PUT', '/pendientes', { entregas: [
    { ...entrega(enHoras(5), 'a'), titulo: 'A <b> & "B"' }, entrega(enHoras(24), 'b'), entrega(enHoras(80), 'c'), entrega(enHoras(400), 'd'),
  ] }, auth);
  await b.escribir('/pendientes');
  const { text } = b.enviados.at(-1);
  assert.match(text, /HOY[^]*MAÑANA[^]*PRÓXIMOS 7 DÍAS[^]*MÁS ADELANTE/);
  assert.match(text, />A &lt;b&gt; &amp; &quot;B&quot;<\/a>/);
  await b.pedir('POST', '/avisos', { texto: '📌 Nueva <x>\nCálculo & más\nhttps://www.virtual.fesc.edu.co/moodle/a?b=1&c=2' }, auth);
  assert.equal(b.enviados.at(-1).text, '<b>📌 Nueva &lt;x&gt;</b>\nCálculo &amp; más\n'
    + '<a href="https://www.virtual.fesc.edu.co/moodle/a?b=1&amp;c=2">🔗 Abrir en el aula</a>');

  // peor caso: lista llena con textos larguísimos, cada día del semestre
  for (let dia = Date.parse('2026-12-13T12:00:00Z'); dia < Date.parse('2027-06-10'); dia += 86_400_000) {
    mock.timers.setTime(dia);
    await b.pedir('PUT', '/pendientes', { entregas: Array.from({ length: 12 }, (_, i) => (
      { ...entrega(enHoras(50 + i), `x${i}`), titulo: 'T'.repeat(200), curso: 'C'.repeat(120) })) }, auth);
    for (const orden of ['/semana', '/fechas']) {
      await b.escribir(orden);
      const visible = b.enviados.at(-1).text.replace(/<[^>]+>/g, '');
      assert.ok(visible.length <= 4096, `${orden} ${new Date(dia).toISOString()}: ${visible.length}`);
    }
  }
});

conReloj('/start ya vinculado muestra el menú en vez de otro código', async () => {
  const b = montar();
  await b.escribir('/start');
  assert.match(b.enviados.at(-1).text, /Tu código/);
  await b.vincular();
  await b.escribir('/start');
  assert.match(b.enviados.at(-1).text, /Tu app está vinculada/);
  assert.equal(b.DB.db.prepare('SELECT count(*) n FROM codigos').get().n, 0);
});

test('/desvincular borra los datos e invalida la app', async () => {
  const b = montar();
  const auth = await b.vincular();
  await b.escribir('/desvincular');
  assert.equal((await b.pedir('PUT', '/pendientes', { entregas: [] }, auth)).status, 401);
});

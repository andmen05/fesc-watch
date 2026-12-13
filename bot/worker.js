// Bot compartido de FESC Watch. Nunca recibe usuario, contraseña ni token del aula:
// guarda materia, título, enlace y fecha de las entregas pendientes, y reenvía avisos sin guardarlos.

import calendario from '../src/main/resources/calendario/2027-1.json' with { type: 'json' };

const AULA = 'https://www.virtual.fesc.edu.co/moodle/';
const ALFABETO = 'ABCDEFGHJKMNPQRSTUVWXYZ23456789'; // sin 0/O ni 1/I/L
const MINUTOS_CODIGO = 10;
const BOTON = '🔑 Generar código';
const BOTONES = { '📝 Pendientes': '/pendientes', '🗓️ Semana': '/semana', '📅 Fechas FESC': '/fechas', [BOTON]: '/codigo' };
const TECLADO = {
  keyboard: [['📝 Pendientes', '🗓️ Semana'], ['📅 Fechas FESC', BOTON]].map(f => f.map(text => ({ text }))),
  resize_keyboard: true,
};
const MAX_MENSAJES = 40; // por ejecución: el plan gratis permite 50 fetch y 50 consultas D1

export default {
  async fetch(req, env) {
    const ruta = `${req.method} ${new URL(req.url).pathname}`;
    try {
      switch (ruta) {
        case 'GET /configurar': return await configurar(req, env);
        case 'POST /telegram': return await webhook(req, env);
        case 'POST /vincular': return await vincular(req, env);
        case 'PUT /pendientes': return await conVinculo(req, env, guardarPendientes);
        case 'POST /avisos': return await conVinculo(req, env, reenviarAvisos);
        case 'DELETE /vinculo': return await conVinculo(req, env, async chat => {
          await borrar(env, chat);
          return json({ ok: true });
        });
        default: return json({ error: 'No existe' }, 404);
      }
    } catch (e) {
      if (e instanceof Invalido) return json({ error: e.message }, 400);
      console.error(e.message);
      return json({ error: 'Error interno' }, 500);
    }
  },

  async scheduled(_evento, env) {
    const t = ahora();
    const usados = await recordar(env, t);
    await resumir(env, t, MAX_MENSAJES - usados);
  },
};

class Invalido extends Error {}

const ahora = () => Math.floor(Date.now() / 1000);
const json = (datos, status = 200) => Response.json(datos, { status });

async function sha256(texto) {
  const h = await crypto.subtle.digest('SHA-256', new TextEncoder().encode(texto));
  return [...new Uint8Array(h)].map(b => b.toString(16).padStart(2, '0')).join('');
}

async function leer(req) {
  const texto = await req.text();
  if (texto.length > 200_000) throw new Invalido('Demasiados datos');
  try {
    const datos = JSON.parse(texto);
    if (datos && typeof datos === 'object') return datos;
  } catch { /* cae al error de abajo */ }
  throw new Invalido('JSON no válido');
}

// ---------------------------------------------------------------- Telegram

async function telegram(env, metodo, cuerpo) {
  const base = env.API_TELEGRAM || 'https://api.telegram.org'; // se cambia solo en pruebas
  const r = await fetch(`${base}/bot${env.BOT_TOKEN}/${metodo}`, {
    method: 'POST',
    headers: { 'content-type': 'application/json' },
    body: JSON.stringify(cuerpo),
  });
  return r.json();
}

const enviar = (env, chat, texto, extra = {}) => telegram(env, 'sendMessage', {
  chat_id: chat, text: texto.slice(0, 4000), link_preview_options: { is_disabled: true }, ...extra,
});

/** Registra el webhook de este mismo Worker. Repetirlo no cambia nada. */
async function configurar(req, env) {
  const r = await telegram(env, 'setWebhook', {
    url: `${new URL(req.url).origin}/telegram`,
    secret_token: await sha256(`webhook:${env.BOT_TOKEN}`),
    allowed_updates: ['message'],
  });
  if (r.ok) {
    await telegram(env, 'setMyCommands', { commands: [
      { command: 'pendientes', description: 'Tus entregas, de la más urgente a la menos' },
      { command: 'semana', description: 'Entregas y fechas de los próximos 7 días' },
      { command: 'fechas', description: 'Matrícula, previos y trámites de la FESC' },
      { command: 'codigo', description: 'Vincular la app FESC Watch' },
      { command: 'desvincular', description: 'Borrar tus datos del bot' },
    ] });
  }
  return json({ ok: r.ok, detalle: r.description }, r.ok ? 200 : 502);
}

async function webhook(req, env) {
  if (req.headers.get('x-telegram-bot-api-secret-token') !== await sha256(`webhook:${env.BOT_TOKEN}`)) {
    return json({ error: 'No autorizado' }, 401);
  }
  const { message: m } = await leer(req);
  if (!m?.text || m.chat?.type !== 'private') return json({ ok: true });

  const chat = String(m.chat.id);
  const orden = BOTONES[m.text.trim()] ?? m.text.trim();
  if (orden.startsWith('/start') || orden === '/codigo') {
    await darCodigo(env, chat, m.chat.first_name || 'tu chat');
  } else if (orden === '/desvincular') {
    await borrar(env, chat);
    await enviar(env, chat, 'Listo: te desvinculé y borré tus entregas guardadas.');
  } else if (orden === '/pendientes' || orden === '/semana') {
    await responderEntregas(env, chat, orden === '/semana');
  } else if (orden === '/fechas') {
    const lista = proximasFechas(local(ahora()).dia);
    await enviar(env, chat, lista.length ? `📅 Próximas fechas FESC\n\n${lista.join('\n\n')}`
      : 'No tengo fechas oficiales próximas.', { reply_markup: TECLADO });
  } else {
    await enviar(env, chat, 'Puedo mostrarte:\n/pendientes: tus entregas\n/semana: los próximos 7 días\n'
      + '/fechas: matrícula, previos y trámites\n\n/codigo vincula la app y /desvincular borra tus datos.',
    { reply_markup: TECLADO });
  }
  return json({ ok: true });
}

async function darCodigo(env, chat, nombre) {
  const codigo = aleatorio(8);
  await env.DB.prepare(
    'INSERT OR REPLACE INTO codigos (chat_id, codigo, nombre, vence) VALUES (?, ?, ?, ?)',
  ).bind(chat, codigo, nombre, ahora() + MINUTOS_CODIGO * 60).run();
  await enviar(env, chat,
    `Tu código es:\n\n${codigo.slice(0, 4)}-${codigo.slice(4)}\n\n`
    + `Escríbelo en FESC Watch → Ajustes → Telegram. Vence en ${MINUTOS_CODIGO} minutos y sirve una sola vez. `
    + 'No se lo pases a nadie.\n\n'
    + 'Proyecto estudiantil, no oficial de la FESC. Aquí solo se guardan tus entregas pendientes '
    + '(materia, título, enlace y fecha), nunca tu contraseña del aula.',
    { reply_markup: TECLADO });
}

function aleatorio(largo) {
  let salida = '';
  while (salida.length < largo) {
    for (const b of crypto.getRandomValues(new Uint8Array(16))) {
      // 248 = 31 * 8: descartar el resto evita que unas letras salgan mas que otras
      if (b < 248 && salida.length < largo) salida += ALFABETO[b % 31];
    }
  }
  return salida;
}

// --------------------------------------------------------------------- app

async function vincular(req, env) {
  const { codigo } = await leer(req);
  const limpio = String(codigo ?? '').toUpperCase().replace(/[^A-Z0-9]/g, '');
  // DELETE ... RETURNING lo hace de un solo uso aunque lleguen dos a la vez
  const fila = await env.DB.prepare(
    'DELETE FROM codigos WHERE codigo = ? AND vence > ? RETURNING chat_id, nombre',
  ).bind(limpio, ahora()).first();
  if (!fila) return json({ error: 'El código no existe o ya venció. Pídele otro al bot.' }, 404);

  const secreto = [...crypto.getRandomValues(new Uint8Array(32))]
    .map(b => b.toString(16).padStart(2, '0')).join('');
  await env.DB.batch([
    env.DB.prepare('DELETE FROM entregas WHERE chat_id = ?').bind(fila.chat_id),
    env.DB.prepare('INSERT OR REPLACE INTO vinculos (chat_id, secreto_hash) VALUES (?, ?)')
      .bind(fila.chat_id, await sha256(secreto)),
  ]);
  await enviar(env, fila.chat_id, '✅ FESC Watch vinculado. Te recordaré tus entregas aunque el PC esté apagado.');
  return json({ secreto, nombre: fila.nombre });
}

async function conVinculo(req, env, accion) {
  const secreto = (req.headers.get('authorization') || '').replace(/^Bearer /, '');
  const fila = await env.DB.prepare('SELECT chat_id FROM vinculos WHERE secreto_hash = ?')
    .bind(await sha256(secreto)).first();
  if (!fila) return json({ error: 'Vínculo no válido' }, 401);
  return accion(fila.chat_id, req, env);
}

async function borrar(env, chat) {
  await env.DB.batch(['entregas', 'vinculos', 'codigos']
    .map(t => env.DB.prepare(`DELETE FROM ${t} WHERE chat_id = ?`).bind(chat)));
}

/** Reemplaza la lista completa: lo que ya no llega se entregó o se borró. */
async function guardarPendientes(chat, req, env) {
  const { entregas } = await leer(req);
  if (!Array.isArray(entregas) || entregas.length > 300) throw new Invalido('Lista no válida');
  const lista = JSON.stringify(entregas.map(e => {
    if (!e || typeof e.uid !== 'string' || !Number.isSafeInteger(e.due)) throw new Invalido('Entrega no válida');
    return {
      uid: e.uid.slice(0, 60),
      curso: String(e.curso ?? '').slice(0, 120),
      titulo: String(e.titulo ?? '').slice(0, 200),
      url: String(e.url ?? '').startsWith(AULA) ? e.url.slice(0, 300) : '',
      due: e.due,
    };
  }));
  await env.DB.batch([
    env.DB.prepare(`DELETE FROM entregas WHERE chat_id = ?1
      AND uid NOT IN (SELECT value ->> 'uid' FROM json_each(?2))`).bind(chat, lista),
    // el WHERE evita reescribir filas iguales; si cambia la fecha se vuelve a avisar
    env.DB.prepare(`INSERT INTO entregas (chat_id, uid, curso, titulo, url, due)
      SELECT ?1, value ->> 'uid', value ->> 'curso', value ->> 'titulo', value ->> 'url', value ->> 'due'
      FROM json_each(?2) WHERE true
      ON CONFLICT (chat_id, uid) DO UPDATE SET
        curso = excluded.curso, titulo = excluded.titulo, url = excluded.url, due = excluded.due,
        aviso = CASE WHEN excluded.due <> entregas.due THEN 999 ELSE entregas.aviso END
      WHERE excluded.due <> entregas.due OR excluded.titulo <> entregas.titulo
        OR excluded.curso <> entregas.curso OR excluded.url <> entregas.url`).bind(chat, lista),
  ]);
  return json({ ok: true });
}

async function reenviarAvisos(chat, req, env) {
  const { texto } = await leer(req);
  if (typeof texto !== 'string' || !texto.trim()) throw new Invalido('Aviso vacío');
  const r = await enviar(env, chat, texto);
  return json({ ok: r.ok }, r.ok ? 200 : 502);
}

// ------------------------------------------------------------ recordatorios

async function recordar(env, t) {
  await env.DB.batch([
    env.DB.prepare('DELETE FROM entregas WHERE due <= ?').bind(t),
    env.DB.prepare('DELETE FROM codigos WHERE vence <= ?').bind(t),
  ]);
  // shortcut: MAX_MENSAJES cada 5 min, usar Queues si se queda corto
  const { results } = await env.DB.prepare(`
    SELECT * FROM (
      SELECT *, CASE WHEN due - ?1 <= 3600 THEN 1 WHEN due - ?1 <= 21600 THEN 6
                     WHEN due - ?1 <= 86400 THEN 24 ELSE 48 END AS umbral
      FROM entregas WHERE due <= ?1 + 172800)
    WHERE aviso > umbral ORDER BY due LIMIT ${MAX_MENSAJES}`).bind(t).all();

  for (const e of results) {
    let r;
    try {
      r = await enviar(env, e.chat_id,
        `⏰ Vence en menos de ${e.umbral} h\n${e.curso}\n${e.titulo}\n${fechaHora(e.due)}${e.url ? `\n${e.url}` : ''}`
        + '\n\nSi ya la entregaste, abre la app para actualizar.');
    } catch {
      continue; // sin respuesta: se reintenta en 5 minutos
    }
    if (r.error_code === 403) {
      await borrar(env, e.chat_id); // bloqueó el bot
    } else if (r.ok || r.error_code === 400) {
      await env.DB.prepare('UPDATE entregas SET aviso = ? WHERE chat_id = ? AND uid = ? AND due = ?')
        .bind(e.umbral, e.chat_id, e.uid, e.due).run();
    } else {
      console.error('Telegram:', r.error_code, r.description);
      if (r.error_code === 429) break;
    }
  }
  return results.length;
}

// ------------------------------------------- fechas FESC, comandos y resumenes

const DIA = 86_400;
/** Días de anticipación por categoría: los mismos de RuleEngine.java. */
const ANTICIPACION = {
  MATRICULA: [1, 3, 7, 15, 30], EVALUACION: [1, 3, 7], TRAMITE: [1, 3], PERIODO: [1], INSTITUCIONAL: [1, 3, 7],
};

/** Fecha de Bogotá (UTC-5 todo el año). */
function local(t) {
  const d = new Date((t - 5 * 3600) * 1000);
  return { dia: d.toISOString().slice(0, 10), hora: d.getUTCHours(), domingo: d.getUTCDay() === 0 };
}

const finDelDia = dia => Date.parse(`${dia}T23:59:59-05:00`) / 1000;
const diasHasta = (hoy, dia) => Math.round((Date.parse(dia) - Date.parse(hoy)) / (DIA * 1000));
const fechaHora = t => new Date(t * 1000).toLocaleString('es-CO', {
  timeZone: 'America/Bogota', weekday: 'long', day: 'numeric', month: 'long', hour: 'numeric', minute: '2-digit',
});
const fechaCorta = dia => new Date(dia).toLocaleDateString('es-CO', {
  timeZone: 'UTC', weekday: 'short', day: 'numeric', month: 'short',
});
const rango = e => (e.desde === e.hasta ? fechaCorta(e.desde) : `${fechaCorta(e.desde)} a ${fechaCorta(e.hasta)}`);
const textoFecha = (titulo, e) => `• ${titulo}\n  ${rango(e)}${e.detalle ? `\n  ${e.detalle}` : ''}`;
const textoEntrega = e => `• ${e.titulo}\n  ${e.curso}\n  ${fechaHora(e.due)}`;
const conCierre = e => e.categoria === 'MATRICULA' || e.categoria === 'TRAMITE';

/** Lo que toca avisar exactamente hoy. */
function fechasDeHoy(hoy) {
  return calendario.eventos.flatMap(e => {
    const inicio = diasHasta(hoy, e.desde);
    const fin = diasHasta(hoy, e.hasta);
    let cuando;
    if (inicio > 0) {
      if (ANTICIPACION[e.categoria].includes(inicio)) cuando = inicio === 1 ? 'Mañana' : `En ${inicio} días`;
    } else if (conCierre(e) && fin === 0) cuando = 'ÚLTIMO DÍA';
    else if (inicio === 0) cuando = 'Hoy empieza';
    else if (conCierre(e) && fin === 1) cuando = 'Cierra mañana';
    else if (conCierre(e) && fin === 3) cuando = 'Cierra en 3 días';
    return cuando ? [textoFecha(`${cuando}: ${e.titulo}`, e)] : [];
  });
}

/** Lo que empieza o, si tiene plazo, cierra en los próximos 7 días. */
function fechasDeLaSemana(hoy) {
  const cerca = dia => diasHasta(hoy, dia) >= 0 && diasHasta(hoy, dia) <= 7;
  return calendario.eventos.filter(e => cerca(e.desde) || (conCierre(e) && cerca(e.hasta)))
    .sort((a, b) => a.desde.localeCompare(b.desde)).map(e => textoFecha(e.titulo, e));
}

/** Las 8 siguientes; un periodo ya iniciado no es una fecha próxima. */
function proximasFechas(hoy) {
  return calendario.eventos.filter(e => (e.categoria === 'PERIODO' ? e.desde : e.hasta) >= hoy)
    .sort((a, b) => a.desde.localeCompare(b.desde)).slice(0, 8)
    .map(e => textoFecha(e.desde <= hoy ? `En curso: ${e.titulo}` : e.titulo, e));
}

function armarResumen(titulo, entregas, fechas) {
  const partes = [titulo];
  if (entregas.length) partes.push(`📝 Entregas\n${entregas.map(textoEntrega).join('\n')}`);
  if (fechas.length) partes.push(`📅 Fechas FESC\n${fechas.join('\n')}`);
  return partes.join('\n\n');
}

async function responderEntregas(env, chat, semana) {
  const t = ahora();
  const vinculo = await env.DB.prepare('SELECT 1 AS si FROM vinculos WHERE chat_id = ?').bind(chat).first();
  if (!vinculo) {
    await enviar(env, chat, 'Primero vincula la app con /codigo. Mientras tanto puedes ver /fechas.',
      { reply_markup: TECLADO });
    return;
  }
  const { results } = await env.DB.prepare(
    'SELECT curso, titulo, due FROM entregas WHERE chat_id = ? AND due > ? AND due <= ? ORDER BY due LIMIT 15',
  ).bind(chat, t, semana ? t + 7 * DIA : Number.MAX_SAFE_INTEGER).all();
  const fechas = semana ? fechasDeLaSemana(local(t).dia) : [];
  const texto = results.length || fechas.length
    ? armarResumen(semana ? '🗓️ Próximos 7 días' : '📝 Tus pendientes', results, fechas)
    : semana ? '🎉 Nada para los próximos 7 días.' : '🎉 No tienes entregas pendientes.';
  await enviar(env, chat, `${texto}\n\nSegún la última vez que la app se actualizó.`, { reply_markup: TECLADO });
}

/** 7 a. m.: lo de hoy. Domingo 7 p. m.: la semana. Si no hay nada, no escribe. */
async function resumir(env, t, cupo) {
  const { dia, hora, domingo } = local(t);
  const manana = hora >= 7 && hora < 12;
  const semana = domingo && hora >= 19 && hora < 22;
  if (cupo <= 0 || (!manana && !semana)) return;

  const clave = `${dia}${semana ? 'b' : 'a'}`; // 'b' va después de 'a': se comparan como texto
  const fechas = semana ? fechasDeLaSemana(dia) : fechasDeHoy(dia);
  const { results } = await env.DB.prepare(`
    SELECT chat_id, (SELECT json_group_array(json_object('curso', curso, 'titulo', titulo, 'due', due))
      FROM (SELECT * FROM entregas e WHERE e.chat_id = v.chat_id AND due > ?2 AND due <= ?3 ORDER BY due LIMIT 15)
    ) AS lista
    FROM vinculos v WHERE resumen < ?1 AND (?4 OR EXISTS (
      SELECT 1 FROM entregas e WHERE e.chat_id = v.chat_id AND due > ?2 AND due <= ?3))
    LIMIT ?5`).bind(clave, t, semana ? t + 7 * DIA : finDelDia(dia), fechas.length ? 1 : 0, cupo).all();

  for (const v of results) {
    let r;
    try {
      r = await enviar(env, v.chat_id,
        armarResumen(semana ? '🗓️ Lo que viene esta semana' : '☀️ Para hoy', JSON.parse(v.lista), fechas),
        { reply_markup: TECLADO });
    } catch {
      continue; // sin respuesta: se reintenta en 5 minutos
    }
    if (r.error_code === 403) {
      await borrar(env, v.chat_id); // bloqueó el bot
    } else if (r.ok || r.error_code === 400) {
      await env.DB.prepare('UPDATE vinculos SET resumen = ? WHERE chat_id = ?').bind(clave, v.chat_id).run();
    } else {
      console.error('Telegram:', r.error_code, r.description);
      if (r.error_code === 429) break;
    }
  }
}

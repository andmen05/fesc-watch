// Bot compartido de FESC Watch. Nunca recibe usuario, contraseña ni token del aula:
// guarda materia, título, enlace y fecha de las entregas pendientes, y reenvía avisos sin guardarlos.

import calendario from '../src/main/resources/calendario/2027-1.json' with { type: 'json' };

const AULA = 'https://www.virtual.fesc.edu.co/moodle/';
const ALFABETO = 'ABCDEFGHJKMNPQRSTUVWXYZ23456789'; // sin 0/O ni 1/I/L
const MINUTOS_CODIGO = 10;
const BOTONES = {
  '📝 Pendientes': '/pendientes', '🗓️ Semana': '/semana', '📅 Fechas FESC': '/fechas',
  '❓ Ayuda': '/ayuda', '🔑 Vincular la app': '/codigo',
  '🔑 Generar código': '/codigo', // botón anterior: sigue en los chats que no han recibido el teclado nuevo
};
const teclado = (...filas) => ({ reply_markup: {
  keyboard: filas.map(f => f.map(text => ({ text }))), resize_keyboard: true,
} });
const CON_VINCULO = teclado(['📝 Pendientes', '🗓️ Semana'], ['📅 Fechas FESC', '❓ Ayuda']);
const SIN_VINCULO = teclado(['🔑 Vincular la app'], ['📅 Fechas FESC', '❓ Ayuda']);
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

const escapar = s => s.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
const corto = (s, max) => (s.length > max ? `${s.slice(0, max - 1).trimEnd()}…` : s);

/** `html` ya viene con lo ajeno pasado por escapar(). No se recorta aquí: cortaría una etiqueta. */
const enviar = (env, chat, html, extra = {}) => telegram(env, 'sendMessage', {
  chat_id: chat, text: html, parse_mode: 'HTML', link_preview_options: { is_disabled: true }, ...extra,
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
      { command: 'ayuda', description: 'Qué puedo hacer y cuándo te escribo' },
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
  const vinculado = !!await env.DB.prepare('SELECT 1 AS si FROM vinculos WHERE chat_id = ?').bind(chat).first();
  const menu = vinculado ? CON_VINCULO : SIN_VINCULO;
  if (orden === '/codigo' || (orden.startsWith('/start') && !vinculado)) {
    await darCodigo(env, chat, m.chat.first_name || 'tu chat', menu);
  } else if (orden === '/desvincular') {
    await borrar(env, chat);
    await enviar(env, chat, '👋 <b>Desvinculado</b>\n\nBorré tus entregas y ya no te enviaré avisos.', SIN_VINCULO);
  } else if (orden === '/pendientes' || orden === '/semana') {
    if (vinculado) await responderEntregas(env, chat, orden === '/semana');
    else {
      await enviar(env, chat, '🔒 <b>Primero vincula la app</b>\n\nToca <b>🔑 Vincular la app</b> y te doy un código. '
        + 'Mientras tanto puedes ver las fechas de la FESC.', menu);
    }
  } else if (orden === '/fechas') {
    await enviar(env, chat, proximasFechas(local(ahora()).dia), menu);
  } else {
    await enviar(env, chat, ayuda(vinculado), menu);
  }
  return json({ ok: true });
}

const ayuda = vinculado => `👋 <b>FESC Watch</b>
${vinculado ? '✅ Tu app está vinculada.' : '🔑 Aún no vinculas la app: usa /codigo.'}

<b>Consultar</b>
📝 /pendientes: todas tus entregas
🗓️ /semana: los próximos 7 días
📅 /fechas: matrícula, previos y trámites

<b>Te escribo solo</b>
⏰ 48, 24, 6 y 1 h antes de cada entrega
☀️ 7 a. m., si hay algo para hoy
🗓️ Domingo 7 p. m., con tu semana

<b>Tu cuenta</b>
🔑 /codigo: ${vinculado ? 'vincular otro PC (reemplaza al actual)' : 'vincular la app'}
🗑️ /desvincular: borrar tus datos`;

async function darCodigo(env, chat, nombre, menu) {
  const codigo = aleatorio(8);
  await env.DB.prepare(
    'INSERT OR REPLACE INTO codigos (chat_id, codigo, nombre, vence) VALUES (?, ?, ?, ?)',
  ).bind(chat, codigo, nombre, ahora() + MINUTOS_CODIGO * 60).run();
  await enviar(env, chat,
    `🔑 <b>Tu código</b> (tócalo para copiarlo)\n\n<code>${codigo.slice(0, 4)}-${codigo.slice(4)}</code>\n\n`
    + '1. Abre FESC Watch en tu PC\n2. Entra a <b>Ajustes → Telegram</b>\n3. Pega el código\n\n'
    + `⏳ Vence en ${MINUTOS_CODIGO} minutos y sirve una sola vez. No se lo pases a nadie.\n\n`
    + '<i>Proyecto estudiantil, no oficial de la FESC. Solo guardo tus entregas pendientes '
    + '(materia, título, enlace y fecha), nunca tu contraseña del aula.</i>', menu);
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
  await enviar(env, fila.chat_id, '✅ <b>¡Listo, quedó vinculado!</b>\n\n'
    + 'Te recordaré tus entregas aunque el PC esté apagado.\n\n👇 Usa los botones para consultar cuando quieras.', CON_VINCULO);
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
  // cada aviso llega como título, detalle y enlace en líneas aparte
  const html = texto.slice(0, 4000).split('\n\n').map(aviso => aviso.split('\n').map((linea, i) => {
    if (i === 0) return `<b>${escapar(linea)}</b>`;
    return linea.startsWith(AULA) ? enlace(linea, '🔗 Abrir en el aula') : escapar(linea);
  }).join('\n')).join('\n\n');
  const r = await enviar(env, chat, html);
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
        `${e.umbral <= 6 ? '🔴' : '⏰'} <b>Vence en menos de ${e.umbral} h</b>\n\n${textoEntrega(e, t)}`
        + `${e.url ? `\n\n${enlace(e.url, '🔗 Abrir en el aula')}` : ''}`
        + '\n\n<i>¿Ya la entregaste? Abre la app para actualizar.</i>');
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
const horaDe = t => new Date(t * 1000).toLocaleTimeString('es-CO', {
  timeZone: 'America/Bogota', hour: 'numeric', minute: '2-digit',
});
const fechaCorta = dia => new Date(dia).toLocaleDateString('es-CO', {
  timeZone: 'UTC', weekday: 'short', day: 'numeric', month: 'short',
});
const rango = e => (e.desde === e.hasta ? fechaCorta(e.desde) : `${fechaCorta(e.desde)} a ${fechaCorta(e.hasta)}`);
const enDias = n => (n === 0 ? 'hoy' : n === 1 ? 'mañana' : `en ${n} días`);
const enlace = (url, texto) => `<a href="${escapar(url)}">${texto}</a>`;

function textoFecha(e, titulo = e.titulo, estado = '') {
  return `<b>${escapar(titulo)}</b>\n🗓 ${rango(e)}${estado && ` · ${estado}`}${e.detalle ? `\n<i>${escapar(e.detalle)}</i>` : ''}`;
}

function textoEntrega(e, t) {
  const titulo = escapar(corto(e.titulo, 90));
  const dia = local(e.due).dia;
  const horas = Math.floor((e.due - t) / 3600);
  const falta = horas < 1 ? 'en menos de 1 h' : horas < 24 ? `en ${horas} h` : enDias(diasHasta(local(t).dia, dia));
  return `<b>${e.url ? enlace(e.url, titulo) : titulo}</b>\n📘 ${escapar(corto(e.curso, 60))}\n`
    + `🕐 ${fechaCorta(dia)}, ${horaDe(e.due)} · ${falta}`;
}

const MAX_LISTA = 10; // con títulos largos, más pasarían los 4096 caracteres de Telegram
const GRUPOS = [[0, '🔴 HOY'], [1, '🟠 MAÑANA'], [7, '🟡 PRÓXIMOS 7 DÍAS'], [Infinity, '🟢 MÁS ADELANTE']];

/** Entregas, ya ordenadas por fecha, bajo su nivel de urgencia. */
function agrupar(entregas, t) {
  const partes = [];
  let previo;
  for (const e of entregas.slice(0, MAX_LISTA)) {
    const dias = diasHasta(local(t).dia, local(e.due).dia);
    const grupo = GRUPOS.find(([max]) => dias <= max)[1];
    partes.push((grupo === previo ? '' : `<b>${grupo}</b>\n\n`) + textoEntrega(e, t));
    previo = grupo;
  }
  if (entregas.length > MAX_LISTA) partes.push('➕ Hay más: míralas en la app.');
  return partes;
}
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
    return cuando ? [textoFecha(e, `${cuando}: ${e.titulo}`)] : [];
  });
}

/** Lo que empieza o, si tiene plazo, cierra en los próximos 7 días. */
function fechasDeLaSemana(hoy) {
  const cerca = dia => diasHasta(hoy, dia) >= 0 && diasHasta(hoy, dia) <= 7;
  return calendario.eventos.filter(e => cerca(e.desde) || (conCierre(e) && cerca(e.hasta)))
    .sort((a, b) => a.desde.localeCompare(b.desde)).map(e => textoFecha(e, e.titulo, estadoFecha(hoy, e)));
}

const estadoFecha = (hoy, e) => (e.desde > hoy ? `empieza ${enDias(diasHasta(hoy, e.desde))}`
  : `termina ${enDias(diasHasta(hoy, e.hasta))}`);

/** Las 8 siguientes; un periodo ya iniciado no es una fecha próxima. */
function proximasFechas(hoy) {
  const lista = calendario.eventos.filter(e => (e.categoria === 'PERIODO' ? e.desde : e.hasta) >= hoy)
    .sort((a, b) => a.desde.localeCompare(b.desde)).slice(0, 8);
  if (!lista.length) return '📅 No tengo fechas oficiales próximas.';
  const seccion = (titulo, eventos) => (eventos.length
    ? [`<b>${titulo}</b>`, ...eventos.map(e => textoFecha(e, e.titulo, estadoFecha(hoy, e)))] : []);
  return ['📅 <b>Próximas fechas FESC</b>',
    ...seccion('🟢 EN CURSO', lista.filter(e => e.desde <= hoy)),
    ...seccion('⏭️ LO QUE VIENE', lista.filter(e => e.desde > hoy))].join('\n\n');
}

function armarResumen(titulo, entregas, fechas, t) {
  return [`<b>${titulo}</b>`, ...agrupar(entregas, t),
    ...(fechas.length ? ['📅 <b>FECHAS FESC</b>', ...fechas] : [])].join('\n\n');
}

async function responderEntregas(env, chat, semana) {
  const t = ahora();
  const { results } = await env.DB.prepare(
    `SELECT curso, titulo, url, due FROM entregas WHERE chat_id = ? AND due > ? AND due <= ? ORDER BY due LIMIT ${MAX_LISTA + 1}`,
  ).bind(chat, t, semana ? t + 7 * DIA : Number.MAX_SAFE_INTEGER).all();
  const fechas = semana ? fechasDeLaSemana(local(t).dia) : [];
  const texto = results.length || fechas.length
    ? armarResumen(semana ? '🗓️ Próximos 7 días' : '📝 Tus pendientes', results, fechas, t)
    : semana ? '🎉 <b>Semana libre</b>\n\nNada para los próximos 7 días.'
      : '🎉 <b>¡Vas al día!</b>\n\nNo tienes entregas pendientes.';
  await enviar(env, chat, `${texto}\n\n<i>Según la última vez que la app se actualizó.</i>`, CON_VINCULO);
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
    SELECT chat_id, (SELECT json_group_array(json_object('curso', curso, 'titulo', titulo, 'url', url, 'due', due))
      FROM (SELECT * FROM entregas e WHERE e.chat_id = v.chat_id AND due > ?2 AND due <= ?3 ORDER BY due LIMIT ${MAX_LISTA + 1})
    ) AS lista
    FROM vinculos v WHERE resumen < ?1 AND (?4 OR EXISTS (
      SELECT 1 FROM entregas e WHERE e.chat_id = v.chat_id AND due > ?2 AND due <= ?3))
    LIMIT ?5`).bind(clave, t, semana ? t + 7 * DIA : finDelDia(dia), fechas.length ? 1 : 0, cupo).all();

  for (const v of results) {
    let r;
    try {
      r = await enviar(env, v.chat_id,
        armarResumen(semana ? '🗓️ Lo que viene esta semana' : '☀️ Para hoy', JSON.parse(v.lista), fechas, t),
        CON_VINCULO);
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

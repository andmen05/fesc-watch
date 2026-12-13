# Bot compartido de FESC Watch

Un solo bot para todos. Corre en Cloudflare Workers (plan gratuito) y recuerda las
entregas a 48, 24, 6 y 1 h aunque el PC esté apagado.

## Publicarlo (una sola vez, lo hace quien administra el bot)

1. En Telegram, crea el bot con `@BotFather` (`/newbot`) y guarda el token.
2. Crea una cuenta en https://dash.cloudflare.com. Desde esta carpeta:

   ```
   npx wrangler@4 login
   npx wrangler@4 d1 create fesc-watch
   ```

3. Pega el `database_id` que imprime en `wrangler.toml` y sigue:

   ```
   npx wrangler@4 d1 execute fesc-watch --remote --file=schema.sql
   npx wrangler@4 deploy
   npx wrangler@4 secret put BOT_TOKEN
   ```

   El último comando pide el token del bot: queda como secreto en Cloudflare, nunca en el código.

4. Abre `https://TU-WORKER.workers.dev/configurar` en el navegador. Debe responder `"ok": true`.
5. En `src/main/java/co/fesc/watch/notify/Telegram.java` pon la dirección del Worker
   (sin `/` al final) en `BOT` y el usuario del bot (sin `@`) en `USUARIO_BOT`.
   Luego ejecuta `package.cmd`.

## Actualizarlo

`npx wrangler@4 deploy` desde esta carpeta. El calendario FESC sale de
`src/main/resources/calendario/2027-1.json`: cada semestre hay que cambiar el archivo, el `import`
de `worker.js` y volver a publicar, o el bot se queda sin fechas.

## Qué recibe

- **Guarda**: id del chat, nombre de Telegram (solo mientras el código espera), y materia,
  título, enlace y fecha de las entregas pendientes. Se borran al vencer.
- **Reenvía sin guardar**: los avisos de la app (tarea nueva, cambio de fecha, "nota
  publicada" sin la calificación).
- **Nunca recibe**: usuario, contraseña ni token del aula.

`/desvincular` en el bot, o **Desvincular** en Ajustes, borra todo.

## Pruebas

`npm test` (necesita Node 24 o superior, sin dependencias).

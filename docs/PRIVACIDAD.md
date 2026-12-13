# Política de privacidad de FESC Watch

Última actualización: 13 de diciembre de 2026

FESC Watch es un proyecto estudiantil, no oficial. La FESC no lo administra ni lo respalda.
Esta política explica qué datos usa, dónde quedan y cómo borrarlos.

Responsable del tratamiento: Autor de FESC Watch. Contacto: los "issues" del proyecto en GitHub.

## En resumen

- Tu contraseña se guarda cifrada en tu PC y solo se envía al Aula Virtual de la FESC.
- Sin Telegram, la app no habla con ningún otro servidor.
- El bot de Telegram es opcional y nunca recibe tu usuario, tu contraseña ni tus notas.
- No hay publicidad, estadísticas de uso ni venta de datos.

## Qué se guarda en tu PC

Todo queda en la carpeta %APPDATA%\FescWatch:

- Tu usuario, tu contraseña, tu nombre y el acceso que entrega el aula, cifrados.
- La última copia de tus cursos, tareas, material y notas, sin cifrar, para abrir rápido.
- Los avisos que ya viste y tus ajustes, sin cifrar.
- El vínculo con Telegram, cifrado, solo si lo activas.

El cifrado evita que la contraseña se lea a simple vista. No protege contra alguien que ya
puede usar tu cuenta de Windows: no instales la app en un computador compartido.

## Qué guarda el bot de Telegram (solo si lo vinculas)

- El identificador de tu chat.
- Tu nombre de Telegram, mientras el código de vinculación espera (vence en 10 minutos).
- De cada entrega pendiente: materia, título, enlace y fecha.
- Qué recordatorios ya te envió, para no repetirlos.

Los demás avisos (tarea nueva, cambio de fecha, nota publicada) pasan por el bot sin
guardarse, y el de nota publicada no lleva la calificación.

## Para qué se usan

Solo para mostrarte tus tareas y recordártelas.

## Quién más los procesa

- Aula Virtual de la FESC: recibe tu usuario y contraseña, igual que cuando entras por la web.
- Telegram: entrega los mensajes del bot.
- Cloudflare: aloja el bot y su base de datos.

Los dos últimos solo intervienen si vinculas Telegram, y pueden procesar datos fuera de
Colombia según sus propias políticas. Al vincular el bot autorizas este tratamiento.
Quien administra el bot puede ver los datos que el bot guarda.

## Cuánto tiempo

- Las entregas se borran del bot cuando vencen o cuando la app ve que ya las entregaste.
- El vínculo dura hasta que lo borres. Si bloqueas el bot, se borra cuando intente escribirte.
- Lo de tu PC dura hasta que cierres sesión o borres la carpeta.

## Cómo borrar todo

- En tu PC: Ajustes, Cerrar sesión. También intenta borrar tus datos del bot.
- En el bot: escribe /desvincular. Funciona aunque ya no tengas la app.
- Al desinstalar, el programa pregunta si también borra tus datos del equipo.

## Tus derechos

Según la Ley 1581 de 2012 de Colombia puedes conocer, actualizar, corregir y borrar tus
datos, y retirar tu autorización en cualquier momento. Con /pendientes ves las entregas que
el bot guarda. Para lo demás, abre un "issue" en la página del proyecto en GitHub, sin
escribir allí datos personales porque es pública. También puedes acudir a la
Superintendencia de Industria y Comercio.

## Cambios

Si cambia lo que se guarda o a quién se envía, se actualizará esta página y su fecha.

# Cambios

## 1.1.0

- Si falla internet o el aula, la app conserva tus tareas, lo dice en pantalla y reintenta sola.
  Antes podía vaciar la lista y mostrar que ibas al día.
- Vuelven a aparecer los cuestionarios y eventos del calendario del aula: la app pedía más de los
  que el aula acepta y se quedaba sin ninguno.
- Sin conexión también avisa lo que está por vencer.
- Los avisos urgentes salen primero y ya no se pierden detrás del material nuevo.
- La campana guarda todos los avisos y abre la tarea de cada uno.
- Bienvenida la primera vez: qué hace la app, cómo avisa y cómo vincular Telegram.
- Abrir al encender el PC se activa desde la bienvenida o desde Ajustes.
- Menú de cinco secciones: Inicio, Tareas, Calendario, Material y Notas. La agenda y las fechas
  oficiales están en Calendario; la calculadora, en Notas.
- Inicio muestra los próximos 7 días por urgencia, y los números de arriba abren su lista.
- El buscador busca en todas las secciones y no exige tildes.
- "Ya la entregué" se puede deshacer en Tareas, Entregadas.
- La app recuerda el tema claro u oscuro, y los cursos nuevos aparecen sin reiniciarla.

## Bot de Telegram (2026-12-13)

No hay que actualizar la app.

- Entregas agrupadas por urgencia (hoy, mañana, 7 días, más adelante), con enlace al aula y cuánto falta.
- Fechas FESC separadas entre lo que está en curso y lo que viene.
- Botones según estés vinculado o no, y `/ayuda` con todo lo que hace el bot.
- `/start` ya no genera otro código si la app está vinculada: para eso está `/codigo`.

## 1.0.0

Primera versión pública.

- Tareas, cuestionarios, material y notas del Aula Virtual en una sola ventana.
- Avisos 48, 24, 6 y 1 hora antes, y cuando hay tarea nueva, cambio de fecha o nota publicada.
- Fechas oficiales del periodo 2027-1 y agenda de 30 días.
- Panel junto al reloj con la semana, las próximas entregas y la siguiente fecha oficial.
- Calculadora de notas y exportación a calendario (`.ics`).
- Bot de Telegram opcional, con recordatorios aunque el PC esté apagado.
- Instalador para Windows y versión portable, con Java incluido.

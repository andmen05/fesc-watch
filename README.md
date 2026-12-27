<p align="center"><img src="src/main/resources/icono/256.png" width="112" alt="Logo de FESC Watch"></p>

<h1 align="center">FESC Watch</h1>

<p align="center">Tus tareas del Aula Virtual de la FESC en un solo lugar, con avisos antes de que venzan.</p>

<p align="center">
  <a href="../../releases/latest"><b>Descargar para Windows</b></a> ·
  <a href="https://t.me/fescwatcbot">Bot de Telegram</a> ·
  <a href="docs/PRIVACIDAD.md">Privacidad</a> ·
  <a href="docs/TERMINOS.md">Términos</a>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Windows-10%20y%2011-0078D4" alt="Windows 10 y 11">
  <img src="https://img.shields.io/badge/Java-21-B07219" alt="Java 21">
  <a href="LICENSE"><img src="https://img.shields.io/badge/licencia-MIT-2E7D32" alt="Licencia MIT"></a>
</p>

> Proyecto estudiantil, **no oficial**: la FESC no lo administra ni lo respalda.

![Inicio en tema oscuro](docs/capturas/inicio-oscuro.jpg)

| Calendario | Fechas oficiales | Tema claro |
|---|---|---|
| ![Calendario](docs/capturas/agenda.jpg) | ![Fechas oficiales](docs/capturas/fechas.jpg) | ![Inicio en tema claro](docs/capturas/inicio-claro.jpg) |

<sub>Capturas con datos de ejemplo.</sub>

**Contenido:** [Instalar](#instalar-) · [Qué hace](#qué-hace-) · [Telegram](#avisos-en-telegram-) ·
[Tus datos](#tus-datos-) · [Desarrollo](#para-desarrolladores-) · [Pruebas](#ejecutar-las-pruebas-) ·
[Contribuir](#contribuir-) · [Licencia](#licencia-)

## Instalar 🚀

1. Descarga `FESC-Watch-Instalador.exe` desde [Releases](../../releases/latest).
2. Ábrelo y sigue los pasos. No pide permisos de administrador ni tener Java.
3. Abre **FESC Watch** desde el escritorio y entra con tu usuario del aula.

Si Windows muestra "Windows protegió su PC", es porque el instalador no tiene firma digital
de pago. Comprueba que lo bajaste de esta página y elige **Más información → Ejecutar de
todas formas**.

¿Prefieres no instalar? Baja `FESC-Watch-portable.zip`, descomprímelo y abre `FESC Watch.exe`.

Para quitarlo: **Configuración de Windows → Aplicaciones → FESC Watch → Desinstalar**.

## Qué hace ✨

- **Reúne tus pendientes**: tareas y cuestionarios ordenados por vencimiento, sin lo de
  semestres anteriores. Inicio muestra los próximos 7 días; Tareas, todo lo demás.
- **Avisa a tiempo**: 48, 24, 6 y 1 hora antes, y cuando hay tarea nueva, material nuevo,
  cambio de fecha o nota publicada.
- **Fechas oficiales**: matrícula, recargos, previos, finales y trámites, con cuenta atrás.
- **Calendario**: tu semana, los próximos 30 días y las fechas oficiales en un solo lugar.
- **Sin conexión**: conserva tus tareas, te dice de cuándo son y sigue avisando lo que vence.
- **Calculadora de notas**: te dice cuánto necesitas para llegar a la nota que quieres.
- **Panel junto al reloj**: un clic en el icono muestra tu semana, las próximas entregas y la
  siguiente fecha oficial, sin abrir la ventana.
- **Ya la entregué**: silencia lo que entregaste por fuera del aula. Se puede deshacer.
- **Exporta a tu calendario**: un archivo `.ics` para iPhone, Google Calendar u Outlook.
- **No molesta de noche**: de 23:00 a 07:00 solo pasa lo urgente (se puede apagar).

Al cerrar la ventana, la app sigue en la bandeja, junto al reloj. Para cerrarla del todo:
clic en el icono → **Salir**.

## Avisos en Telegram 📨

Opcional. Sirve para recibir recordatorios con el PC **apagado**.

1. Abre [@fescwatcbot](https://t.me/fescwatcbot) y envía `/start`: te da un código que vence
   en 10 minutos.
2. En la app: **Ajustes → Telegram → Vincular con código**.

| Cuándo | Qué te llega |
|---|---|
| 48, 24, 6 y 1 h antes | Cada entrega pendiente |
| 7 a. m. | Lo que vence ese día y las fechas FESC, si hay algo |
| Domingo, 7 p. m. | Lo que viene en la semana |

Comandos: `/pendientes`, `/semana`, `/fechas`, `/ayuda`, `/codigo` y `/desvincular`. También hay botones.

El bot recuerda lo último que le envió la app. Las tareas nuevas, los cambios de fecha y las
notas llegan cuando la app está abierta.

## Tus datos 🔒

- Tu contraseña se guarda cifrada en tu PC y solo se envía al aula de la FESC.
- El bot nunca la recibe. Solo guarda tu chat y tus entregas pendientes (materia, título,
  enlace y fecha).
- Para borrar todo: **Ajustes → Cerrar sesión** en la app y `/desvincular` en el bot.

Detalle completo: [Política de privacidad](docs/PRIVACIDAD.md) y [Términos de uso](docs/TERMINOS.md).

## Detalles de uso 📖

<details>
<summary>Cuándo avisa exactamente</summary>

| Aviso | Cuándo |
|---|---|
| Tarea nueva | Aparece una tarea que no estaba en la revisión anterior |
| Material nuevo | Se publica un archivo, guía o enlace |
| Cambio de fecha | El profesor mueve la fecha de entrega |
| Vence en 48 / 24 / 6 / 1 h | Solo si todavía no has entregado |
| Plazo vencido | Pasó el cierre sin entrega, en los últimos 3 días |
| Nota publicada | El profesor califica |
| Matrícula | A 30, 15, 7, 3 y 1 día, el primer día y el último |
| Previos y finales | A 7, 3 y 1 día, y el primer día |
| Trámites | A 3 y 1 día, y el primer día |

</details>

<details>
<summary>Atajos de teclado</summary>

| Atajo | Acción |
|---|---|
| `Ctrl+F` | Ir al buscador |
| `Ctrl+1` ... `Ctrl+5` | Abrir cada sección de la barra lateral |
| `Flecha arriba/abajo` | Moverse entre secciones y cursos |
| `Enter` / `Espacio` | Abrir la sección o el curso enfocado |
| `Esc` | Cerrar Ajustes o la calculadora |

</details>

<details>
<summary>Archivos que guarda en <code>%APPDATA%\FescWatch</code></summary>

| Archivo | Contenido |
|---|---|
| `session.bin` | Sesión del aula, cifrada |
| `telegram.bin` | Vínculo con el bot, cifrado (solo si lo activas) |
| `snapshot.json` | Última copia del aula, para abrir al instante |
| `state.json` | Avisos ya vistos y ajustes |
| `calendario.json` | Opcional: reemplaza el calendario incluido |

</details>

## Para desarrolladores 🔧

### Requisitos

Necesitas Windows, JDK 21 y Maven. Los `.cmd` buscan el JDK en `JAVA_HOME` (o `D:\jdk-21.0.6`)
y usan el Maven de NetBeans 24 o, si no está, el `mvn` del PATH.

### Compilar y abrir

```bat
build.cmd            :: compila target\fesc-watch.jar
run.cmd --demo       :: abre la app con datos de ejemplo, sin conectarse
package.cmd          :: genera el instalador y el zip en dist\
```

### Publicar una versión

`package.cmd` necesita [Inno Setup 6](https://jrsoftware.org/isinfo.php) para el instalador:
`winget install JRSoftware.InnoSetup`. Los dos archivos que deja en `dist\` son los que se
suben a Releases. La versión está en `package.cmd`.

### Otros comandos

| Comando | Qué hace |
|---|---|
| `run.cmd` | Abre la ventana normal |
| `run.cmd --demo --bienvenida` | Demo empezando por la bienvenida de la primera vez |
| `run.cmd --tray` | Arranca en la bandeja, sin ventana |
| `probe.cmd` | Diagnóstico en consola: cursos, tareas y vencimientos reales |
| `run.cmd --once` | Hace una sola revisión |
| `run.cmd --reset` | Borra la sesión y los datos locales |
| `autostart.cmd [bandeja\|off]` | Arranque con Windows de la copia en `dist\` |

### Estructura

| Carpeta | Contenido |
|---|---|
| `src/` | App de escritorio (Java, Swing y FlatLaf) |
| `bot/` | Bot de Telegram en Cloudflare Workers: [cómo publicarlo](bot/README.md) |
| `logo/` | Logo original y el icono de Windows |
| `docs/` | Políticas y capturas |
| `instalador.iss` | Instalador |

### Calendario académico

El periodo **2027-1 (presencial)** sale del PDF oficial *Calendario de actividades académicas
FPESF-1.2-4* (Acta 522 del 11-nov-2026) y vive en `src/main/resources/calendario/2027-1.json`.

Para un periodo nuevo, copia el archivo, ajusta la ruta en `CalendarioAcademico.cargar()` y en
el `import` de `bot/worker.js`, y publica de nuevo la app y el bot.

### Conexión con el aula

Usa la API oficial de la app móvil de Moodle (`moodle_mobile_app`), solo para leer:
`core_webservice_get_site_info`, `core_enrol_get_users_courses`, `core_course_get_contents`,
`mod_assign_get_assignments`, `mod_assign_get_submission_status` y
`core_calendar_get_action_events_by_timesort`. Si la FESC cerrara ese acceso, solo habría que
cambiar `MoodleClient`.

## Ejecutar las pruebas 🧪

Compila primero con `build.cmd`. Las de la app revisan la calculadora de notas, la lectura de
calificaciones, el panel de la bandeja, las fallas de conexión y el orden de los avisos:

```bat
java -ea -cp "target/test-classes;target/fesc-watch.jar" co.fesc.watch.ui.CalculadoraCheck
java -ea -cp "target/test-classes;target/fesc-watch.jar" co.fesc.watch.ui.NotaCheck
java -ea -cp "target/test-classes;target/fesc-watch.jar" co.fesc.watch.ui.PanelBandejaCheck
java -ea -cp "target/test-classes;target/fesc-watch.jar" co.fesc.watch.core.ConexionCheck
java -ea -cp "target/test-classes;target/fesc-watch.jar" co.fesc.watch.core.AvisosCheck
```

Las del bot necesitan Node 24 o superior:

```bat
cd bot
npm test
```

GitHub Actions ejecuta todas en cada push y pull request.

## Construido con 🛠️

- [Java 21](https://openjdk.org/projects/jdk/21/) y Swing: la app de escritorio
- [FlatLaf](https://github.com/JFormDesigner/FlatLaf): temas claro y oscuro
- [Gson](https://github.com/google/gson): lectura de las respuestas del aula
- [Maven](https://maven.apache.org/): compilación y dependencias
- [Cloudflare Workers](https://workers.cloudflare.com/) y D1: el bot de Telegram

## Contribuir 🖇️

Lee [CONTRIBUTING.md](CONTRIBUTING.md) antes de enviar un cambio.

- ¿Algo falla o tienes una idea? [Abre un issue](../../issues/new/choose), sin datos personales.
- ¿Encontraste un problema de seguridad? Sigue [SECURITY.md](SECURITY.md).

## Versiones 📌

Los números siguen [SemVer](https://semver.org/lang/es/). Los cambios de cada versión están en
[CHANGELOG.md](CHANGELOG.md) y las descargas en [Releases](../../releases).

## Autores ✒️

Las personas que han participado están en [Contributors](../../graphs/contributors).

## Licencia 📄

El código tiene [licencia MIT](LICENSE). Usa [FlatLaf](https://github.com/JFormDesigner/FlatLaf)
y [Gson](https://github.com/google/gson) (Apache 2.0); las descargas incluyen Java 21
de Oracle, con su propia licencia en la carpeta `runtime\legal`.
El nombre y las marcas de la FESC son de la institución.

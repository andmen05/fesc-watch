# Contribuir a FESC Watch

Gracias por querer ayudar. Los errores y las ideas van en los
[issues](../../issues/new/choose); las fallas de seguridad, por el canal de
[SECURITY.md](SECURITY.md).

## Enviar un cambio

1. Si es un cambio grande, abre primero un issue para acordarlo.
2. Haz un fork y crea una rama: `git checkout -b arreglo-agenda`.
3. Prueba la app sin tocar el aula real: `build.cmd` y luego `run.cmd --demo`.
4. Corre las [pruebas](README.md#ejecutar-las-pruebas-).
5. Abre el pull request. Explica qué cambia y por qué, con una captura si se ve en pantalla.

## Reglas

- El aula se usa **solo para leer**. No se aceptan cambios que entreguen, editen o borren algo.
- Nunca subas contraseñas, tokens, notas ni capturas con datos reales.
- Los textos de la app van en español y en lenguaje sencillo.
- Evita agregar dependencias si Java ya lo resuelve.
- Si cambia algo para quien usa la app, anótalo en [CHANGELOG.md](CHANGELOG.md).

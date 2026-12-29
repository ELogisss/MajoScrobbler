# MajoScrobbler v0.3.0-beta.10

Décima beta de la serie 0.3 con correcciones del tema personalizado, mejoras de navegación y optimización de compilación y CI.

## Cambios

- **Tema personalizado:** mejor contraste del check en la cuadrícula de semillas; el switch de Colores del sistema se muestra desactivado y apagado en Android 12 o inferior; la barra de tono deshabilitada no responde a accesibilidad; el resumen de Colores del sistema ya no se corta en móvil.
- **Textos:** corregido «Vivante» por «Vibrante».
- **Respaldo YAML:** `custom_color` rechaza valores hexadecimales malformados con un error claro.
- **Pestañas:** tocar una pestaña durante un fling redirige el pager sin que el arrastre anterior publique una página intermedia.
- **Barras del sistema:** los iconos de estado y navegación siguen el tema claro/oscuro de la app.
- **Compilación:** Room y KSP aislados en el módulo `:data` para que editar UI en `:app` no ejecute KSP; caché de build y ejecución paralela activadas.
- **CI:** tests y lint en una sola invocación de Gradle; `assembleRelease` solo en `main` y tags; lint bloqueante y navegación sin API restringida.

## Problemas conocidos

- **Históricos #1:** los puntos de `/top/*` no incluyen ID de entidad, así que las filas no muestran insignia.
- **Asociar álbum:** Maloja responde HTTP 500 si el álbum ya está asociado al artista; la app lo muestra como error del servidor.

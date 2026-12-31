# MajoScrobbler v0.3.0-beta.11

Undécima beta de la serie 0.3 con la nueva página única **Color y tema**, colores más fuertes en contraste alto oscuro y los cambios de MAJO-VIDEO v2.

## Cambios

- **Color y tema:** una sola página sin subpáginas ni pestañas, con vista previa compacta, Tema (Sistema/Claro/Oscuro), Color, Estilo y Contraste.
- **Modos de color:** Dinámico, MajoScrobbler y Propio con mini muestras `MaterialShapes`; MajoScrobbler se abrevia a «Majo S.» si no cabe y Propio lleva un lapicito indicador.
- **Galería de paletas:** 48 muestras en cuadrícula horizontal 6×8, sin nombres de familia, ordenadas por matiz/tono y con fade animado en ambos bordes; cada paleta conserva su estilo propio.
- **Color propio:** círculo custom con long-press para editar en HCT, RGB o HEX (valores equivalentes y editables con Guardar/Cancelar), `HueBar` con globo de vista previa al arrastrar, y botón circular Aleatorio que genera color, estilo y contraste.
- **Aleatorio:** check y shuffle propio; si se sale de la página estando activo reemplaza a Propio, y si se vuelve a pulsar Propio se restaura lo guardado.
- **Estilo y contraste:** ahora se aplican visualmente también a Dinámico y MajoScrobbler. En tema oscuro con contraste alto se conservan colores fuertes y saturados en los roles cromáticos en lugar de llevarlos a tonos casi blancos.
- **Persistencia:** Propio guarda su configuración completa aparte; las variantes temporales de galería, Dinámico y MajoScrobbler se mantienen mientras estén seleccionadas (también tras reiniciar) y se descartan al cambiar de color. YAML exporta/importa ambos estados y sigue migrando respaldos antiguos.
- **Deshacer/Rehacer:** integrado en la cabecera con botones de 48dp, formas Expressive y animación; últimos 50 cambios de la página en caché de sesión, con un solo paso por arrastre de hue.
- **Resumen de Apariencia:** `Tema · Color · Estilo · Contraste`, ocultando estilo/contraste en Dinámico y MajoScrobbler si no se han modificado.
- **MAJO-VIDEO v2:** ajustes de Pulse (espaciado, etiquetas mensuales y fechas), título de Inicio, navegación sin parpadeo, rango acumulativo corrigido, Historial estable con contador, selectores de fecha con stepper, Bienvenida con progreso ondulado y paso 3 por pestañas, Acerca de ampliado y conservación de la pestaña activa en Apariencia.

## Problemas conocidos

- **Históricos #1:** los puntos de `/top/*` no incluyen ID de entidad, así que las filas no muestran insignia.
- **Asociar álbum:** Maloja responde HTTP 500 si el álbum ya está asociado al artista; la app lo muestra como error del servidor.

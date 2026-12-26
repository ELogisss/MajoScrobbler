# MajoScrobbler v0.3.0-beta.5

Quinta beta de la serie 0.3 con pulido de UI, navegación, filtros, refresco e imágenes reales en búsqueda y fichas.

## Cambios

- **Interfaz:** filas compactas, cabeceras y secciones compartidas, placeholders tonales, indicadores superpuestos sin ocupar altura, textos y plurales revisados.
- **Búsqueda y filtros:** campo compartido con `InputChip` y sugerencias en Historial y Charts; filtro de entidad aplicado desde fichas; imágenes reales de artistas, canciones y álbumes en Buscar.
- **Refresco:** pull-to-refresh en las 9 pantallas, con cabecera solo cuando lo pide el usuario, háptico al terminar y gesto disponible también en estados vacío/error.
- **Navegación:** al volver de una ficha a Historial/Charts se conserva origen y scroll; al cambiar de pestaña se limpia el filtro; transiciones ficha-ficha sin solapamientos y atrás recorre el historial de fichas.
- **Datos e imágenes:** carga silenciosa con caché y actualización en segundo plano; imágenes sin doble spinner; Últimos scrobbles de fichas resuelven la portada del álbum o de la canción.
- **Controles:** DatePicker/TimePicker, Switch en fila completa y Snackbar en Scrobble manual; selectores de periodo compactos, contadores de Inicio conectados y ajustes de Históricos #1 e Insights.
- **Cliente Maloja:** parser de referencias `/image?...` para resolver imágenes desde las respuestas de la API.

## Problemas conocidos

- **Históricos #1:** los puntos de `/top/*` no incluyen ID de entidad, así que las filas no muestran insignia.

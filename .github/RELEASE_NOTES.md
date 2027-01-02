# MajoScrobbler v0.3.0-beta.14

Decimocuarta beta de la serie 0.3: nueva identidad «Onda enviada», rediseños de Ajustes, Reglas, Cola y estado del scrobbler, y mejoras en Inicio, fichas, Historial, Charts y Canciones sin álbum.

## Cambios

- **Marca:** nuevo logo «Onda enviada» en recursos Android (icono adaptativo con capa monochrome, símbolo y notificación) y kit de marca en `branding/`.
- **Inicio:** la frase del encabezado reserva siempre dos líneas; el contenido inferior ya no se desplaza al alternar frases de una y dos líneas.
- **Fichas:** mini Charts y mini Historial acotados a la ficha, sin búsqueda global, filtros bloqueados ni gesto horizontal hacia otras secciones; se retira la sección de medallas.
- **Historial:** las sugerencias de filtro muestran la imagen de artista, canción o álbum en lugar del icono genérico.
- **Ajustes:** rediseño de Conexión (servidores y detalle por pestañas), Umbrales de scrobble con vista previa en vivo, Filtro de apps con resumen y pestañas, y fuentes de portadas/separación de artistas con tarjetas y vista previa.
- **Scrobbler:** rediseño del estado del scrobbler y de su aviso global, con permisos claros y acciones directas.
- **Reglas:** presets agrupados con iconos y barra ondulada, estado vacío con acceso a presets, probador y editor reorganizados.
- **Cola:** resumen con pendientes y fallidos, reintentar, deshacer descartados, actualizar desde cabecera o pull-to-refresh y borrado con icono de papelera.
- **Administración:** Scrobble manual con más margen interior en los campos; Canciones sin álbum con selección múltiple por pulsación larga, fusión con destino y borrado secuencial de scrobbles con progreso y reintento de fallidas.

## Problemas conocidos

- **Históricos #1:** los puntos de `/top/*` no incluyen ID de entidad, así que las filas no muestran insignia.
- **Asociar álbum:** Maloja responde HTTP 500 si el álbum ya está asociado al artista; la app lo muestra como error del servidor.

# MajoScrobbler v0.3.0-beta.6

Sexta beta de la serie 0.3 con correcciones de navegación, filtros, buscadores, transiciones, diálogos y avisos.

## Cambios

- **Navegación:** volver de una pestaña filtrada abierta desde una ficha limpia el filtro y restaura la pestaña de origen; toque y gesto solo olvidan filtros originados en fichas, conservando los manuales. Atrás y abrir rutas sin argumentos quedan protegidos contra dobles pulsaciones.
- **Transiciones:** todas las rutas transparentes evitan solapamientos; Scrobble manual y Sin álbum se abren como submenús de Ajustes con la misma transición y barra; el editor de reglas usa la transición común y predictive back; las pestañas internas comparten la animación de las principales.
- **Menús y controles:** selector de periodo con menú expresivo y selección tonal; menú de desbordamiento de Scrobble manual respeta `enabled`; contadores de Inicio con botones conectados no conmutables e indicador superpuesto.
- **Buscadores y chips:** campo de búsqueda compartido con limpieza, acción Buscar, cierre de teclado y Atrás para cerrar sugerencias; sugerencias animadas y visibles sobre el teclado; botón Reintentar en error; chips sin acción no interactivos y solo la X borra.
- **Diálogos y avisos:** `ConfirmDialog` común con estilo destructivo e iconos consistentes; selector de hora con `TimePickerDialog`; estado de diálogos y campos con `rememberSaveable`; Snackbar común en Administrar, Scrobble manual y Reglas; estado deshabilitado visible en acciones de cabecera.
- **Ajustes y reglas:** recarga y filtros sincronizados entre pestañas; predictive back cancelado restaura la animación correctamente.

## Problemas conocidos

- **Históricos #1:** los puntos de `/top/*` no incluyen ID de entidad, así que las filas no muestran insignia.

# MajoScrobbler v0.3.0-beta.13

Decimotercera beta de la serie 0.3: mejoras en Artista, Álbum y Ajustes, «Acerca de» como funda de disco, app de prueba y estabilidad de estado y pestañas.

## Cambios

- **Artista y Álbum:** medallas con icono; tarjetas de álbum con altura uniforme de dos líneas; Pulse integrado en su propia tarjeta; se elimina el bloque Rendimiento; acciones de Administrar como filas tonales con iconos; los álbumes repetidos de un artista se agrupan y los títulos no cambian la altura.
- **Ajustes:** menú reagrupado en Servidor y conexión, Scrobbling, Herramientas, Personalización y Sistema y datos; entrada de submenús y cambio entre secciones sin saltos; las figuras Material de las tarjetas giran al pulsar sin alterar el icono.
- **Acerca de:** rediseñado como la funda de un disco, con vinilo giratorio a 33⅓ rpm (pausa y arrastre), manifiesto, créditos, enlaces, dependencias y contraportada.
- **App de prueba:** variante `preview` («MajoScrobbler Test», icono naranja) que convive con la app normal, no envía scrobbles y puede copiar la configuración del perfil activo; incluye workflow que publica su APK en cada PR.
- **Scrobbler:** estado de conexión con comprobación inicial para evitar avisos falsos y pantalla de carga mientras se obtiene el estado.
- **Pestañas:** el alpha de las páginas de PagedTabs se mantiene estable al volver a una pestaña tras hacer scroll en otra.

## Problemas conocidos

- **Históricos #1:** los puntos de `/top/*` no incluyen ID de entidad, así que las filas no muestran insignia.
- **Asociar álbum:** Maloja responde HTTP 500 si el álbum ya está asociado al artista; la app lo muestra como error del servidor.

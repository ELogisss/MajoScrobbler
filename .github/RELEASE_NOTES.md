# MajoScrobbler v0.3.0-beta.7

Séptima beta de la serie 0.3 con conexión por perfiles, fuentes de metadatos ordenables y mejoras de Charts e Inicio.

## Cambios

- **Conexión:** la pantalla muestra la lista de servidores y cada perfil abre sus propias pestañas de Servidor, Cabeceras y Sesión; URL y API key quedan en un mismo bloque. Se quitaron la tarjeta y el aviso redundantes de Maloja, y el mensaje repetido de contraseña guardada en Sesión.
- **Navegación en Ajustes:** flecha de retroceso visible en subpantallas anidadas (como las credenciales de Spotify) también en escritorio y tableta.
- **Metadatos:** fuentes reordenables con interruptor y asa, incluida Maloja; sin textos «Prioridad N». La prioridad y el estado se guardan y afectan a la resolución de portadas. Logos de Maloja, MusicBrainz, Last.fm, Spotify y Deezer, con configuración propia por fuente y guías de credenciales.
- **Respaldo de portadas:** MusicBrainz + Cover Art Archive, Last.fm, Spotify y Deezer; caché de aciertos y ausencias, reintentos de fallos transitorios y límite de peticiones a MusicBrainz.
- **Charts:** filtro local por texto con barra de filtro activo de ancho completo; las canciones reutilizan la portada de su álbum y se reintentan las imágenes al volver a la lista.
- **Inicio:** las filas de Pulse abren Historial en el día, semana, mes o año seleccionados; la carga por secciones solo recarga la pestaña o el periodo afectados.
- **Interfaz:** animaciones de layout con `motionScheme` en listas, tarjetas y estados; carga y reintentos por sección; ajustes de alineación en Metadatos.

## Problemas conocidos

- **Históricos #1:** los puntos de `/top/*` no incluyen ID de entidad, así que las filas no muestran insignia.

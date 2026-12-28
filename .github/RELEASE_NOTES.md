# MajoScrobbler v0.3.0-beta.8

Octava beta de la serie 0.3 con portadas en fichas e Historial, filtros de Pulse, selector de fechas, administración de artistas y transiciones en Ajustes.

## Cambios

- **Portadas:** resolución de portadas de canción usando primero el álbum; imágenes en cabecera y filas relacionadas de Canción, Álbum y Artista, en «Últimos scrobbles», Historial y Buscar.
- **Estadísticas:** flechas de navegación en las tarjetas de Scrobbles, Posición y Semanas en el top.
- **Pulse:** las fichas usan la misma fila compacta de Pulse que Inicio; al pulsar una fila se abre Historial filtrado por la entidad y el rango.
- **Inicio:** cambio de frase con animación vertical y difuminado.
- **Charts:** eliminado el texto explicativo de Agrupados/Separados.
- **Rendimiento:** límite global de peticiones simultáneas de imágenes y metadatos, y límites por pantalla en Historial, Buscar y fichas.
- **Historial:** selector de fecha al tocar el periodo (calendario mensual para día; listas y año escribible para semana, mes y año), fechas en español y botón para reparar scrobbles.
- **Administrar artista:** asociar o quitar álbumes y canciones con búsqueda, y subir imagen del artista.
- **Ajustes:** aviso corto y switch de fuentes alternativas debajo de Fuentes en Metadatos; animación de caída y predictive back en submenús de Metadatos y en el perfil de Conexión, con vista previa que vuelve al nivel correcto.

## Problemas conocidos

- **Históricos #1:** los puntos de `/top/*` no incluyen ID de entidad, así que las filas no muestran insignia.
- **Asociar álbum:** Maloja responde HTTP 500 si el álbum ya está asociado al artista; la app lo muestra como error del servidor.

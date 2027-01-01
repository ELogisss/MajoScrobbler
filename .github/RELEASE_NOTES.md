# MajoScrobbler v0.3.0-beta.12

Duodécima beta de la serie 0.3: reconexión del detector tras actualizar, estado del scrobbler y separación de artistas múltiples.

## Cambios

- **Scrobbles tras actualizar:** la app pide a Android reconectar el servicio de detección al abrirla y tras instalar una actualización.
- **Estado del scrobbler:** nuevo submenú en Ajustes con el estado, el acceso a notificaciones, la optimización de batería y la guía de dontkillmyapp.com.
- **Aviso de inactividad:** visible mientras falte el permiso, el servicio esté desconectado o no haya servidor. «Ignorar» lo oculta hasta que se cierra la app.
- **Notificación persistente (opcional):** indica si el scrobbler está activo y qué está sonando.
- **Artistas múltiples:** separación con separadores configurables y vista adaptable en las fichas.

## Problemas conocidos

- **Históricos #1:** los puntos de `/top/*` no incluyen ID de entidad, así que las filas no muestran insignia.
- **Asociar álbum:** Maloja responde HTTP 500 si el álbum ya está asociado al artista; la app lo muestra como error del servidor.

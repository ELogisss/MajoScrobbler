# MajoScrobbler v0.3.0-beta.9

Novena beta de la serie 0.3 con el pulido MAJO-VIDEO v3 y temas personalizados Material 3 Expressive.

## Cambios

- **Tema personalizado:** nueva pantalla en Apariencia → Tema con dos pestañas (Paleta y Color), pseudoprevisualización en vivo y motor de paletas Material (HCT) con estilos Tonal Spot, Vibrante, Expresivo, Fruit Salad, Arcoíris y Monocromo.
- **Ajustes de color:** contraste Bajo/Medio/Alto, tema Sistema/Claro/Oscuro, estilo Pastel/Bold/Vivante, paletas predefinidas y selector de color anidado con barra de tono, cuadrícula de semillas, Colores del sistema, Aleatorio y predictive back.
- **Persistencia:** las nuevas opciones se guardan en DataStore y se exportan/importan en YAML conservando compatibilidad con respaldos anteriores.
- **Inicio:** el encabezado reserva dos líneas para que Pulse y la lista no se muevan al cambiar de frase; menos separación vertical en Top y Últimos scrobbles.
- **Pulse:** etiquetas de periodo en español (sin «until») y sin el subtítulo repetido «Scrobbles en este periodo».
- **Ajustes:** las figuras Material de las filas giran 45° al mantener pulsado (solo la figura, no el icono); los iconos reciben una animación sutil y la tuerca de navegación gira al pulsarla; el ripple queda recortado a la forma redondeada.
- **Apariencia:** cambio de pestañas estable al hacer scroll (sin volver a Tema ni quedarse en blanco).
- **Metadatos:** menos textos redundantes en Spotify y Last.fm; Spotify y Last.fm desactivados por defecto sin credenciales y orden de fuentes actualizado.
- **Historial:** el gesto horizontal del pager queda bloqueado mientras hay un filtro activo.
- **Navegación:** transición de vuelta desde Canción/Artista a Charts sin fotograma en blanco.

## Problemas conocidos

- **Históricos #1:** los puntos de `/top/*` no incluyen ID de entidad, así que las filas no muestran insignia.
- **Asociar álbum:** Maloja responde HTTP 500 si el álbum ya está asociado al artista; la app lo muestra como error del servidor.

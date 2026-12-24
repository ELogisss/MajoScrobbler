# MajoScrobbler v0.2.0

Segunda versión estable de MajoScrobbler para Android: scrobbler en segundo plano y cliente para servidores Maloja.

## Cambios

- Recarga con gesto en Inicio, Charts e Historial: el botón de actualizar acompaña al dedo con una curva, flecha giratoria e inercia al sobrepasar el centro; al soltar recarga, vibra (según el ajuste) y regresa a la cabecera con un pequeño rebote. Respeta «quitar animaciones».
- Historial: la búsqueda filtra localmente por artista o título con coincidencia parcial, sin enviar filtros exactos a Maloja, y sigue cargando páginas hasta encontrar resultados o agotar el historial.
- Pestañas internas: cada toque reinicia la animación desde la posición exacta y el arrastre táctil puede interrumpirla; la selección solo cambia al asentar un gesto.
- Ajustes: retroceso predictivo en pantallas estrechas, con la pantalla principal recortada o con fundido según el estilo de movimiento.
- Escala de texto: recomendación automática al primer inicio según la pantalla y el tamaño de fuente, conservando los valores manuales o importados por YAML; Restablecer vuelve a la recomendada.
- Historial: eliminada la etiqueta «Filtros» de la cabecera.

## Problemas conocidos

- Ninguno conocido.

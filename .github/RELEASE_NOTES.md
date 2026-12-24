# MajoScrobbler v0.1.0-beta.3

Tercera beta de MajoScrobbler para Android: scrobbler en segundo plano y cliente para servidores Maloja.

## Cambios

- Arreglado el cierre al activar presets de reglas en release (SnakeYAML/R8).
- Spotify Connect/Cast: nuevo ajuste para ignorar reproducción en otros dispositivos, activado por defecto.
- Ajustes: swipe bloqueado dentro de submenús y pestañas internas deslizables en Conexión, Reglas, Apariencia y Datos.
- Háptica configurable (Ninguna/Sutil/Normal) con vibración ligera en navegación, opciones, botones y sliders; incluida en el respaldo YAML.
- Fondo animado: FPS configurables según la pantalla, bajada automática a 4 FPS tras 30 s sin interacción y mayor contraste en tema claro; incluido en el respaldo YAML.
- Sliders rediseñados sin títulos ni etiquetas repetidas, con valor grande, Restablecer, marcas y presets; texto y densidad de 75 % a 150 %, vibración con slider.
- Barra inferior con píldora deslizante continua; Ajustes conserva la posición de scroll y Historial anima el borrado de filas.
- Intensidad de formas y movimiento aplicados a más componentes y pantallas.

## Problemas conocidos

- Los artistas cuyo nombre contiene una coma no se fusionan correctamente.
- La duración escuchada puede quedar recortada en algunos casos.

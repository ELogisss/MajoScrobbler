# LEGENDS — decisiones de diseño generales

Reglas permanentes para cualquier pantalla, componente o ajuste nuevo en MajoScrobbler.
Material 3 Expressive es la base; estas reglas convierten el comportamiento esperado en un
contrato del proyecto.

## 1. Movimiento de layout: nunca teletransportar

Cuando un elemento aparece, desaparece, cambia de tamaño o se recorta el espacio de otros,
el resto debe acomodarse con animación. No se permite que un bloque salte de golpe.

- **Contenido que cambia de alto** (cargando → lista, vacío → datos, tarjetas que crecen o
  se encogen, banners que aparecen): usar `Modifier.expressiveContentSize()` de
  `ui/components/LayoutMotion.kt` o `ExpressiveAnimatedVisibility(...)` para mostrar/ocultar.
- **Elementos de `LazyColumn` / `LazyRow`**: todo item que pueda aparecer, desaparecer o
  cambiar de tamaño debe usar `Modifier.then(expressiveItemModifier())`
  (`animateItem` con fundido + placement del `motionScheme`). Las filas que ya usan
  `animateItem` explícito deben conservar specs equivalentes.
- **Componentes compartidos**: `TonalCard`, `ListGroup`, `ListRow`, `OptionCard` y
  `SettingsInfoCard` ya aplican `expressiveContentSize`; cualquier componente nuevo debe
  seguir el mismo patrón para heredar la animación sin trabajo extra.
- **Cambio de pestaña o estado**: usar `AnimatedContent`/`Crossfade` con
  `MaterialTheme.motionScheme.defaultEffectsSpec()` (y `defaultSpatialSpec()` cuando haga
  falta desplazamiento). Nada de `tween` con duraciones fijas ni curvas inventadas.
- **Respeto a “quitar animaciones”**: los helpers comprueban
  `rememberSystemAnimationsEnabled()` y caen a `snap()`/estado instantáneo.
- Un panel de altura fija solo es válido si su altura escala con `fontScale` y sus filas
  no crecen sin control; si no, preferir altura animada.

## 2. Carga por sección (section-scoped loading)

- Al entrar o navegar, cada sección carga por su cuenta (su propio loading/error/empty).
  No bloquear toda la pantalla con un spinner global si las secciones son independientes.
- Cambiar un filtro de una sección (por ejemplo periodo de Pulse o de Top en Inicio) recarga
  **solo esa sección**. Las demás conservan sus datos y no parpadean.
- En Inicio, cambiar el periodo de Top recarga solo la pestaña de Top activa; las otras
  pestañas se marcan como pendientes y cargan únicamente al abrirlas. Cambiar de pestaña
  no recarga las demás.
- Los botones “Reintentar” de una sección fallida recargan solo esa sección.
- La actualización completa (pull-to-refresh o botón de refresco de cabecera) es la única
  acción que recarga todas las secciones del Inicio.
- Las imágenes y metadatos pueden actualizarse de forma asíncrona sin activar el loading de
  la sección ni mover el layout (el contenedor anima el cambio de tamaño si hace falta).

## 3. Fuentes de metadatos con prioridad

- Se pueden activar varias fuentes a la vez (MusicBrainz/Cover Art Archive, Last.fm,
  Spotify, Deezer) y ordenarlas por prioridad. La UI muestra la prioridad con filas
  reordenables y el resolvedor las intenta en ese orden.
- La primera fuente con portada gana; una ausencia definitiva pasa a la siguiente y un fallo
  transitorio no se cachea para que reintentar funcione. Las peticiones simultáneas de la
  misma búsqueda se coalescen y MusicBrainz se limita a una consulta por segundo.
- Las credenciales (API key de Last.fm, Client Secret de Spotify) se guardan cifradas con
  `ApiKeyStore`; nunca se commitean ni se muestran en claro. Los clientes externos usan
  https, sin cabeceras del servidor Maloja, cookies ni redirecciones.
- Cada proveedor debe mostrar una guía breve en Ajustes si necesita credenciales.

## 4. Lista rápida para nuevas pantallas

1. ¿Puede una sección cargar sola sin mover/tapar al resto? → loading propio.
2. ¿Puede cambiar de alto, aparecer o desaparecer? → `expressiveContentSize` /
   `ExpressiveAnimatedVisibility` / `expressiveItemModifier`.
3. ¿El usuario puede reintentar una sección sin actualizar todo? → callback de sección.
4. ¿La animación sale de `motionScheme` y respeta “quitar animaciones”? → sí.
5. ¿Los textos nuevos están en `values/strings.xml` y sin datos reales?

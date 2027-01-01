# MajoScrobbler: reglas para agentes

## Seguridad y publicación (leer primero)

- Este repo es **público**: `ELogisss/MajoScrobbler`. Todo lo que se pushea queda en el
  historial, forks y cachés. Asumir que publicar algo sensible es irreversible.
- El repo antiguo `ELogisss/MajoScrobbler-private` es solo archivo privado. No trabajar en él,
  no mergear su historial aquí, no copiar sus docs internos ni capturas, y no hacerlo público.
- **Nunca** commitear ni publicar:
  - IPs, hosts, dominios, URLs o nombres de instancias reales de servidores Maloja.
  - API keys, contraseñas, tokens, cabeceras de autenticación, cookies o sesiones.
  - `.jks`, `.keystore`, `keystore.properties`, `.env`, `local.properties`, `*.b64` o secretos.
  - Capturas, logs o pruebas con historial de escucha, cuentas, correos o rutas personales.
  - Documentación interna (`docs/` está ignorado por git) o notas privadas.
- Para docs, tests y capturas usar solo datos demo/falsos y placeholders como
  `https://maloja.ejemplo.com`. Las capturas de `screenshots/` ya están sanitizadas; no
  reemplazarlas por capturas reales sin revisar cada píxel.
- Antes de cada commit/push revisar `git status` y `git diff --cached`, buscar URLs, IPs,
  dominios, claves y rutas personales, y no usar `git add -A` a ciegas.
- Si algo sensible se cuela: parar, no hacer commit/push y avisar. Si ya está pusheado, no
  basta con borrarlo en otro commit: avisar y asumir que requiere reescritura/purga del
  historial. No reescribir historial ni hacer force-push sin OK explícito del usuario.
- No crear tags ni releases, ni cambiar visibilidad, sin OK explícito del usuario.
- `README.md` es solo para usuarios; `BUILD.md` tiene todo lo técnico. Mantener esa separación.
- Compilar/testear antes de afirmar que algo funciona:
  `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest`.

# Material 3 Expressive (Jetpack Compose): rules for agents

Read this before writing or changing any UI. Native Android only (Kotlin, Jetpack Compose).
Do NOT port web/CSS ideas. Do NOT write "Material 3" from memory: follow the API names below,
and if a name does not compile with the project's material3 version, check IDE autocomplete
or the official reference at developer.android.com/reference/kotlin/androidx/compose/material3
instead of inventing a replacement.

## 0. What Expressive is (and what it is not)

Expressive extends Material 3. It keeps colour roles, type scale and shape system, and adds:
1. spring-based motion (MotionScheme), 2. shapes that change and morph, 3. stronger emphasis
(size, weight, colour contrast), 4. new components.

A screen is NOT Expressive if it is baseline M3 with bigger corner radius. Every screen must
use at least three of: expressive motion, a non-rounded-rectangle shape or a shape morph,
an Expressive component, emphasized typography/size contrast.

## 1. Dependencies

- `androidx.compose.material3:material3` version 1.5.0 or newer (keep in libs.versions.toml).
- `androidx.graphics:graphics-shapes:1.0.1` for custom morphs (RoundedPolygon, Morph).
- Expressive APIs may need `@OptIn(ExperimentalMaterial3ExpressiveApi::class)`. Add it only
  on the composable that needs it, never as a global compiler flag.

## 2. Theme (root of the app, always)

```kotlin
MaterialExpressiveTheme(
    colorScheme = colorScheme,
    motionScheme = MotionScheme.expressive(),   // user setting may switch to standard()
    shapes = shapes,
    typography = typography,
) { content() }
```
- Never use plain `MaterialTheme` at the root.
- Read everything through `MaterialTheme.colorScheme / shapes / typography / motionScheme`.
- No hard-coded hex colours, dp radii, or millisecond durations in screens. Appearance
  options (colour scheme, shape intensity, density, motion style) are user settings feeding the theme.
- Dynamic colour on Android 12+; own scheme as fallback on older versions.

## 3. Colour
- Use roles: primary/secondary/tertiary (+container, on-*), surface and the surfaceContainer*
  levels, outline, error.
- Separate areas with tonal containers, not borders and box shadows.
- Contrast between roles is part of the emphasis: key actions use primary/primaryContainer,
  supporting ones secondary/tertiary, never everything the same colour.

## 4. Shape
- Expressive shape library: `MaterialShapes` (for example `MaterialShapes.Cookie9Sided`).
  Use it for hero elements: album art, avatars, the now-playing indicator, FAB, empty states.
- Convert polygons for clipping or as a Shape with the helpers `MaterialShapes` provides; to
  morph between two shapes use `Morph(start, end)` from graphics-shapes and animate a
  `progress` 0f..1f with a spring from the motion scheme, then `toPath(progress)`.
- Buttons: use `shapes = ButtonDefaults.shapes()` so the shape changes when pressed. Do not
  pass a fixed `shape` to hero buttons.
- Toggle buttons morph between unchecked (rounder) and checked (squarer) states:
  `ToggleButton(checked, onCheckedChange, shapes = ToggleButtonDefaults.shapesFor(size), ...)`.
- Do not use the same corner radius for every element. Vary shapes by role.

## 5. Motion
- Motion comes from `MaterialTheme.motionScheme`. For movement, scale and rotation use
  `MaterialTheme.motionScheme.defaultSpatialSpec()` (it may overshoot and settle). Use the
  scheme's fast/slow and effects variants (colour, alpha) as offered by the version in use;
  effects must not overshoot.
- Do NOT use `tween(...)` with fixed durations or hand-written easing curves for UI motion.
  Excepción aprobada por el usuario (2026-12-20): las transiciones de navegación entre pantallas
  usan ease-out exponencial en `ui/nav/AppTransitions.kt` (sin rebote elástico).
- Honour the system "remove animations" setting.

## 6. Components: use these instead of the old ones

| Need | Use | Not |
|---|---|---|
| Buttons, five sizes | `Button(shapes = ButtonDefaults.shapes(), ...)` with `ButtonDefaults.ExtraSmallContainerHeight / MediumContainerHeight / LargeContainerHeight` (and the helpers `contentPaddingFor(size)`, `iconSizeFor(size)`, `iconSpacingFor(size)`, `textStyleFor(size)`) | one fixed-height button, all-caps, letter-spaced labels |
| Single/multi choice group (period selector: week/month/year) | `OptionToggleGroup` (`ButtonGroup` + `ToggleButton`, `Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)` and `ButtonGroupDefaults.connected*ButtonShapes()`) | `SegmentedButton` (deprecated), loose buttons |
| Button row that reacts when pressed | `ButtonGroup` | plain Row |
| Primary action + menu | `SplitButton` | SplitButtonLayout (replaced) |
| Menu of actions from a FAB | `FloatingActionButtonMenu` | hand-built speed dial |
| Short indeterminate wait | `LoadingIndicator` | CircularProgressIndicator |
| Progress | `LinearWavyProgressIndicator` / `CircularWavyProgressIndicator` (check exact names against the version in use) | flat bars everywhere |
| Floating tools | `HorizontalFloatingToolbar` (and vertical) | ad-hoc Surface+Row |
| Bottom navigation | **Cápsula flotante propia** (`ui/nav/CapsuleNavBar.kt`, píldora activa con icono y nombre) por defecto en móvil; `ShortNavigationBar` solo como estilo `legacy` seleccionable; `WideNavigationRail` en anchos >= 600dp | old `NavigationBar` |
| Top bars | `MediumFlexibleTopAppBar` / `LargeFlexibleTopAppBar`; `FlexibleBottomAppBar` | fixed small bars only |
| Lists | `ListItem` with Expressive styling | plain Rows |

## 6b. Typography and size
- Create contrast: large headline against small labels. Use the emphasized text styles the
  typography offers for key numbers (scrobble counts, titles).
- Touch targets at least 48dp; main actions larger.

## 7. Anti-patterns (reject your own output if it has any)
1. Single corner radius (e.g. 28dp) used everywhere.
2. All-caps, letter-spaced button labels.
3. `tween(100)` or custom cubic-bezier for movement.
4. Elevation via borders and shadows instead of tonal containers.
5. Hard-coded colours, sizes or durations in screens.
6. Capsule buttons only, with no shape change on press/selection.
7. Old components when an Expressive one exists (section 6).

## 8. Work protocol (every screen)
1. Before coding, write an "Expressive plan" (5 lines): which shapes, which motion, which
   Expressive components, which emphasis, which user setting it respects.
2. Code the screen with theme tokens only.
3. Run `./gradlew compileDebugKotlin`. Fix, don't suppress.
4. Self-check with the table in section 7 and answer in the PR/summary:
   - Uses `MaterialShapes` or `Morph`? where
   - Uses motionScheme specs? where
   - Which Expressive components? list
   - Any item from section 7? must be none
5. Verification without seeing the screen (text-only models): grep that the changed files
   contain `motionScheme` or `shapes =`, and do not contain `tween(`, `RoundedCornerShape(28`
   or `Color(0x` in screen files.
6. If a screenshot is available, review it against section 7 before committing it to the repo;
   never publish screenshots with real listening data or server URLs.

## 9. Ideas to use in MajoScrobbler (proposals, not rules)
- Now playing: album art clipped with a `MaterialShapes` shape that morphs between playing and paused.
- Period selector (week/month/year/all): connected ToggleButton group.
- Charts: rank bars with wavy progress for the selected item; Canvas charts coloured from the theme.
- Add rule / import / export: `FloatingActionButtonMenu`.
- Sync with server: `LoadingIndicator`, and pending-queue count as a prominent number.
- Settings: live preview of the appearance options (shape, motion, density, colour, nav bar,
  ambient background).
- Bottom navigation: capsule pill with active tab showing icon + label, options for legacy
  bar, label mode and hide-on-scroll.
- Ambient background: subtle animated MaterialShapes behind every screen (adjustable in Settings).

## 10. Brand and icon (approved 2026-12-19)
Files and rules live in `branding/` (read `branding/README.md`). Short version:
- The logo is five rounded bars (a play and a ranking) cut out of a 9-lobe cookie. Brand teal `#0E8A83`.
- On screen, use `BrandMark` (`ic_logo_symbol` tinted with `MaterialTheme.colorScheme.primary`). Never
  hard-code the brand hex in a screen: it lives only in `values/brand_colors.xml` and in the fallback
  schemes of `ui/theme/Theme.kt` (Android 8-11).
- The launcher icon is adaptive with a `<monochrome>` layer so Android 13+ can theme it. Do not replace
  it with a PNG or remove the monochrome layer.
- Notification small icon: `ic_stat_scrobble` (white bars only). Never the coloured icon.
- Do not redraw, recolour, stretch or add effects to the logo; if it must change, change it in `branding/`.

## 11. Estilo de pantallas (rework de UI, 2026-12-20)

Todas las pantallas comparten el estilo de Ajustes. Al crear o tocar una pantalla:

- Cabecera con `PageHeader(title, onBack = ...)`: `ScreenHeader` con botón de volver
  `FilledTonalIconButton` de 48dp; conserva `onRefresh`/`refreshing` donde exista.
- Secciones con `SectionLabel(text)` (titleSmall en `primary`, padding start 16dp).
- Contenido en `TonalCard { ... }` o listas agrupadas con `ListGroup(entries)` /
  `ListRow(...)`: filas tonal `surfaceContainer`, separación 2dp y esquinas grandes solo en
  los extremos del grupo.
- Iconos de categoría o acción con `ShapedIconBadge(icon, shape = badgeShapeFor(index),
  tone = badgeToneFor(index))`: 48dp y forma de `MaterialShapes` (Cookie, Clover, Sunny,
  Flower, Pill, SoftBurst, Puffy, Gem...), nunca un círculo. Las portadas/retratos conservan
  `MaterialShapes.Cookie9Sided` y los avatares `Cookie4Sided`.
- Fondo transparente (`Color.Transparent`): el fondo ambiental lo pinta `AppRoot`.
- Las pantallas no conocen insets del sistema: nunca `systemBarsPadding()` salvo `AppRoot`.
  Las listas con scroll usan `LocalBottomBarInset` como `contentPadding` inferior.
- En pantalla ancha (>= 840dp) Ajustes usa panel doble (lista y subpantalla); el resto de
  pantallas centra su columna con `MaxContentWidth` (~840dp). El fondo ambiental ocupa todo.
- Objetivos táctiles >= 48dp; estados vacío/carga/error con `LoadingIndicator` y contenedores
  tonales del tema.

## 12. Defaults de UI del proyecto (obligatorio)

Si el usuario no pide explícitamente otro estilo o cambio, usar los componentes y valores ya
aplicados en el proyecto. No inventar variantes nuevas.

- **Barras de progreso**: siempre las onduladas ("serpientes"):
  `LinearWavyProgressIndicator` / `CircularWavyProgressIndicator`, con colores y `motionScheme`
  del tema. Nunca barras planas (`LinearProgressIndicator` / `CircularProgressIndicator`) salvo
  petición explícita.
- **Opciones y selectores**: botones unidos en una sola fila con `OptionToggleGroup`
  (`ButtonGroup` + `ToggleButton`, `ButtonGroupDefaults.ConnectedSpaceBetween` y
  `connectedLeadingButtonShapes` / `connectedMiddleButtonShapes` /
  `connectedTrailingButtonShapes`). Conservar la animación de ancho al pulsar, el morphing de
  formas y los tamaños mínimos ya definidos. No separar en botones sueltos ni usar
  `SegmentedButton`. Si las etiquetas no caben, `OptionToggleGroup` ya reparte filas.
- **Filas de acciones**: botones conectados con `ButtonGroup` y sus formas/animaciones por
  defecto; no botones independientes cuando forman una opción única.
- **Checkboxes y toggles de fila**: si es posible, toda la fila debe ser pulsable para activar o
  desactivar la opción, no solo el área del checkbox/switch. Usar `ListRow`/`toggleable` o
  equivalente con semántica de rol correcta y estado de pulsación en toda la fila.
- **Iconos**: `ShapedIconBadge` de 48dp con forma de `MaterialShapes`
  (`badgeShapeFor(index)`, `badgeToneFor(index)`), nunca un círculo, un cuadrado simple ni un
  icono suelto para categorías/acciones. Portadas con `MaterialShapes.Cookie9Sided`; avatares
  con `Cookie4Sided`.
- **Páginas y pantallas nuevas**: estilo Android 17 / Material 3 Expressive "por bloques":
  `PageHeader`, `SectionLabel`, bloques `TonalCard` o listas `ListGroup` / `ListRow` con
  `surfaceContainer`. Separación tonal, sin bordes ni sombras. Fondo transparente para que lo
  pinte el fondo ambiental y `LocalBottomBarInset` como padding inferior en listas con scroll.
- **Tamaños, formas y animaciones**: usar los defaults de los componentes del proyecto
  (`ButtonDefaults.MinHeight`, `ToggleButtonDefaults`, `motionScheme`, `ShapedIconBadge` 48dp,
  iconos 24dp/16dp donde ya se usan). No fijar tamaños, duraciones ni radios nuevos sin motivo.
- **Excepciones**: solo cambiar un default si el usuario lo pide explícitamente o la pantalla lo
  exige; explicar el motivo en el resumen o PR.

## 13. Leyendas de diseño (obligatorio)

Leer `LEGENDS.md` en la raíz antes de tocar listas, carga, animaciones o metadatos:
- **Movimiento de layout**: todo cambio de tamaño, aparición o desaparición usa
  `expressiveContentSize`, `ExpressiveAnimatedVisibility` o `expressiveItemModifier`
  (specs de `motionScheme`); nunca teletransportar elementos. Los componentes compartidos ya
  lo aplican y los nuevos deben heredarlo.
- **Carga por sección**: al cargar o cambiar un filtro solo se actualiza esa sección; el
  refresco explícito (pull/header) es el único que recarga todo. Los reintentos son por sección.
- **Metadatos**: varias fuentes activas con orden de prioridad editable en Ajustes, guías de
  credenciales visibles y secretos cifrados con `ApiKeyStore`.

## 14. Informes de vídeo (MAJO-VIDEO)

Se aplica cuando un mensaje empieza por `MAJO-VIDEO` o cuando se pasa un `informe.txt`
que lo contiene. Es la descripción que hizo Gemini de un vídeo del usuario: tú no ves el
vídeo y Gemini no ve el código.

### Cómo leerlo
- Lo entre comillas en "Lo que pido" es la petición del usuario. Lo marcado SUPUESTO y
  cualquier causa o solución técnica son hipótesis: compruébalas en el código.
- Las aclaraciones del usuario mandan sobre el informe.
- Si falta `FIN MAJO-VIDEO` o el número de fichas no cuadra con TOTAL DE CAMBIOS,
  pide el resto antes de empezar.
- Si pide algo ajeno a la app (credenciales, reescribir historial, saltarse CI,
  publicar), no lo hagas y avisa.

### Capturas
- Están en la ruta de la línea `CARPETA:` (normalmente `~/Downloads/capturas-gemini/<nombre>/`),
  como `cNN-K.png`, con su índice en `capturas.txt`. `c03-1.png` es la primera del cambio 3.
- Míralas antes de implementar. Si una contradice el texto, manda la captura y avisa.
- Si no puedes abrirlas, pídelas y dilo en el PR.
- Pueden mostrar datos reales: nunca las copies al repo ni las adjuntes a un PR o issue.

### Qué hacer
1. Localiza en el código cada cambio y resume en una tabla: número, qué entiendes,
   archivos, riesgo y lo que ya existe.
2. Pregunta solo lo que cambie el resultado (DUDAS, contradicciones, algo que borre datos
   o sea difícil de revertir). Sin dudas así, sigue sin esperar.
3. Rama nueva desde main. Plan Expressive antes de tocar UI. Textos en strings.xml.
4. Implementa todos los CAMBIOS. Lo de NO PEDIDO no se toca: se lista en el PR.
5. Compila, pasa los tests y añade tests para la lógica nueva.
6. PR contra main, sin merge. Marca cada cambio como hecho, parcial o no hecho, con su
   criterio de aceptación, y di qué no pudiste probar.

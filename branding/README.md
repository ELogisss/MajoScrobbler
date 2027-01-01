# MajoScrobbler: identidad visual

Estado: aprobada · 2026-12-19. Concepto: **Barras en cookie**.

## Idea
Cinco barras redondeadas que bajan de altura forman a la vez un "play" y un ranking de charts. La última es un punto: el scrobble que sale hacia el servidor. Todo va recortado en una forma cookie de 9 lóbulos, de la misma familia que `MaterialShapes.Cookie9Sided`. No se copia ni se imita el logo de Maloja ni el de Pano.

## Color de marca
| Nombre | HEX | Uso |
|---|---|---|
| Teal | `#0E8A83` | Símbolo y semilla de los esquemas de respaldo |
| Teal oscuro | `#08302E` | Texto del logotipo, fondo del splash en modo oscuro |
| Menta | `#E3F4F2` | Fondo del icono adaptativo y del splash claro |

Los HEX viven solo en `app/src/main/res/values/brand_colors.xml` y en los esquemas de respaldo de `ui/theme/Theme.kt` (generados desde la semilla teal con el algoritmo tonal de Material, TonalSpot). Ninguna pantalla los usa.

## Tipografía del logotipo
DM Sans (licencia OFL): "Majo" en Bold y "Scrobbler" en Regular, convertido a trazados. La app usa su propia tipografía Material.

## Archivos
- `svg/symbol.svg`: símbolo maestro. `svg/symbol-small.svg`: corte para menos de 32 px.
- `svg/horizontal.svg`, `svg/stacked.svg`, `svg/wordmark.svg`: lockups con el logotipo.
- Recursos Android ya aplicados en `app/src/main/res/`: `drawable/ic_launcher_foreground.xml`, `ic_launcher_monochrome.xml`, `ic_logo_symbol.xml`, `ic_stat_scrobble.xml`; `mipmap-anydpi-v26/ic_launcher*.xml`; `values/ic_launcher_background.xml`, `brand_colors.xml`; `values-v31/` y `values-night-v31/` (splash).
- No hay PNG ni favicon en el repo: la app no tiene web.

## Icono que se tiñe con el tema
Android 13 (API 33) y superior pinta el icono con los colores del fondo de pantalla si el icono adaptativo trae una capa `<monochrome>`.
- `ic_launcher.xml` y `ic_launcher_round.xml` declaran `background`, `foreground` y `monochrome`.
- `ic_launcher_monochrome.xml` es la silueta de la cookie con las barras como huecos (`fillType="evenOdd"`). El sistema solo usa su forma.
- En Android 8 a 12, o con los iconos temáticos desactivados, se ve en color: cookie teal sobre fondo menta.
- El usuario activa "Iconos temáticos" en el lanzador (ajuste del sistema, no de la app).
- La cookie ocupa 58 de 108 dp, dentro de la zona segura (66 dp).

## Dentro de la app
- **Logo en pantalla:** `BrandMark` (`ui/BrandMark.kt`), teñido con `colorScheme.primary`. Hoy se usa en la bienvenida.
- **Notificación del scrobbler:** `ic_stat_scrobble` con `setSmallIcon`, solo barras en blanco. Aún no hay notificaciones en el código; usarlo cuando se añadan.
- **Splash (Android 12+):** `values-v31` y `values-night-v31` fijan icono y fondo.
- **Esquemas de respaldo (Android 8-11):** teal, claro y oscuro, en `Theme.kt`.

## Reglas
- No estirar, girar ni recolorear; sin sombras ni degradados.
- Espacio libre: el ancho de una barra gruesa. Mínimos: 16 px el símbolo (`symbol-small.svg` por debajo de 32 px), 96 px el logotipo horizontal.

## Logos de servicios externos
- Los logos de Maloja, Spotify, Last.fm, MusicBrainz y Deezer se usan solo para identificar esos servicios en Ajustes/onboarding y metadatos (`ui/components/BrandLogos.kt`).
- Todos son vector drawables monocromos (`ic_brand_*.xml`), teñidos con el color dinámico del tema (`MaterialTheme.colorScheme`), nunca con colores de marca fijos.
- Maloja usa un trazado vectorial derivado del icono oficial del repositorio de Maloja; el resto son SVG de Simple Icons convertidos a vector drawable.
- No se recolorean con colores fijos, estiran ni usan como logotipo de la app.

## Pendiente
- Búsqueda de marcas (no hecha).
- Probar la silueta monochrome y el corte pequeño en lanzadores reales.

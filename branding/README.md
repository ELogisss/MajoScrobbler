# MajoScrobbler: identidad visual

Estado: aprobada · 2026-12-19 · símbolo renovado 2027-01-01.
Concepto actual: **Onda enviada**. Sustituye al anterior "Barras en cookie".

![MajoScrobbler](svg/horizontal.svg)

## Idea

La onda de lo que está sonando se deshace en puntos: **cada play emprende el viaje hacia tu
servidor**. La onda es música; los dos puntos que se separan son scrobbles saliendo (y, si algo
falla, esperando en cola para reintentarse). Una sola forma, sin nota, disco ni barras de
ecualizador.

- El símbolo se dibuja con un trazo grueso de extremos redondeados que nunca se cierra:
  el último punto queda libre.
- `symbol-small.svg` es el corte para tamaños pequeños: engorda los puntos y los separa para
  que sigan leyéndose a 16 px.
- No se copia ni se imita el logo de Maloja ni el de Pano.

## Color de marca

| Nombre | HEX | Uso |
|---|---|---|
| Teal | `#0E8A83` | Símbolo, fondo de icono en presentaciones y semilla de los esquemas |
| Teal oscuro | `#08302E` | Texto del logotipo, fondo del splash en modo oscuro |
| Menta | `#E3F4F2` | Fondo del icono adaptativo y del splash claro |

Los HEX viven solo en `app/src/main/res/values/brand_colors.xml` y en los esquemas de respaldo de
`ui/theme/Theme.kt` (generados desde la semilla teal con el algoritmo tonal de Material,
TonalSpot). Ninguna pantalla los usa. La paleta no cambia con el símbolo nuevo.

## Tipografía del logotipo

DM Sans (licencia OFL): "Majo" en Bold y "Scrobbler" en Regular, convertido a trazados.
La app usa su propia tipografía Material. El logotipo no cambia.

## Archivos

### Maestros vectoriales (`svg/`)

| Archivo | Qué es |
|---|---|
| `symbol.svg` | Símbolo maestro, teal, trazado relleno (sin trazos ni `<text>`) |
| `symbol-small.svg` | Corte pequeño (16–32 px): puntos más grandes y separados |
| `symbol-black.svg` / `symbol-white.svg` | Símbolo a una tinta, negro o blanco |
| `horizontal.svg` | Lockup horizontal: símbolo + logotipo (teal + teal oscuro) |
| `horizontal-mono.svg` / `horizontal-white.svg` | Horizontal a una tinta teal / todo blanco |
| `stacked.svg` / `stacked-white.svg` | Lockup apilado, color / todo blanco |
| `wordmark.svg` / `wordmark-white.svg` | Solo logotipo, color / blanco |
| `app-icon.svg` | Icono de tienda/README: símbolo teal sobre cuadrado menta redondeado |

### Raster (`png/`)

- `app-icon-512.png`, `symbol-512.png`, `symbol-192.png`, `symbol-48.png`
- `horizontal-1200.png`, `horizontal-white-1200.png` (fondo teal oscuro)

### Listos para Android (`android/`)

Copiar tal cual a `app/src/main/res/drawable/`:

| Archivo | Destino | Notas |
|---|---|---|
| `ic_launcher_foreground.xml` | `drawable/ic_launcher_foreground.xml` | 108dp, símbolo teal al 62dp de ancho, centrado en la zona segura |
| `ic_launcher_monochrome.xml` | `drawable/ic_launcher_monochrome.xml` | Misma geometría, negro; el sistema lo tiñe |
| `ic_logo_symbol.xml` | `drawable/ic_logo_symbol.xml` | 48dp, `viewport 256`, negro para teñir en `BrandMark` |
| `ic_stat_scrobble.xml` | `drawable/ic_stat_scrobble.xml` | 24dp, silueta blanca para la notificación |

No hace falta cambiar `mipmap-anydpi-v26/ic_launcher*.xml`, fondos, splash ni `brand_colors.xml`:
el fondo sigue siendo menta y el color teal. `BrandMark` sigue tiñendo `ic_logo_symbol` con
`colorScheme.primary`.

### Presentación (`presentation/`)

`slide-01.png` … `slide-05.png` e `index.html` (autocontenido) con el brief, el logo en
distintos tamaños, usos simulados y notas de traspaso. Datos y URLs son de ejemplo.

## Reglas de uso

- No estirar, girar, inclinar ni recolorear el símbolo; sin sombras, degradados ni contornos.
- No cerrar la onda ni unir los puntos; la separación es parte del significado.
- No añadir texto, iconos ni otros elementos dentro del símbolo.
- **Espacio libre:** como mínimo el diámetro de un punto del símbolo (≈ 9 % del ancho del
  símbolo) por los cuatro lados.
- **Tamaños mínimos:** símbolo estándar 32 px de ancho; por debajo de 32 px usar
  `symbol-small.svg` (mínimo 16 px). Horizontal: 140 px de ancho. Apilado: 120 px.
  Notificación: 24dp.
- Fondos: símbolo teal sobre menta, blanco o superficies claras; sobre fondos oscuros o
  fotografía usar las versiones blancas (`*-white.svg`). Una tinta: `*-black.svg`,
  `symbol-white.svg` o `*-mono`.
- No usar el símbolo como sustituto de logos de servicios externos (Maloja, Spotify, Last.fm…).

## Pendiente al publicar este kit

- Aplicar los cuatro drawables de `branding/android/` en `app/src/main/res/drawable/`
  (lo hará otro agente).
- Probar icono adaptativo, icono temático y notificación en dispositivos reales.
- Búsqueda de marcas (no hecha).

## Logos de servicios externos

- Los logos de Maloja, Spotify, Last.fm, MusicBrainz y Deezer se usan solo para identificar esos
  servicios en Ajustes/onboarding y metadatos (`ui/components/BrandLogos.kt`).
- Todos son vector drawables monocromos (`ic_brand_*.xml`), teñidos con el color dinámico del
  tema (`MaterialTheme.colorScheme`), nunca con colores de marca fijos.
- Maloja usa un trazado vectorial derivado del icono oficial del repositorio de Maloja; el resto
  son SVG de Simple Icons convertidos a vector drawable.
- No se recolorean con colores fijos, estiran ni usan como logotipo de la app.

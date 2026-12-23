# MajoScrobbler

<p align="center"><img src="branding/svg/horizontal.svg" alt="MajoScrobbler" width="420"></p>

Scrobbler y cliente móvil para servidores **Maloja**. Android nativo con Kotlin y Jetpack Compose,
Material 3 Expressive configurable, software libre (GPL-3.0-or-later). Sin cuentas ni muros de pago.

## Funciones

- **Scrobbler en segundo plano**: detecta la reproducción activa, aplica reglas y envía los scrobbles a Maloja con una cola local y reintentos.
- **Cliente de Maloja**: inicio con pulso, charts, historial, páginas de artista, álbum y canción.
- **Varios servidores**: perfiles con URL, API key, cabeceras personalizadas y credenciales de administrador separadas.
- **Reglas**: bloqueo y reemplazo mediante expresiones regulares y presets.
- **Copia de configuración**: exportación e importación en YAML (los secretos solo se incluyen si se marca la opción).
- **Apariencia**: color dinámico, formas, movimiento y fondo ambiental ajustables.

Compatible con Maloja 3.2.x (API nativa `/apis/mlj_1`). Requiere Android 8.0 o superior.

## Capturas

Capturas con datos de demostración:

| Inicio | Charts | Historial | Apariencia |
| --- | --- | --- | --- |
| <img src="screenshots/inicio-claro.png" alt="Inicio" width="200"> | <img src="screenshots/charts-oscuro.png" alt="Charts" width="200"> | <img src="screenshots/historial-claro.png" alt="Historial" width="200"> | <img src="screenshots/apariencia-oscuro.png" alt="Apariencia" width="200"> |

## Compilar

Requisitos: JDK 17, Android SDK con compileSdk 37 y Gradle Wrapper (incluido).

```bash
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleRelease
```

### Firma de release

El build de release lee las credenciales de variables de entorno o de un archivo
`keystore.properties` en la raíz del repositorio (ignorado por git). El alias es `majo`.

Variables de entorno:

- `KEYSTORE_FILE`: ruta al keystore.
- `KEYSTORE_PASSWORD`: contraseña del keystore.
- `KEY_ALIAS`: alias de la clave (por defecto `majo`).
- `KEY_PASSWORD`: contraseña de la clave.

`keystore.properties`:

```properties
storeFile=/ruta/a/majoscrobbler.jks
storePassword=...
keyAlias=majo
keyPassword=...
```

Si no hay credenciales, `assembleRelease` sigue compilando un APK sin firmar.

## Releases

El workflow `Release` se ejecuta con tags `v*`: pasa los tests, compila y firma el APK con los
secretos de GitHub (`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD` y `KEY_PASSWORD`), verifica la firma con
`apksigner`, calcula el SHA-256 y publica la release. Los tags que contienen `-` se marcan como
prerelease.

## Licencia

GPL-3.0-or-later. Ver [`LICENSE`](LICENSE). La identidad visual está en [`branding/`](branding/).

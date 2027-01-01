# Build y desarrollo

Todo lo técnico de MajoScrobbler. Para usarlo, vuelve al [`README.md`](README.md).

## Stack

| Pieza | Versión / nota |
| --- | --- |
| Plataforma | Android nativo, Kotlin 2.2.10, Jetpack Compose |
| UI | Material 3 1.5.0 + Material 3 Expressive, `graphics-shapes` 1.0.1, Compose BOM 2026.12.00 |
| SDK | `minSdk` 26 (Android 8.0), `targetSdk` 37, `compileSdk` 37 (`compileSdkMinor` 1) |
| Build | AGP 9.5.3, Gradle Wrapper, JDK 17, KSP 2.3.16 |
| Persistencia | Room 2.8.5, DataStore Preferences 1.0.0, WorkManager 2.10.0 |
| Red | OkHttp 4.12.0, kotlinx.serialization JSON 1.9.0, módulo `maloja-api` |
| Navegación | Navigation Compose 2.8.5, Lifecycle 2.10.0, Activity Compose 1.12.4 |
| Imágenes | Coil Compose 2.7.0 + Coil SVG 2.7.0 |
| Configuración | SnakeYAML 2.7 |
| Tests | JUnit 4.13.2, Robolectric 4.18.1, AndroidX Test Core 1.7.0, Room Testing, OkHttp MockWebServer, Coroutines Test 1.10.2 |

Las versiones viven en [`gradle/libs.versions.toml`](gradle/libs.versions.toml).

## Requisitos

- JDK 17.
- Android SDK con `compileSdk` 37 y sus build-tools.
- `ANDROID_HOME` / `ANDROID_SDK_ROOT` configurado, o `local.properties` con `sdk.dir`.
- Gradle Wrapper incluido (`./gradlew`); no hace falta instalar Gradle.
- Git.

## Comandos

```bash
./gradlew :app:compileDebugKotlin
./gradlew :app:testDebugUnitTest
./gradlew :app:lintDebug
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease
```

Salidas principales:

- Debug APK: `app/build/outputs/apk/debug/app-debug.apk`
- Release APK: `app/build/outputs/apk/release/app-release.apk`
- Informe lint: `app/build/reports/lint-results-debug.html`
- Esquemas Room: `data/schemas/` (Room exporta ahí sus esquemas vía KSP en `:data`; `:app` los
  añade como assets de debug para los tests de migración)

Tests del cliente API aislado:

```bash
cd maloja-api
./gradlew test
```

## Estructura

```text
app/                     Aplicación Android (:app)
data/                    Módulo Android library (:data) con Room, DAOs y esquemas
maloja-api/              Cliente Kotlin/JVM de la API de Maloja (included build)
branding/                SVG de marca y reglas de identidad visual
screenshots/             Capturas del README (datos demo)
.github/workflows/       CI y Release
.github/RELEASE_NOTES.md Base de notas para cada release
gradle/libs.versions.toml Catálogo de versiones
```

`settings.gradle.kts` incluye `:app` y `:data`, e `includeBuild("maloja-api")` con sustitución de
dependencia `dev.elogisss.majoscrobbler:maloja-api` por el proyecto local. Room y KSP viven solo
en `:data`, así que editar UI en `:app` no ejecuta KSP.

## Configuración de la app

- `namespace` y `applicationId`: `dev.elogisss.majoscrobbler`
- `versionCode`: 19
- `versionName`: `0.3.0-beta.13`
- `minSdk`: 26
- `targetSdk`: 37
- `compileSdk`: 37, `compileSdkMinor`: 1
- Java y Kotlin: JVM 17
- Release: `isMinifyEnabled = true` con `proguard-android-optimize.txt` y `app/proguard-rules.pro`
- `gradle.properties`: configuration cache, build cache y parallel activados, `-Xmx2048m`, UTF-8,
  AndroidX, estilo oficial de Kotlin

Manifiesto y red:

- Permisos: `INTERNET`, `ACCESS_NETWORK_STATE` y `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`.
- `ScrobbleDetectionService` es un `NotificationListenerService` con permiso
  `BIND_NOTIFICATION_LISTENER_SERVICE`.
- `allowBackup="false"`; los secretos se cifran con Android Keystore.
- `network_security_config.xml` permite tráfico en claro porque el servidor Maloja es propio y
  puede estar en una IP local; la app avisa cuando la URL usa `http://`.
- Compatibilidad con Maloja 3.2.x mediante la API nativa `/apis/mlj_1`.

## Arquitectura

- `detection/`: emparejamiento de sesiones multimedia, `ScrobbleDetectionService` y motor de
  detección en segundo plano.
- `scrobble/`, `send/` y `sync/`: tracker, cola local, envío, reintentos y `WorkManager`.
- `viewer/`, `network/` y `maloja-api/`: caché, cliente HTTP, cabeceras personalizadas, imágenes
  del servidor y llamadas a Maloja.
- `data/`: base Room con cola de scrobbles y respuestas cacheadas.
- `rules/`: reglas de reemplazo, extracción y bloqueo, presets y probador.
- `backup/`: exportación/importación YAML de ajustes y JSONL de la cola pendiente.
- `security/`: cifrado de API key/contraseña y sesión de administrador.
- `appearance/` y `ui/`: tema Material 3 Expressive, formas, movimiento, fondo ambiental,
  navegación y pantallas.

## Firma de release

El build de release lee credenciales de variables de entorno o de `keystore.properties` en la raíz
(ignorado por git). El alias por defecto es `majo`. Sin credenciales, `assembleRelease` genera un
APK sin firmar.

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

Ejemplo de build local firmado:

```bash
KEYSTORE_FILE=/ruta/a/majoscrobbler.jks \
KEYSTORE_PASSWORD=... \
KEY_ALIAS=majo \
KEY_PASSWORD=... \
./gradlew :app:assembleRelease

apksigner verify --verbose --print-certs \
  app/build/outputs/apk/release/app-release.apk
```

Nunca subir al repo `*.jks`, `*.keystore`, `keystore.properties`, `*.p12`, `*.b64` ni `.env`;
están en `.gitignore`.

## CI

`.github/workflows/ci.yml` se ejecuta en `push` (cualquier rama o tag), `pull_request` y
revisiones de PR (`pull_request_review`):

1. Checkout.
2. JDK 17 (Temurin) y `gradle/actions/setup-gradle` con caché.
3. Una sola invocación de Gradle ejecuta `:app:compileDebugKotlin :app:testDebugUnitTest :app:lintDebug`;
   en `main` y tags añade `:app:assembleRelease`. En PRs y ramas no se compila release.
4. Lint es bloqueante; si el job falla, sube el informe `lint-report-debug`.

## Release

`.github/workflows/release.yml` se dispara con tags `v*` y tiene `contents: write`:

1. Checkout del tag, JDK 17 y `gradle/actions/setup-gradle`.
2. Decodifica `KEYSTORE_BASE64` a un keystore temporal en `$RUNNER_TEMP`.
3. Una sola invocación de Gradle ejecuta `:app:testDebugUnitTest :app:assembleRelease`
   firmado con `KEYSTORE_PASSWORD`, `KEY_PASSWORD` y alias `majo`.
4. Verifica la firma con `apksigner`.
5. Prepara assets: `MajoScrobbler-<tag>.apk` y `MajoScrobbler-<tag>.apk.sha256`.
6. Crea la release con `.github/RELEASE_NOTES.md` más la sección SHA-256. Si el tag contiene `-`,
   se marca como prerelease.
7. Borra el keystore temporal (`if: always()`).

Secretos necesarios en GitHub Actions:

- `KEYSTORE_BASE64`: contenido del `.jks` en base64.
- `KEYSTORE_PASSWORD`.
- `KEY_PASSWORD`.

Publicar un tag:

```bash
git tag v0.2.0
git push origin v0.2.0
```

## Licencia

GPL-3.0-or-later. Ver [`LICENSE`](LICENSE). Identidad visual y reglas de marca en
[`branding/README.md`](branding/README.md).

## App de prueba

`./gradlew :app:assemblePreview` genera «MajoScrobbler Test» (`.prueba`), que se instala junto a la
normal. El workflow `APK de prueba` la publica como artefacto en cada PR. No envía scrobbles y, desde
Ajustes › Datos, puede copiar la configuración del perfil activo de la app normal.

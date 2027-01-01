package dev.elogisss.majoscrobbler

/** Identificador de la app normal, la que se instala desde los releases. */
const val MAIN_APP_ID = "dev.elogisss.majoscrobbler"

private const val TEST_APP_ID = "$MAIN_APP_ID.prueba"

/** `true` en la app de prueba, que no envía scrobbles. */
fun isTestBuild(packageName: String): Boolean = packageName == TEST_APP_ID

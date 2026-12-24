package dev.elogisss.majoscrobbler.backup

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * R8 no debe mover las clases de SnakeYAML fuera de su paquete: en release se repackaged a
 * `bn3` y `TypeDescription.<clinit>` llamó a `Class.getPackage().getName()` sobre un Package
 * nulo en Android, tumbando la app al exportar reglas/presets. SnakeYAML también tiene un
 * inicializador estático con la misma llamada en `PropertySubstitute`.
 */
class SnakeYamlReleaseRulesTest {
    private fun proguardRules(): String {
        val candidates = listOf(
            File("proguard-rules.pro"),
            File("../app/proguard-rules.pro"),
            File("app/proguard-rules.pro"),
        )
        val file = candidates.firstOrNull { it.isFile }
            ?: error("No se encontró proguard-rules.pro desde ${File(".").absolutePath}")
        return file.readText()
    }

    private fun keepsClassInPackage(rules: String, className: String): Boolean {
        val lines = rules.lineSequence()
            .map { it.substringBefore('#').trim() }
            .filter { it.isNotEmpty() }
        return lines.any { line ->
            val keepPattern = Regex("""^-keep\s+(?:class\s+)?(.+?)(?:\s*\{.*)?$""")
            val spec = keepPattern.find(line) ?: return@any false
            val selector = spec.groupValues[1].trim()
            selector == className
        }
    }

    @Test
    fun releaseRulesKeepSnakeYamlClassesThatCallGetPackage() {
        val rules = proguardRules()
        assertTrue(
            "Falta -keep class org.yaml.snakeyaml.TypeDescription { *; } en proguard-rules.pro",
            keepsClassInPackage(rules, "org.yaml.snakeyaml.TypeDescription"),
        )
        assertTrue(
            "Falta -keep class org.yaml.snakeyaml.introspector.PropertySubstitute { *; } en proguard-rules.pro",
            keepsClassInPackage(rules, "org.yaml.snakeyaml.introspector.PropertySubstitute"),
        )
    }
}

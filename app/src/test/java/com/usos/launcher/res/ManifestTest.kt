package com.usos.launcher.res

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Reglas del manifiesto que mantienen a Usos como inicio:
 * - El sistema abre la confirmación de «Añadir a inicio» (CONFIRM_PIN_SHORTCUT/APPWIDGET) con NEW_TASK|CLEAR_TASK.
 *   Si esa actividad comparte afinidad con la de HOME entra en la tarea de inicio y la vacía (destruye HomeActivity);
 *   Android tiene que volver a resolver HOME y en algunos móviles (Samsung con perfil de trabajo) muestra
 *   «Select a Home app». Por eso necesita una afinidad propia.
 * - Solo HomeActivity declara HOME (un alias o actividad nueva con HOME cambia el conjunto de candidatos y el
 *   sistema descarta el inicio predeterminado elegido).
 */
class ManifestTest {
    private val manifest: File =
        listOf("app/src/main/AndroidManifest.xml", "src/main/AndroidManifest.xml").map { File(it) }.first { it.isFile }

    private val doc = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        .newDocumentBuilder().parse(manifest)

    private fun Element.android(name: String): String? =
        getAttributeNS(ANDROID_NS, name).takeIf { hasAttributeNS(ANDROID_NS, name) }

    private fun Element.children(tag: String): List<Element> {
        val nodes = getElementsByTagName(tag)
        return (0 until nodes.length).map { nodes.item(it) as Element }
    }

    private val application: Element get() = doc.documentElement.children("application").single()

    /** Actividades y alias con los valores de sus filtros (acciones y categorías). */
    private val components: List<Element>
        get() = application.children("activity") + application.children("activity-alias")

    private fun Element.filterValues(tag: String): Set<String> =
        children("intent-filter").flatMap { f -> f.children(tag).mapNotNull { it.android("name") } }.toSet()

    /** Afinidad efectiva: la propia, la de <application> o la predeterminada (el paquete). */
    private fun Element.affinity(): String = android("taskAffinity") ?: application.android("taskAffinity") ?: DEFAULT

    @Test fun onlyHomeActivityDeclaresHome() {
        val home = components.filter { HOME in it.filterValues("category") }.map { it.android("name") }
        assertEquals(listOf(".ui.home.HomeActivity"), home)
    }

    @Test fun pinConfirmationDoesNotShareTheHomeTask() {
        val home = components.single { HOME in it.filterValues("category") }
        val pin = components.filter { it.filterValues("action").any { a -> a in PIN_ACTIONS } }
        assertTrue("falta la actividad de CONFIRM_PIN_SHORTCUT", pin.isNotEmpty())
        for (activity in pin) {
            assertNotEquals(
                "${activity.android("name")} comparte afinidad con la tarea de inicio",
                home.affinity(), activity.affinity(),
            )
        }
    }

    private companion object {
        const val ANDROID_NS = "http://schemas.android.com/apk/res/android"
        const val HOME = "android.intent.category.HOME"
        const val DEFAULT = "<paquete>"
        val PIN_ACTIONS = setOf(
            "android.content.pm.action.CONFIRM_PIN_SHORTCUT",
            "android.content.pm.action.CONFIRM_PIN_APPWIDGET",
        )
    }
}

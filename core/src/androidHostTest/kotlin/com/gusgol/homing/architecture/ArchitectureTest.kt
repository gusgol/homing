package com.gusgol.homing.architecture

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * Package import rules for `:core` (AGENTS.md §4 "Modularization rules").
 * Scans every Kotlin source set of this module; runs on the JVM, so it lives in androidHostTest.
 */
class ArchitectureTest {
    private val base = "com.gusgol.homing"

    private val sources: List<SourceFile> =
        File("src")
            .walkTopDown()
            .filter {
                it.isFile && it.extension == "kt" &&
                    "Test" !in it.path.substringAfter("src/").substringBefore("/")
            }.map(::SourceFile)
            .toList()

    @Test
    fun scansSources() {
        assertTrue(
            sources.any { it.packageName.startsWith("$base.core.domain") },
            "No sources found; wrong working dir?",
        )
    }

    @Test
    fun domainDependsOnlyOnKotlinAndItself() {
        val allowed = listOf("kotlin.", "kotlinx.", "$base.core.domain.")
        assertNoViolations(
            sources
                .filter { it.packageName.startsWith("$base.core.domain") }
                .flatMap { file ->
                    file.imports.filter { imp -> allowed.none(imp::startsWith) }.map {
                        file to
                            "imports $it"
                    }
                },
        )
    }

    @Test
    fun themeComesOnlyFromDesignSystemModule() {
        // Colors, fonts, and MaterialTheme setup live in :core:designsystem (HomingTheme). Code here uses
        // MaterialTheme.colorScheme / HomingTheme tokens instead of literals or its own theme.
        val forbidden = listOf("Color(0x", "MaterialTheme(", "lightColorScheme(", "darkColorScheme(", "FontFamily(")
        assertNoViolations(
            sources.flatMap { file ->
                val packageMisplaced =
                    listOfNotNull(
                        "declares package ${file.packageName} (belongs in :core:designsystem)"
                            .takeIf { file.packageName.startsWith("$base.core.designsystem") },
                    )
                val literals =
                    file.code.flatMap { line -> forbidden.filter { it in line }.map { "uses $it (use theme tokens)" } }
                (packageMisplaced + literals).map { file to it }
            },
        )
    }

    @Test
    fun featuresDoNotImportOtherFeatures() {
        assertNoViolations(
            sources
                .mapNotNull { file -> featureOf(file.packageName)?.let { file to it } }
                .flatMap { (file, feature) ->
                    file.imports
                        .filter { imp -> featureOf(imp).let { it != null && it != feature } }
                        .map { file to "imports $it" }
                },
        )
    }

    @Test
    fun coreDoesNotImportDataModulesOrProviderSdks() {
        val forbidden = listOf("$base.data.", "dev.gitlive.", "com.google.firebase.")
        assertNoViolations(
            sources.flatMap { file ->
                file.imports.filter { imp -> forbidden.any(imp::startsWith) }.map { file to "imports $it" }
            },
        )
    }

    /** `com.gusgol.homing.feature.searches.ui` -> `searches`; null outside feature packages. */
    private fun featureOf(name: String): String? =
        name
            .removePrefix("$base.feature.")
            .takeIf { it != name }
            ?.substringBefore('.')

    private fun assertNoViolations(violations: List<Pair<SourceFile, String>>) {
        if (violations.isNotEmpty()) {
            fail(
                "Architecture rule violated (AGENTS.md §4):\n" +
                    violations.joinToString("\n") { (file, problem) -> "  ${file.path} $problem" },
            )
        }
    }

    private class SourceFile(
        file: File,
    ) {
        val path: String = file.path
        private val lines = file.readLines()
        val packageName: String =
            lines
                .firstOrNull {
                    it.startsWith(
                        "package ",
                    )
                }?.removePrefix("package ")
                ?.trim()
                .orEmpty()

        /** Non-import, non-comment lines. */
        val code: List<String> =
            lines.filterNot { line ->
                line.trimStart().let {
                    it.startsWith("import ") || it.startsWith("//") || it.startsWith("*") ||
                        it.startsWith("/*")
                }
            }
        val imports: List<String> =
            lines
                .filter {
                    it.startsWith("import ")
                }.map { it.removePrefix("import ").substringBefore(" as ").trim() }
    }
}

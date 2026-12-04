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
            .filter { it.isFile && it.extension == "kt" && "Test" !in it.parentFile.path.substringAfter("src/") }
            .map(::SourceFile)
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
                .flatMap { file -> file.imports.filter { imp -> allowed.none(imp::startsWith) }.map { file to it } },
        )
    }

    @Test
    fun designSystemDoesNotImportFeaturesOrNavigation() {
        val forbidden = listOf("$base.feature.", "$base.navigation.")
        assertNoViolations(
            sources
                .filter { it.packageName.startsWith("$base.core.designsystem") }
                .flatMap { file -> file.imports.filter { imp -> forbidden.any(imp::startsWith) }.map { file to it } },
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
                        .map { file to it }
                },
        )
    }

    @Test
    fun coreDoesNotImportDataModulesOrProviderSdks() {
        val forbidden = listOf("$base.data.", "dev.gitlive.", "com.google.firebase.")
        assertNoViolations(
            sources.flatMap { file ->
                file.imports.filter { imp -> forbidden.any(imp::startsWith) }.map { file to it }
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
                    violations.joinToString("\n") { (file, imp) -> "  ${file.path} imports $imp" },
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
        val imports: List<String> =
            lines
                .filter {
                    it.startsWith("import ")
                }.map { it.removePrefix("import ").substringBefore(" as ").trim() }
    }
}

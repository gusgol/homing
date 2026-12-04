plugins {
    // Declared here with `apply false` so all modules share one plugin classpath.
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.compose.compiler) apply false
    alias(libs.plugins.compose.multiplatform) apply false
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.kmp.library) apply false
    alias(libs.plugins.google.services) apply false
    alias(libs.plugins.spotless)
    base // Root `check` task, so `./gradlew check` runs the architecture checks below.
}

spotless {
    val ktlintVersion = libs.versions.ktlint.get()
    kotlin {
        target("**/*.kt")
        targetExclude("**/build/**")
        ktlint(ktlintVersion)
    }
    kotlinGradle {
        target("**/*.gradle.kts")
        targetExclude("**/build/**")
        ktlint(ktlintVersion)
    }
}

// ---------------------------------------------------------------------------------------------
// Module dependency rules. Source of truth: AGENTS.md §4 "Modularization rules".
// Update both together; never relax a rule just to make a change compile.
// ---------------------------------------------------------------------------------------------

/** Kind of a Gradle module, derived from its path; null means the module fits no kind (a violation). */
fun moduleKind(path: String): String? =
    when {
        path == ":androidApp" -> "app shell"
        path == ":shared" -> "composition root"
        path == ":core:designsystem" -> "design system"
        path == ":core" || path.startsWith(":core:") -> "core"
        path.startsWith(":feature:") -> "feature"
        path.startsWith(":data:") -> "data"
        else -> null
    }

/** Which module kinds each kind may depend on. */
val allowedDependencyKinds: Map<String, Set<String>> =
    mapOf(
        "app shell" to setOf("composition root"),
        "composition root" to setOf("core", "design system", "feature", "data"),
        "core" to setOf("core", "design system"),
        "feature" to setOf("core", "design system"),
        "data" to setOf("core"),
        "design system" to emptySet(),
    )

/** Provider SDK groups and the only module allowed to declare them. */
val providerSdkOwners: Map<String, String> =
    mapOf(
        "dev.gitlive" to ":data:firebase",
        "com.google.firebase" to ":data:firebase",
    )

fun findModuleDependencyViolations(): List<String> {
    val violations = sortedSetOf<String>()
    subprojects.filter { it.buildFile.exists() }.forEach { module ->
        val kind = moduleKind(module.path)
        if (kind == null) {
            violations += "${module.path} fits no module kind (see AGENTS.md §4)"
            return@forEach
        }
        // Only configurations people declare dependencies in (api, implementation, commonMainImplementation,
        // androidTestImplementation, ...). Plugins add other configurations with synthetic cross-project
        // edges that nobody declared (e.g. KGP's SwiftPM lock-file metadata).
        val declarationSuffixes = listOf("api", "implementation", "compileOnly", "runtimeOnly")
        val declared =
            module.configurations.filter { configuration ->
                declarationSuffixes.any {
                    configuration.name.equals(it) ||
                        configuration.name.endsWith(it.replaceFirstChar(Char::uppercase))
                }
            }
        declared.forEach { configuration ->
            configuration.dependencies.forEach { dependency ->
                when (dependency) {
                    is ProjectDependency -> {
                        val target = dependency.path
                        val targetKind = moduleKind(target)
                        if (target != module.path && targetKind !in allowedDependencyKinds.getValue(kind)) {
                            violations +=
                                "${module.path} ($kind) must not depend on $target (${targetKind ?: "unknown kind"})"
                        }
                    }

                    is ExternalModuleDependency -> {
                        val owner =
                            providerSdkOwners.entries
                                .firstOrNull {
                                    dependency.group?.startsWith(
                                        it.key,
                                    ) == true
                                }?.value
                        if (owner != null && owner != module.path) {
                            violations +=
                                "${module.path} must not declare ${dependency.group}:${dependency.name}; only $owner may"
                        }
                    }
                }
            }
        }
    }
    return violations.toList()
}

val checkModuleDependencies =
    tasks.register("checkModuleDependencies") {
        group = "verification"
        description = "Fails if a module dependency breaks the modularization rules in AGENTS.md §4."
        val violations = findModuleDependencyViolations()
        doLast {
            if (violations.isNotEmpty()) {
                throw GradleException(
                    "Module dependency rules violated (AGENTS.md §4):\n" + violations.joinToString("\n") { "  - $it" },
                )
            }
            println("Module dependency rules: OK")
        }
    }

tasks.named("check") { dependsOn(checkModuleDependencies) }

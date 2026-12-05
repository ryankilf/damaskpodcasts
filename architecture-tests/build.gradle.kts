plugins {
    alias(libs.plugins.kotlinJvm)
}

dependencies {
    testImplementation(libs.konsist)
    testImplementation(libs.kotlin.testJunit)
}

tasks.test {
    // Konsist reads source files directly, so declare them as inputs or Gradle will treat the
    // test task as up-to-date / cached after an architecture-breaking change.
    // Every module's sources, whatever the modules are called (LayerBoundaryTest names them).
    inputs.files(
        rootProject.fileTree(rootProject.projectDir) {
            include("**/src/**/*.kt")
            exclude("**/build/**", "build-logic/**", "architecture-tests/**", "detekt-rules/**")
        },
    ).withPathSensitivity(PathSensitivity.RELATIVE).withPropertyName("architectureSources")
    // FlowDocsTest checks docs/flows against the code.
    inputs.dir(rootProject.file("docs/flows")).withPathSensitivity(PathSensitivity.RELATIVE)
        .withPropertyName("flowDocs")
}

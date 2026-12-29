dependencyLocking {
    lockMode.set(org.gradle.api.artifacts.dsl.LockMode.STRICT)
}

configurations.configureEach {
    if (name in setOf("debugRuntimeClasspath", "releaseRuntimeClasspath", "debugUnitTestRuntimeClasspath")) {
        resolutionStrategy.activateDependencyLocking()
    }
}

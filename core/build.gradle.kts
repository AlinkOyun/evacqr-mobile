plugins { alias(libs.plugins.kotlin.jvm) }

kotlin { jvmToolchain(17) }

dependencies {
    testImplementation(libs.kotlin.test)
}

tasks.test {
    // Контрольные векторы лежат в spec/examples
    systemProperty("evacqr.examples", rootProject.file("spec/examples").absolutePath)
}

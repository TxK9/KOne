plugins { kotlin("jvm") version "2.4.10" }
repositories { mavenCentral() }
dependencies { implementation("org.json:json:20250517"); implementation("com.google.zxing:core:3.5.4"); implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.11.0"); testImplementation("junit:junit:4.13.2") }
kotlin { jvmToolchain(21) }
sourceSets { main { kotlin.srcDirs("stub", "src") }; test { kotlin.srcDir("tests") } }
tasks.test { testLogging { events("passed", "failed"); exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL } }

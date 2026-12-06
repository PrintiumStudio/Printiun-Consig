buildscript {
    configurations.configureEach {
        // Apply security constraints only to modules already requested; no runtime libraries added.
        resolutionStrategy.eachDependency {
            val group = requested.group
            val name = requested.name
            val version = requested.version.orEmpty()
            val patched = when {
                group == "io.netty" && name.startsWith("netty-") && version.startsWith("4.1.") -> "4.1.137.Final"
                group == "org.bouncycastle" && name.endsWith("-jdk18on") -> "1.85"
                group == "com.google.guava" && name == "guava" && version.endsWith("-jre") -> "33.7.2-jre"
                group == "com.google.guava" && name == "guava" && version.endsWith("-android") -> "33.7.2-android"
                group == "com.google.protobuf" && name in setOf("protobuf-java", "protobuf-kotlin", "protobuf-javalite", "protobuf-kotlin-lite") && version.startsWith("3.") -> "3.25.5"
                group == "org.apache.commons" && name == "commons-compress" -> "1.26.0"
                group == "org.apache.commons" && name == "commons-lang3" -> "3.18.0"
                group == "org.apache.httpcomponents" && name == "httpclient" && version.startsWith("4.") -> "4.5.14"
                group == "org.bitbucket.b_c" && name == "jose4j" -> "0.9.6"
                group == "org.jdom" && name == "jdom2" -> "2.0.6.1"
                group == "io.opentelemetry" && name in setOf("opentelemetry-api", "opentelemetry-context") -> "1.67.0"
                else -> null
            }
            if (patched != null) {
                // Never downgrade a requested release. Version comparison is numeric for these
                // explicitly selected stable Maven families; qualifier variants are preserved.
                fun parts(v: String) = v.substringBefore('-').removeSuffix(".Final").split('.').map { it.toIntOrNull() ?: 0 }
                val old = parts(version)
                val next = parts(patched)
                val cmp = (0 until maxOf(old.size, next.size)).map { (next.getOrElse(it){0}).compareTo(old.getOrElse(it){0}) }.firstOrNull { it != 0 } ?: 0
                if (cmp > 0) {
                    useVersion(patched)
                    because("PC-01 owner-approved security remediation; exact resolved version locked and scanned")
                }
            }
        }
    }
}

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}
android {
    namespace = "com.printium.consign"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.printium.consign"
        minSdk = 26
        targetSdk = 36
        versionCode = 5
        versionName = "1.0.0-rc.4"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
}
kotlin { jvmToolchain(17) }
ksp { arg("room.schemaLocation", "$projectDir/schemas") }
dependencyLocking { lockAllConfigurations() }
dependencies {
    implementation(libs.core.ktx)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    implementation(libs.coroutines.android)
    ksp(libs.room.compiler)
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.test.core)
    androidTestImplementation(libs.test.runner)
    androidTestImplementation(libs.test.junit)
    androidTestImplementation(libs.room.testing)
    androidTestImplementation(libs.compose.ui.test)
    debugImplementation(libs.compose.ui.test.manifest)
}

configurations.configureEach {
    // Apply security constraints only to modules already requested; no runtime libraries added.
    resolutionStrategy.eachDependency {
        val group = requested.group
        val name = requested.name
        val version = requested.version.orEmpty()
        val patched = when {
            group == "io.netty" && name.startsWith("netty-") && version.startsWith("4.1.") -> "4.1.137.Final"
            group == "org.bouncycastle" && name.endsWith("-jdk18on") -> "1.85"
            group == "com.google.guava" && name == "guava" && version.endsWith("-jre") -> "33.7.2-jre"
            group == "com.google.guava" && name == "guava" && version.endsWith("-android") -> "33.7.2-android"
            group == "com.google.protobuf" && name in setOf("protobuf-java", "protobuf-kotlin", "protobuf-javalite", "protobuf-kotlin-lite") && version.startsWith("3.") -> "3.25.5"
            group == "org.apache.commons" && name == "commons-compress" -> "1.26.0"
            group == "org.apache.commons" && name == "commons-lang3" -> "3.18.0"
            group == "org.apache.httpcomponents" && name == "httpclient" && version.startsWith("4.") -> "4.5.14"
            group == "org.bitbucket.b_c" && name == "jose4j" -> "0.9.6"
            group == "org.jdom" && name == "jdom2" -> "2.0.6.1"
            group == "io.opentelemetry" && name in setOf("opentelemetry-api", "opentelemetry-context") -> "1.67.0"
            else -> null
        }
        if (patched != null) {
            // Never downgrade a requested release. Version comparison is numeric for these
            // explicitly selected stable Maven families; qualifier variants are preserved.
            fun parts(v: String) = v.substringBefore('-').removeSuffix(".Final").split('.').map { it.toIntOrNull() ?: 0 }
            val old = parts(version)
            val next = parts(patched)
            val cmp = (0 until maxOf(old.size, next.size)).map { (next.getOrElse(it){0}).compareTo(old.getOrElse(it){0}) }.firstOrNull { it != 0 } ?: 0
            if (cmp > 0) {
                useVersion(patched)
                because("PC-01 owner-approved security remediation; exact resolved version locked and scanned")
            }
        }
    }
}

// Resolve actual UTP artifacts before the Android emulator is disconnected.
tasks.register("pc01PrepareInstrumentedDependencies") {
    doLast {
        val utp = configurations.filter {
            it.isCanBeResolved && it.name.startsWith("_internal-unified-test-platform")
        }
        check(utp.isNotEmpty()) { "UTP configurations missing; cannot prepare offline instrumented tests" }
        utp.sortedBy { it.name }.forEach {
            logger.lifecycle("PC01_PREFETCH " + it.name + " artifacts=" + it.resolve().size)
        }
    }
}


// PC-02: reconcile obsolete lock memberships against the configured Gradle graph.
tasks.register("pc02ResolveSecurityTooling") {
    doLast {
        val names = setOf("kotlinBouncyCastleConfiguration", "swiftExportClasspathResolvable")
        val inventory = rootProject.allprojects.sortedBy { it.path }.flatMap { project ->
            listOf("project" to project.configurations, "buildscript" to project.buildscript.configurations).flatMap { (kind, container) ->
                container.names.sorted().map { name -> project.path + "|" + kind + "|" + name }
            }
        }
        check(inventory.isNotEmpty())
        val output = layout.buildDirectory.file("reports/pc02-tooling-configurations.txt").get().asFile
        output.parentFile.mkdirs()
        output.writeText(inventory.joinToString("\n", postfix="\n"))
        inventory.forEach { logger.lifecycle("PC02_CONFIGURATION $it") }
        for (name in names.sorted()) {
            val matches = inventory.filter { it.substringAfterLast('|') == name }
            check(matches.isEmpty()) { "PC02_TOOLING_PRESENT $name $matches; do not prune; resolve actual configuration" }
            logger.lifecycle("PC02_TOOLING_ABSENT $name")
        }
    }
}

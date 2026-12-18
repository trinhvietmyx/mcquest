plugins {
    java
}

group = "com.ecoquest"
version = "0.1.0"

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
    maven("https://repo.extendedclip.com/releases/")
    maven("https://jitpack.io")
}

val paperApi = "io.papermc.paper:paper-api:1.21.11-R0.1-SNAPSHOT"
val sqliteJdbc = "org.xerial:sqlite-jdbc:3.49.1.0"
val vaultApi = "com.github.MilkBowl:VaultAPI:1.7.1"
val placeholderApi = "me.clip:placeholderapi:2.11.6"

val paperTest by sourceSets.creating {
    compileClasspath += sourceSets.main.get().output
}

dependencies {
    compileOnly(paperApi)
    compileOnly(sqliteJdbc)
    compileOnly(vaultApi) {
        exclude(group = "org.bukkit", module = "bukkit")
    }
    compileOnly(placeholderApi)

    add(paperTest.compileOnlyConfigurationName, paperApi)
    add(paperTest.compileOnlyConfigurationName, sqliteJdbc)

    testImplementation(platform("org.junit:junit-bom:5.13.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testImplementation(paperApi)
    testImplementation(sqliteJdbc)
    testImplementation(placeholderApi)
    testImplementation(vaultApi) {
        exclude(group = "org.bukkit", module = "bukkit")
    }
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(21))
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release.set(21)
}

tasks.test {
    useJUnitPlatform()
    val testTemp = layout.buildDirectory.dir("tmp/sqlite-tests")
    doFirst {
        val directory = testTemp.get().asFile
        directory.mkdirs()
        systemProperty("java.io.tmpdir", directory.absolutePath)
    }
}

val pluginVersion = version.toString()

tasks.processResources {
    inputs.property("version", pluginVersion)
    filesMatching("plugin.yml") {
        expand("version" to pluginVersion)
    }
}

tasks.named<ProcessResources>("processPaperTestResources") {
    inputs.property("version", pluginVersion)
    filesMatching("plugin.yml") {
        expand("version" to pluginVersion)
    }
}

tasks.jar {
    archiveBaseName.set("EcoQuest")
}

tasks.register<Jar>("paperTestJar") {
    group = "verification"
    description = "Build the separate test probe plugin for a local Paper server."
    archiveBaseName.set("EcoQuest-PaperProbe")
    from(paperTest.output)
}

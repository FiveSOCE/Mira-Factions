import java.net.URI
import java.security.MessageDigest

plugins { java }

group = "com.valkyria"
version = "0.2.33"

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
    maven("https://jitpack.io")
    maven("https://repo.extendedclip.com/content/repositories/placeholderapi/")
}


val miraShopVersion = "0.1.13"
val miraShopSha256 = "6f300b1b2ab245c08597fad6c79393c22ec89f30dc8a000967682fe3f1572bb7"
val miraShopJar = layout.projectDirectory.file("libs/MiraShop-$miraShopVersion.jar").asFile

val miraSpawnersVersion = "0.1.11"
val miraSpawnersSha256 = "ed7258b1838fa1bdfdc70131780feaf6c1406734278dfb81fa37a3e21cdfa0bb"
val miraSpawnersJar = layout.projectDirectory.file("libs/MiraSpawners-$miraSpawnersVersion.jar").asFile

fun sha256(file: File): String {
    val digest = MessageDigest.getInstance("SHA-256")
    return digest.digest(file.readBytes()).joinToString("") { "%02x".format(it) }
}

fun downloadVerified(url: String, target: File, expectedSha256: String) {
    if (target.exists() && sha256(target) == expectedSha256) return
    target.parentFile.mkdirs()
    URI(url).toURL().openStream().use { input ->
        target.outputStream().use { output -> input.copyTo(output) }
    }
    check(sha256(target) == expectedSha256) {
        "Downloaded dependency failed SHA-256 verification: ${target.name}"
    }
}

val downloadMiraShopApi by tasks.registering {
    doLast {
        downloadVerified(
            "https://github.com/FiveSOCE/Mira-shop/releases/download/v$miraShopVersion/MiraShop-$miraShopVersion.jar",
            miraShopJar,
            miraShopSha256
        )
    }
}

val downloadMiraSpawnersApi by tasks.registering {
    doLast {
        downloadVerified(
            "https://github.com/FiveSOCE/Mira-Spawners/releases/download/v$miraSpawnersVersion/MiraSpawners-$miraSpawnersVersion.jar",
            miraSpawnersJar,
            miraSpawnersSha256
        )
    }
}

val paperApiVersion = providers.gradleProperty("paperApiVersion").orElse("1.21.11-R0.1-SNAPSHOT")
val compileJavaVersion = providers.gradleProperty("compileJavaVersion").map(String::toInt).orElse(21)
val bytecodeJavaVersion = providers.gradleProperty("bytecodeJavaVersion").map(String::toInt).orElse(21)

dependencies {
    compileOnly("io.papermc.paper:paper-api:${paperApiVersion.get()}")
    compileOnly("com.github.MilkBowl:VaultAPI:1.7.1")
    compileOnly("me.clip:placeholderapi:2.11.6")
    compileOnly(files(miraShopJar))
    compileOnly(files(miraSpawnersJar))
}

java { toolchain.languageVersion.set(JavaLanguageVersion.of(compileJavaVersion.get())) }

tasks.withType<JavaCompile>().configureEach {
    dependsOn(downloadMiraShopApi, downloadMiraSpawnersApi)
    options.encoding = "UTF-8"
    options.release.set(bytecodeJavaVersion.get())
}

tasks.jar { archiveFileName.set("ValkyriaFactions_1.21.11-26.3.jar") }

tasks.processResources {
    filesMatching("plugin.yml") { expand("version" to project.version) }
}

val verifyFactionMap by tasks.registering(JavaExec::class) {
    dependsOn(tasks.testClasses)
    classpath = sourceSets.test.get().runtimeClasspath
    mainClass.set("com.mira.factions.map.MapGridCheck")
}
tasks.check { dependsOn(verifyFactionMap) }

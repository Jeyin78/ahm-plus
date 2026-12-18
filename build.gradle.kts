plugins {
    java
    id("com.gradleup.shadow") version "8.3.5"
    id("io.freefair.lombok") version "8.11"
}

group = "me.tecnio"
version = "4.0.3"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(8)
    }
}

tasks.withType<JavaCompile> {
    options.encoding = "UTF-8"
}

repositories {
    mavenCentral()

    maven("https://jitpack.io")
    maven("https://repo.aikar.co/content/groups/aikar/")
    maven("https://hub.spigotmc.org/nexus/content/groups/public/")
}

dependencies {
    // Only the Bukkit API. Server internals are reached by reflection where needed.
    compileOnly("org.spigotmc:spigot-api:1.8.8-R0.1-SNAPSHOT")
    compileOnly("com.google.code.findbugs:jsr305:3.0.2")
    implementation("com.github.artemisac.artemis-packet-api:api:2.0.0-beta-3")
    implementation("com.github.artemisac.artemis-packet-api:spigot:2.0.0-beta-3")
    implementation("co.aikar:acf-paper:0.5.1-SNAPSHOT")
    implementation("org.bstats:bstats-bukkit:3.1.0")
}

tasks.shadowJar {
    archiveFileName = "AntiHaxerman.jar"

    minimize()

    relocate("org.atteo.classindex", "me.tecnio.ahm.libs.classindex")
    relocate("co.aikar", "me.tecnio.ahm.libs.aikar")
    relocate("org.bstats", "me.tecnio.ahm.libs.bstats")
    relocate("ac.artemis.packet", "me.tecnio.ahm.libs.artemis")
    relocate("cc.ghast.packet", "me.tecnio.ahm.libs.ghast")
    relocate("com.github.steveice10.opennbt", "me.tecnio.ahm.libs.opennbt")
}

tasks.build {
    dependsOn(tasks.shadowJar)
}

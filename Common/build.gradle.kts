plugins {
    id("net.fabricmc.fabric-loom")
    id("checkstyle")
}

base.archivesName.set("${property("archives_base_name")}")
version = "${property("mod_version")}-${property("minecraft_version")}-common"
group = "${property("maven_group")}"

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
    toolchain.languageVersion = JavaLanguageVersion.of(25)

    withSourcesJar()
}

dependencies {
    minecraft("com.mojang:minecraft:${property("minecraft_version")}")

    compileOnly("net.fabricmc:sponge-mixin:${property("mixin_version")}")

    testImplementation("org.junit.jupiter:junit-jupiter:${property("junit_version")}")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher:${property("junit_version")}")
}

tasks.test {
    useJUnitPlatform()
}
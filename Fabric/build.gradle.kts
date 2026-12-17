plugins {
    id("net.fabricmc.fabric-loom")
    id("checkstyle")
}

base.archivesName.set("${property("archives_base_name")}")
version = "${property("mod_version")}-${property("minecraft_version")}-fabric"
group = "${property("maven_group")}"

evaluationDependsOn(":Common")

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
    toolchain.languageVersion = JavaLanguageVersion.of(25)
}

dependencies {
    minecraft("com.mojang:minecraft:${property("minecraft_version")}")

    implementation("net.fabricmc:fabric-loader:${property("fabric_loader_version")}")
    implementation("net.fabricmc.fabric-api:fabric-api:${property("fabric_api_version")}")

    implementation(project(path = ":Common"))
}

tasks.test {
    dependsOn(project(":Common").tasks.test)
}

tasks.check {
    dependsOn(project(":Common").tasks.check)
}

tasks.jar {
    from(project.rootDir.resolve("LICENSE.txt"))
    from(project.rootDir.resolve("LICENSE-RESOURCES.txt"))
}

tasks.processResources {
    from(project(":Common").sourceSets.main.get().resources)

    inputs.property("version", project.property("mod_version"))
    filesMatching("fabric.mod.json") {
        expand(mapOf("version" to project.property("mod_version")))
    }
}

tasks.compileJava {
    source(project(":Common").sourceSets.main.get().java)
}
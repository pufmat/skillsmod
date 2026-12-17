plugins {
	id("net.neoforged.moddev")
	id("checkstyle")
}

base.archivesName.set("${property("archives_base_name")}")
version = "${property("mod_version")}-${property("minecraft_version")}-neoforge"
group = "${property("maven_group")}"

evaluationDependsOn(":Common")

java {
	sourceCompatibility = JavaVersion.VERSION_25
	targetCompatibility = JavaVersion.VERSION_25
	toolchain.languageVersion = JavaLanguageVersion.of(25)
}

neoForge {
	version = "${property("neoforge_version")}"

	validateAccessTransformers = true

	runs {
		register("client") {
			client()
		}
		register("server") {
			server()
		}
	}

	mods {
		register("${property("archives_base_name")}") {
			sourceSet(sourceSets.main.get())
		}
	}
}

dependencies {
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
	filesMatching("META-INF/neoforge.mods.toml") {
		expand(mapOf("version" to project.property("mod_version")))
	}
}

tasks.compileJava {
	source(project(":Common").sourceSets.main.get().java)
}
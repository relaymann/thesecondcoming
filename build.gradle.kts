plugins {
    java
    id("com.gradleup.shadow") version "9.2.2"
}

group = "dev.secondcoming"
version = "0.1.0"

repositories {
    maven {
        name = "papermc"
        url = uri("https://repo.papermc.io/repository/maven-public/")
    }
    maven {
        name = "codemc"
        url = uri("https://repo.codemc.io/repository/maven-releases/")
    }
    mavenCentral()
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:26.3.build.+")
    compileOnly("com.github.retrooper:packetevents-spigot:2.14.0")
    implementation("org.xerial:sqlite-jdbc:3.54.1.0")
    testImplementation("org.junit.jupiter:junit-jupiter:5.12.2")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher:1.12.2")
}

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(25))
}

val resourcePackZip by tasks.registering(Zip::class) {
    from("resource-pack")
    archiveFileName.set("SecondComing-ResourcePack.zip")
    destinationDirectory.set(layout.buildDirectory.dir("distributions"))
}

tasks {
    compileJava {
        options.release.set(25)
        options.encoding = "UTF-8"
    }

    processResources {
        filteringCharset = "UTF-8"
        filesMatching("plugin.yml") {
            expand("version" to project.version)
        }
    }

    test {
        useJUnitPlatform()
    }

    jar {
        enabled = false
    }

    shadowJar {
        dependsOn(resourcePackZip)
        from(resourcePackZip.flatMap { it.archiveFile }) {
            into("resource-pack")
        }
        archiveBaseName.set("SecondComing")
        archiveVersion.set(project.version.toString())
        archiveClassifier.set("")
        mergeServiceFiles()
        relocate("org.sqlite", "dev.secondcoming.internal.sqlite")
    }

    build {
        dependsOn(shadowJar, resourcePackZip)
    }
}

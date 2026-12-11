plugins {
    java
    // Плагин для автоматического запуска тестового сервера Paper
    id("xyz.jpenilla.run-paper") version "3.0.2"
}

group = "ru.example"
version = "2.4.0"

// Целевая версия Minecraft. По умолчанию — 1.21.11 (как раньше),
// для 26.3: gradlew build -PmcTarget=26.3
// От версии зависят: координата paper-api, уровень Java и api-version в plugin.yml.
val mcTarget = (findProperty("mcTarget") as String?) ?: "1.21.11"
val newVersioning = mcTarget.startsWith("26.")
val javaLevel = if (newVersioning) 25 else 21

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

val paperApi = if (newVersioning) {
    // 26.x: диапазон сам берёт свежую сборку линии (например 26.3.build.273-stable)
    "io.papermc.paper:paper-api:$mcTarget.build.+"
} else {
    "io.papermc.paper:paper-api:$mcTarget-R0.1-SNAPSHOT"
}

dependencies {
    // Paper предоставляет API во время работы сервера — в jar его класть нельзя
    compileOnly(paperApi)
    // Тестам API нужен во время выполнения: проверяем TabCompleter без запуска сервера
    testImplementation(paperApi)
    testImplementation("org.junit.jupiter:junit-jupiter:5.11.4")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

java {
    // 1.21.x — Java 21, 26.x — Java 25
    toolchain.languageVersion.set(JavaLanguageVersion.of(javaLevel))
}

tasks {
    compileJava {
        // В коде есть русские сообщения — компилируем строго в UTF-8,
        // иначе на Windows с кодировкой по умолчанию они превратятся в кракозябры
        options.encoding = "UTF-8"
    }
    processResources {
        // version и api-version в plugin.yml берутся из сборки.
        // inputs.property обязателен: иначе Gradle считает задачу UP-TO-DATE
        // и в jar остаётся старая версия после изменения project.version
        val pluginVersion = project.version.toString()
        inputs.property("pluginVersion", pluginVersion)
        inputs.property("apiVersion", mcTarget)
        filesMatching("plugin.yml") {
            expand("version" to pluginVersion, "apiVersion" to mcTarget)
        }
    }
    jar {
        // В имени jar видно, под какую версию он собран
        archiveFileName.set("UHCPlugin-${project.version}-$mcTarget.jar")
    }
    test {
        useJUnitPlatform()
        // В тестах есть русские строки — тоже UTF-8
        systemProperty("file.encoding", "UTF-8")
    }
    runServer {
        minecraftVersion(mcTarget)
        jvmArgs("-Dcom.mojang.eula.agree=true")
    }
}

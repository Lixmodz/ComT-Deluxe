import org.gradle.api.tasks.bundling.Zip

plugins {
    id("com.android.library")
}

val waaRoot = projectDir.parentFile
val upstream = waaRoot.resolve("vendor/peanuts-native")
val upstreamAndroid = upstream.resolve("android/app")
val gameId = "0100152000022000"
val gameTsv = upstream.resolve("dm/games/$gameId/game.tsv")

fun tsvRows(key: String): List<List<String>> {
    if (!gameTsv.isFile) return emptyList()
    return gameTsv.readLines().map { it.trimEnd('\r') }
        .filter { it.startsWith("$key\t") }
        .map { it.split('\t') }
}
fun quoted(value: String): String =
    "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\t", "\\t") + "\""
fun define(path: String, key: String): String {
    val f = upstream.resolve(path)
    if (!f.isFile) return "unknown"
    return Regex("#define\\s+$key\\s+\"([^\"]*)\"").find(f.readText())?.groupValues?.get(1) ?: "unknown"
}

val buildRows = tsvRows("build").mapNotNull { row ->
    if (row.size < 4) return@mapNotNull null
    val version = Regex("\\d+").find(row[1])?.value ?: row[1]
    val display = row.getOrNull(2)?.takeIf { it.matches(Regex("\\d+(\\.\\d+)+")) }?.let { " @$it" } ?: ""
    "$version$display ${row.drop(3).joinToString(" ")}"
}
val shaderInputs = runCatching {
    providers.exec {
        commandLine("python3", upstream.resolve("dm/gfx/tools/dmsh_chain.py").absolutePath, "--inputs")
        environment("DM_GAME", gameId)
        isIgnoreExitValue = true
    }.standardOutput.asText.get().trim().takeIf { it.matches(Regex("[0-9a-f]{12}")) } ?: "unknown"
}.getOrDefault("unknown")
val rewriter = runCatching {
    val source = upstream.resolve("scripts/pack_android.py").readText()
    val tuple = Regex("(?m)^REWRITER = \\(([^)]*)\\)").find(source)?.groupValues?.get(1).orEmpty()
    Regex("'([^']+)'").findAll(tuple).joinToString(" ") { it.groupValues[1] }
}.getOrDefault("unknown")
val xlateSource = upstream.resolve("dm/gfx/tools/dmsh_chain.lock").takeIf { it.isFile }
    ?.readLines()?.firstOrNull { it.startsWith("xlate_source\\t") }?.substringAfter('\\t') ?: "unknown"
val abiCompatFor = define("dm/gfx/vk_android/vka_abi_compat.h", "VKA_ABI_COMPAT_FOR")
val abiCompat = if (abiCompatFor == define("dm/gfx/nvn/dmsh_chain_vk.h", "DMSH_VK_ABI")) {
    define("dm/gfx/vk_android/vka_abi_compat.h", "DMSH_VK_ABI_COMPAT")
} else ""
val profileRow = listOf(
    gameId,
    "Mario Kart 8 Deluxe",
    "29650",
    shaderInputs,
    buildRows.joinToString(";")
).joinToString("\\t")

val generatedAssets = layout.buildDirectory.dir("generated/peanuts-assets")
val packAssets = generatedAssets.map { it.dir("pack") }
val stage = waaRoot.resolve("app/src/main/assets/peanuts-native")

val packPython by tasks.registering(Zip::class) {
    from(stage.resolve("python"))
    archiveFileName.set("python.zip")
    destinationDirectory.set(packAssets)
    doFirst {
        check(stage.resolve("python/lib/python3.14").isDirectory) {
            "Peanuts Native on-device Python stage is missing. Build/download WAA-peanuts-native-mk8d-ondevice-packer first."
        }
    }
}
val packTools by tasks.registering(Zip::class) {
    from(upstream) {
        include("scripts/**", "dm/**", "peanuts/**", "peanuts-docs/**", "android/**", "pyproject.toml")
    }
    archiveFileName.set("tools.zip")
    destinationDirectory.set(packAssets)
    doFirst {
        check(upstream.resolve("scripts/pack_android.py").isFile) {
            "Pinned Peanuts Native source is missing from vendor/peanuts-native."
        }
    }
}
val writePackerVersion by tasks.registering {
    val versionFile = packAssets.get().file("version.txt")
    outputs.file(versionFile)
    doLast {
        val f = versionFile.get().asFile
        f.parentFile.mkdirs()
        f.writeText("1dcca1655e777e1a\n")
    }
}

android {
    namespace = "dev.nxnative.android"
    compileSdk = 37

    defaultConfig {
        minSdk = 28
        buildConfigField("String", "NX_PROFILES", quoted(profileRow))
        buildConfigField("String", "NX_COMMIT", quoted("1dcca1655e777e1a9b49eac05f1b83c46c879e5e"))
        buildConfigField("String", "NX_BRANCH", quoted("waa-peanuts-native"))
        buildConfigField("String", "NX_DIRTY", quoted(""))
        buildConfigField("String", "NX_PEANUTS_HANDHELD", quoted(""))
        buildConfigField("String", "NX_PEANUTS_ID", quoted(""))
        buildConfigField("String", "NEXTENDO_CLIENT_ID", quoted(""))
        buildConfigField("boolean", "NEXTENDO", "false")
        buildConfigField("boolean", "NX_LSFG", "false")
        buildConfigField("boolean", "NX_RELEASE", "false")
        buildConfigField("String", "NX_DMSH_CHAIN", quoted(define("dm/gfx/nvn/dmsh_chain.h", "DMSH_CHAIN")))
        buildConfigField("String", "NX_DMSH_VK_CHAIN", quoted(define("dm/gfx/nvn/dmsh_chain_vk.h", "DMSH_VK_CHAIN")))
        buildConfigField("String", "NX_DMSH_VK_ABI", quoted(define("dm/gfx/nvn/dmsh_chain_vk.h", "DMSH_VK_ABI")))
        buildConfigField("String", "NX_DMSH_VK_ABI_COMPAT", quoted(abiCompat))
        buildConfigField("String", "NX_PACK_ENGINE", quoted("native"))
        buildConfigField("String", "NX_ENV_SWITCHES", quoted(""))
        buildConfigField("String", "NX_XLATE_SOURCE", quoted(xlateSource))
        buildConfigField("String", "NX_REWRITER", quoted(rewriter))
        buildConfigField("boolean", "NX_GENERIC_HOST", "false")
        buildConfigField("String", "NX_KITS", quoted("bundled"))
        buildConfigField("String", "NX_KITS_KEY", quoted(""))
        buildConfigField("boolean", "NX_MOD_KITS", "false")
    }

    buildFeatures {
        buildConfig = true
    }

    sourceSets {
        getByName("main") {
            java.srcDirs(
                upstreamAndroid.resolve("src/main/java"),
                upstreamAndroid.resolve("src/ondevice/java"),
                upstream.resolve("dm/third_party/mistel/java")
            )
            res.srcDirs(
                upstreamAndroid.resolve("src/main/res"),
                upstreamAndroid.resolve("src/variant-test/res")
            )
            assets.srcDirs(
                upstreamAndroid.resolve("src/main/assets"),
                generatedAssets
            )
            manifest.srcFile("src/main/AndroidManifest.xml")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    androidResources {
        noCompress += listOf("zip", "so")
    }
}

tasks.named("preBuild").configure {
    dependsOn(packPython, packTools, writePackerVersion)
}

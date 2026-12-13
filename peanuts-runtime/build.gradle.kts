import org.gradle.api.tasks.bundling.Zip
import java.security.MessageDigest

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
    "$version ${row.drop(3).joinToString(" ")}"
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
    ?.readLines()?.firstOrNull { it.startsWith("xlate_source\t") }?.substringAfter('\t') ?: "unknown"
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
).joinToString("\t")

val generatedAssets = layout.buildDirectory.dir("generated/peanuts-assets")
val packAssets = layout.buildDirectory.dir("generated/peanuts-assets/pack")
val stage = waaRoot.resolve("build/peanuts-ondevice/stage")

val packPython = tasks.register<Zip>("packPython") {
    from(stage.resolve("python")) {
        exclude("**/__pycache__/**", "**/site-packages/zbic.*", "**/site-packages/zbic-*/**")
    }
    archiveFileName.set("python.zip")
    destinationDirectory.set(packAssets)
    isPreserveFileTimestamps = false
    isReproducibleFileOrder = true
    doFirst {
        check(stage.resolve("python/lib/python3.14").isDirectory) {
            "Peanuts Native on-device Python stage is missing. Build/download WAA-peanuts-native-mk8d-ondevice-packer first."
        }
    }
}
val packTools = tasks.register<Zip>("packTools") {
    from(upstream) {
        include("scripts/*.py", "dm/tools/*.py", "dm/games/*.py", "dm/gfx/nvn/*.h")
        include("dm/peanuts/profile/mod_memory.tsv", "dm/peanuts/profile/gen_runtime_profile.py")
        include("dm/peanuts/nsp_romfs.py", "dm/peanuts/reuse/*.py", "dm/peanuts/mods/*.py")
        include("dm/tools/rewriter_equiv/*", "dm/tools/sdk_patches.tsv")
        include("dm/games/$gameId/**", "dm/games/*/patches.py", "dm/games/*/patches.tsv")
        exclude("dm/games/$gameId/README.md", "dm/games/$gameId/vk_prewarm.bin", "dm/games/$gameId/vk_programs.bin", "dm/games/$gameId/pc_build.tsv")
        exclude("dm/games/*/mod_ports/**", "dm/games/*/thread_cuts.py")
        include("dm/gfx/tools/*.py", "dm/gfx/tools/*.lock", "dm/gfx/tools/*.metal", "dm/gfx/tools/*.tsv")
        include("dm/gfx/tools/dmsh_xlate/Program.cs", "dm/gfx/tools/dmsh_xlate/*.csproj")
        include("dm/ios/tools/ios_metal.py", "dm/third_party/ryujinx/src/**/*.cs", "dm/third_party/ryujinx/src/**/*.csproj")
        include("dm/gfx/tools/dmsh_xlate_android/*.cs", "dm/gfx/tools/dmsh_xlate_android/*.csproj")
        include("dm/gfx/tools/vk_android_spv_native/spvn.c", "dm/tools/rwspin_native/rwspin.c")
        exclude("**/bin/**", "**/obj/**", "**/__pycache__/**", "**/.DS_Store")
    }
    archiveFileName.set("tools.zip")
    destinationDirectory.set(packAssets)
    isPreserveFileTimestamps = false
    isReproducibleFileOrder = true
    doFirst {
        check(upstream.resolve("scripts/pack_android.py").isFile) {
            "Pinned Peanuts Native source is missing from vendor/peanuts-native."
        }
        check(gameTsv.isFile) { "The pinned Mario Kart 8 Deluxe profile is missing." }
    }
}
val packerVersionFile = layout.buildDirectory.file("generated/peanuts-assets/pack/version.txt")
val writePackerVersion = tasks.register("writePackerVersion") {
    outputs.file(packerVersionFile)
    dependsOn(packPython, packTools)
    doLast {
        val dir = packAssets.get().asFile
        val digest = MessageDigest.getInstance("SHA-256")
        listOf("python.zip", "tools.zip").forEach { name ->
            digest.update(name.toByteArray(Charsets.UTF_8))
            digest.update(dir.resolve(name).readBytes())
        }
        val version = digest.digest().joinToString("") { byte -> "%02x".format(byte.toInt() and 0xff) }.take(16)
        val f = packerVersionFile.get().asFile
        f.parentFile.mkdirs()
        f.writeText("$version\n")
    }
}

android {
    namespace = "dev.nxnative.android"
    compileSdk = 37

    defaultConfig {
        minSdk = 28
        // Peanuts Native Java sources consume these generated BuildConfig fields.
        buildConfigField("String", "VERSION_NAME", quoted("1.1"))
        buildConfigField("int", "VERSION_CODE", "1")
        // Library modules do not generate APPLICATION_ID; use the host WAA package for log-provider authority.
        buildConfigField("String", "APPLICATION_ID", quoted("com.lixmodz.comtdeluxe"))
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
                upstreamAndroid.resolve("src/ondevice/res"),
                upstreamAndroid.resolve("src/variant-test/res")
            )
            assets.srcDirs(
                upstreamAndroid.resolve("src/main/assets"),
                upstreamAndroid.resolve("src/ondevice/assets"),
                generatedAssets.get().asFile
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

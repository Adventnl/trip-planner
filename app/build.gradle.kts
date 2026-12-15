plugins {
    id("com.android.application") version "9.3.1"
}

val localEnvironment = rootProject.file(".env").takeIf { it.isFile }?.readLines()
    ?.map(String::trim)?.filter { it.isNotEmpty() && !it.startsWith("#") && '=' in it }
    ?.associate { it.substringBefore('=').trim() to it.substringAfter('=').trim().removeSurrounding("\"").removeSurrounding("'") }
    .orEmpty()

fun option(name: String): String {
    val value = providers.environmentVariable(name).orNull ?: localEnvironment[name].orEmpty()
    require(value.none { it.isISOControl() }) { "$name cannot contain control characters" }
    return "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\""
}

android {
    namespace = "dev.dayatlas"
    compileSdk = 36
    defaultConfig {
        applicationId = "dev.dayatlas"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
        buildConfigField("String", "AMAP_JS_KEY", option("AMAP_JS_KEY"))
        buildConfigField("String", "AMAP_WEB_SERVICE_KEY", "\"\"")
        buildConfigField("String", "AMAP_SECURITY_JS_CODE", "\"\"")
        buildConfigField("String", "AMAP_SERVICE_HOST", option("AMAP_SERVICE_HOST"))
    }
    buildTypes {
        debug {
            buildConfigField("String", "AMAP_WEB_SERVICE_KEY", option("AMAP_WEB_SERVICE_KEY"))
            buildConfigField("String", "AMAP_SECURITY_JS_CODE", option("AMAP_SECURITY_JS_CODE"))
        }
    }
    buildFeatures { buildConfig = true }
}

dependencies {
    implementation("com.google.code.gson:gson:2.11.0")
    testImplementation("junit:junit:4.13.2")
}

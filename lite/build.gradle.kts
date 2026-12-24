plugins {
    id("com.android.application")
}

// PhoneCam Lite: Android 4.1 a 7.1. Sem AndroidX, sem Compose e sem WebRTC.
android {
    namespace = "com.phonecam.lite"
    compileSdk = 36
    useLibrary("android.test.runner")
    useLibrary("android.test.base", false)

    defaultConfig {
        applicationId = "com.phonecam.lite"
        minSdk = 16
        // Até o Android 5.1 as permissões são dadas na instalação; no 6 e no 7, este alvo mantém assim.
        targetSdk = 22
        versionCode = 1
        versionName = "1.0"
        // Teste com o executor do próprio Android, que existe desde as versões antigas.
        testInstrumentationRunner = "android.test.InstrumentationTestRunner"
    }

    sourceSets.getByName("main") {
        kotlin.directories.add("../comum/java")
        assets.directories.add("../comum/assets")
    }

    // Sem depuração, assinado com a chave de desenvolvimento desta máquina.
    buildTypes.getByName("release").signingConfig = signingConfigs.getByName("debug")

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    lint {
        // O alvo antigo é proposital (veja acima).
        disable += "ExpiredTargetSdkVersion"
    }
}

dependencies {
    implementation("org.nanohttpd:nanohttpd:2.3.1")
}

plugins {
    id("com.android.application")
}

android {
    namespace = "cl.planfutbol"
    compileSdk = 34

    defaultConfig {
        applicationId = "cl.planfutbol"
        minSdk = 26
        targetSdk = 34
        // GitHub Actions pasa el número de compilación: cada versión publicada es mayor que la anterior.
        val compilacion = (project.findProperty("compilacion") as String?)?.toIntOrNull() ?: 1
        versionCode = compilacion
        versionName = "1.0.$compilacion"
    }

    // Llave de firma fija: cada versión nueva se instala encima de la anterior sin perder lo marcado.
    val llave = file("plan.jks")
    signingConfigs {
        if (llave.exists()) {
            create("plan") {
                storeFile = llave
                storePassword = System.getenv("STORE_PASSWORD") ?: ""
                keyAlias = "plan"
                keyPassword = System.getenv("STORE_PASSWORD") ?: ""
            }
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName(if (llave.exists()) "plan" else "debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation("androidx.core:core:1.13.1")
}

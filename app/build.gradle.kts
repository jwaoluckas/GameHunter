import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.google.services)
}

// O arquivo local nunca deve ser versionado. CI pode fornecer a variável de ambiente.
val segredos = Properties().apply {
    val arquivo = rootProject.file("secrets.properties")
    if (arquivo.exists()) arquivo.inputStream().use { load(it) }
}
val chaveItad = providers.environmentVariable("ITAD_API_KEY")
    .orElse(segredos.getProperty("ITAD_API_KEY", "")).get().trim()
val chaveItadLiteral = "\"" + chaveItad.replace("\\", "\\\\").replace("\"", "\\\"")
    .replace("\n", "\\n").replace("\r", "\\r") + "\""

android {
    namespace = "soares.lucas.joao.com.example.gamehunter"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "soares.lucas.joao.com.example.gamehunter"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"
        buildConfigField("String", "ITAD_API_KEY", chaveItadLiteral)
        buildConfigField(
            "String",
            "WELCOME_EMAIL_URL",
            "\"https://gamehunter-welcome-email.marcelo513-ma.workers.dev/\""
        )

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        debug {
            buildConfigField("String", "ADMOB_BANNER_ID", "\"ca-app-pub-3940256099942544/9214589741\"")
        }
        release {
            buildConfigField("String", "ADMOB_BANNER_ID", "\"ca-app-pub-3710074395514624/5770970800\"")
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    // View Binding: gera uma classe para cada layout XML, permitindo acessar
    // as Views pelo código sem usar findViewById()
    buildFeatures {
        viewBinding = true
        buildConfig = true
    }
}

// Bibliotecas usadas pelo app:
// - appcompat: AppCompatActivity, AlertDialog e SwitchCompat
// - recyclerview: listas e grades (fileiras, cards, chips, lojas e moedas)
// - fragment-ktx: Fragments (o conteúdo da tela Principal é um Fragment)
// - constraintlayout: usado pelo Flow, que organiza os chips em linhas nos modais
dependencies {
    implementation("com.google.android.gms:play-services-ads:25.5.0")
    implementation("com.google.android.ump:user-messaging-platform:4.0.0")
    implementation("com.github.bumptech.glide:glide:4.16.0")
    testImplementation("org.json:json:20240303")
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.recyclerview)
    implementation(libs.androidx.fragment.ktx)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.work.runtime.ktx)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
}

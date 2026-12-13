plugins {
 id("com.android.application")
 id("com.google.devtools.ksp")
}
val withAi = providers.gradleProperty("withAi").orNull != "false"
android {
 namespace = "com.cinemind.app"
 compileSdk = 37
 defaultConfig {
    applicationId = "com.cinemind.app"
    minSdk = 28
    targetSdk = 37
    versionCode = 2
    versionName = "2.0"
    val token = providers.gradleProperty("TMDB_READ_TOKEN")
        .orElse(providers.environmentVariable("TMDB_READ_TOKEN")).getOrElse("").trim()
    require(token.matches(Regex("[A-Za-z0-9_.=-]*"))) { "Check TMDB_READ_TOKEN" }
    buildConfigField("String","TMDB_TOKEN","\"$token\"")
    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
 }
 buildFeatures { buildConfig = true; viewBinding = true }
 compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
 }
 sourceSets.getByName("main").kotlin.srcDir(if (withAi) "src/edge/java" else "src/lite/java")
}
ksp { arg("room.schemaLocation", "$projectDir/schemas") }
dependencies {
 implementation("androidx.core:core-ktx:1.19.1")
 implementation("androidx.appcompat:appcompat:1.8.0")
 implementation("com.google.android.material:material:1.14.0")
 implementation("androidx.constraintlayout:constraintlayout:2.2.1")
 implementation("androidx.recyclerview:recyclerview:1.4.0")
 implementation("androidx.fragment:fragment-ktx:1.8.9")
 implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.10.0")
 implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.10.0")
 implementation("androidx.room:room-runtime:2.8.4")
 implementation("androidx.room:room-ktx:2.8.4")
 implementation("androidx.datastore:datastore-preferences:1.2.1")
 implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
 implementation("com.squareup.retrofit2:retrofit:2.11.0")
 implementation("com.squareup.retrofit2:converter-gson:2.11.0")
 implementation("com.squareup.okhttp3:okhttp:4.12.0")
 implementation("io.coil-kt:coil:2.7.0")
 ksp("androidx.room:room-compiler:2.8.4")
 if(withAi) implementation("com.google.mediapipe:tasks-retrieval:" + providers.gradleProperty("mediaPipeVersion").getOrElse("1.3.0"))
 testImplementation("junit:junit:4.13.2")
 androidTestImplementation("androidx.test.ext:junit:1.3.0")
 androidTestImplementation("androidx.test:runner:1.7.0")
}

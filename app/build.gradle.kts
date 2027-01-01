plugins { id("com.android.application"); id("org.jetbrains.kotlin.android"); id("com.chaquo.python") }
android {
  namespace = "com.renderkode"
  compileSdk = 35
  defaultConfig { applicationId = "com.renderkode"; minSdk = 29; targetSdk = 35; versionCode = 29; versionName = "29.0"; ndk { abiFilters += "arm64-v8a" } }
  signingConfigs { getByName("debug") {
    storeFile = file("renderkode.p12"); storeType = "pkcs12"
    storePassword = "renderkode"; keyAlias = "renderkode"; keyPassword = "renderkode"
  } }
  compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
  kotlinOptions { jvmTarget = "17" }
}
dependencies { implementation("androidx.webkit:webkit:1.12.1"); implementation("androidx.core:core:1.13.1"); implementation("androidx.swiperefreshlayout:swiperefreshlayout:1.1.0") }
chaquopy { defaultConfig {
  version = "3.12"
  pip { options("--only-binary", ":all:"); install("numpy"); install("pillow") }
} }

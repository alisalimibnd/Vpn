plugins { id("com.android.application"); id("org.jetbrains.kotlin.android"); id("org.jetbrains.kotlin.plugin.compose") }
android { namespace = "com.omidvpn.app"; compileSdk = 35
 defaultConfig { applicationId = "com.omidvpn.app"; minSdk = 26; targetSdk = 35; versionCode = 11; versionName = "1.0.9-dev" }
 splits {
   abi {
     isEnable = true
     reset()
     include("arm64-v8a", "armeabi-v7a", "x86_64", "x86")
     isUniversalApk = false
   }
 }
 buildFeatures { compose = true; buildConfig = true }
 compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
 kotlinOptions { jvmTarget = "17" }
 buildTypes { getByName("release") { isMinifyEnabled = false; signingConfig = signingConfigs.getByName("debug") } }
}
dependencies {
 implementation("com.github.singbox-android:libbox:1.14.4")
 implementation("androidx.core:core-ktx:1.15.0")
 implementation("androidx.activity:activity-compose:1.10.0")
 implementation(platform("androidx.compose:compose-bom:2025.01.00"))
 implementation("androidx.compose.ui:ui")
 implementation("androidx.compose.ui:ui-graphics")
 implementation("androidx.compose.ui:ui-tooling-preview")
 implementation("androidx.compose.material3:material3")
 implementation("androidx.compose.material:material-icons-extended")
 testImplementation("junit:junit:4.13.2")
 testImplementation("org.json:json:20240303")
}
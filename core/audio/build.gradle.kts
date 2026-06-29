plugins {
    id("paceup.android.library")
    id("paceup.android.hilt")
}

android {
    namespace = "com.paceup.core.audio"
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.kotlinx.coroutines.android)
}

plugins {
    id("paceup.android.library")
}

android {
    namespace = "com.paceup.core.timing"
}

dependencies {
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}

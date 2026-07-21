plugins {
    id("paceup.android.library")
    id("paceup.android.hilt")
}

android {
    namespace = "com.paceup.core.service"
}

dependencies {
    implementation(project(":core:audio"))
    implementation(project(":core:timing"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.media)
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.junit)
}

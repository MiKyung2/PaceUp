plugins {
    id("paceup.android.library.compose")
    id("paceup.android.hilt")
}

android {
    namespace = "com.paceup.feature.metronome"
}

dependencies {
    implementation(project(":core:designsystem"))
    implementation(project(":core:database"))
    implementation(project(":core:service"))

    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.hilt.navigation.compose)
}

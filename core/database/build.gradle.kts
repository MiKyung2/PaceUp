plugins {
    id("paceup.android.library")
    id("paceup.android.hilt")
}

android {
    namespace = "com.paceup.core.database"
}

dependencies {
    implementation(project(":core:model"))

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.junit)
}

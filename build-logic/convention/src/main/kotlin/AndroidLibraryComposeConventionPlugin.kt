import com.android.build.gradle.LibraryExtension
import com.paceup.convention.configureAndroidCompose
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.getByType

class AndroidLibraryComposeConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("paceup.android.library")

        val extension = extensions.getByType<LibraryExtension>()
        configureAndroidCompose(extension)
    }
}

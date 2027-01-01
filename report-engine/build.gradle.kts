plugins {
    alias(libs.plugins.octaviusI18n)
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

kotlin {
    // Definiujemy, że ten moduł jest tylko dla desktopa
    jvm("desktop")

    sourceSets {
        val desktopMain by getting

        commonMain.dependencies {
            implementation(projects.uiCore)

            api(libs.octavius.client)

            api(libs.octavius.i18n.core)

            implementation(libs.kotlinx.coroutines.core)

            implementation(libs.kotlinx.serialization.json)

            implementation(libs.kotlinx.datetime)
        }

        desktopMain.dependencies {
            implementation(projects.sharedDatabase)

        }
    }
}

octaviusI18n {
    generators {
        create("report") {
            targetPackage = "org.octavius.report.localization"
            objectName = "ReportTr"
        }
    }
}

import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.compose.desktop.application.tasks.AbstractJPackageTask
import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.targets.js.webpack.KotlinWebpackConfig

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidKotlinMultiplatformLibrary)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.composeHotReload)
}

kotlin {
    // Android target configured via androidLibrary block (replaces androidTarget + android{})
    android {
        namespace = "at.techbee.spectacled.journals.lib"  // namespace must be different from in androidJournalsApp, otherwise it will conflict
        compileSdk {
            version = release(libs.versions.android.compileSdk.get().toInt()) {
                minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
            }
        }
        minSdk = libs.versions.android.minSdk.get().toInt()

        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }

        // Required for Compose Multiplatform resources to be bundled into the AAR
        androidResources {
            enable = true
        }
    }

    listOf(
        iosArm64(),
        iosSimulatorArm64()
    ).forEach { iosTarget ->
        iosTarget.binaries.framework {
            baseName = "ComposeJournalsApp"
            //isStatic = true
            export(projects.shared)
            linkerOpts.add("-lsqlite3")
            freeCompilerArgs += listOf("-Xbinary=bundleId=at.techbee.spectacled.journals.ios")
        }
    }

    jvm()
    
    js {
        outputModuleName = "composeJournalsApp"
        browser {
            val rootDirPath = project.rootDir.path
            val projectDirPath = project.projectDir.path
            commonWebpackConfig {
                outputFileName = "composeJournalsApp.js"
                devServer = (devServer ?: KotlinWebpackConfig.DevServer()).apply {
                    // Serve sources to debug inside browser
                    static(rootDirPath)
                    static(projectDirPath)
                }
            }
        }
        binaries.executable()
    }
    
    @OptIn(ExperimentalWasmDsl::class)
    wasmJs {
        outputModuleName = "composeJournalsApp"
        browser {
            val rootDirPath = project.rootDir.path
            val projectDirPath = project.projectDir.path
            commonWebpackConfig {
                outputFileName = "composeJournalsApp.js"
                devServer = (devServer ?: KotlinWebpackConfig.DevServer()).apply {
                    // Serve sources to debug inside browser
                    static(rootDirPath)
                    static(projectDirPath)
                }
            }
        }
        binaries.executable()
    }
    
    sourceSets {
        commonMain.dependencies {
            api(projects.shared)
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
            implementation(libs.compose.ui)
            implementation(libs.compose.components.resources)
            implementation(libs.compose.uiToolingPreview)
            implementation(libs.androidx.lifecycle.viewmodelCompose)
            implementation(libs.androidx.lifecycle.runtimeCompose)
            implementation(libs.material.icons.extended)
            implementation(libs.navigation.compose)

            implementation(libs.koin.core)
            implementation(libs.koin.compose)
            implementation(libs.koin.compose.viewmodel)
            implementation(libs.koin.compose.viewmodel.navigation)

            implementation(libs.napier)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
        }
        jvmMain.dependencies {
            implementation(compose.desktop.currentOs)
            implementation(libs.kotlinx.coroutinesSwing)
        }
    }
}

compose.desktop {
    application {
        mainClass = "at.techbee.spectacled.journals.MainKt"

        // jpackage (used to build the native .dmg/.msi/.deb installers) is not shipped with
        // every JDK — notably Android Studio's bundled JBR omits it, which makes `packageDmg`
        // fail in `checkRuntime`. When a desktop packaging task is requested, point it at a
        // full Temurin JDK provisioned via Gradle's Java toolchain support (auto-downloaded by
        // the Foojay resolver). The vendor is pinned to one that ships jpackage so the JBR is
        // never selected, and it's guarded by task name so Android/Web/run builds don't have
        // to provision a JDK they don't need.
        val needsPackagingJdk = gradle.startParameter.taskNames.any { taskName ->
            listOf("package", "distributable", "checkRuntime", "notarize").any {
                taskName.contains(it, ignoreCase = true)
            }
        }
        if (needsPackagingJdk) {
            javaHome = javaToolchains.launcherFor {
                languageVersion.set(JavaLanguageVersion.of(21))
                vendor.set(JvmVendorSpec.ADOPTIUM)
            }.get().metadata.installationPath.asFile.absolutePath
        }

        nativeDistributions {
            // Windows gets both: the .exe is the download for people (Explorer shows
            // the app icon on it, an .msi always shows the generic Windows Installer
            // one), the .msi stays for deployment via GPO/Intune.
            targetFormats(TargetFormat.Dmg, TargetFormat.Exe, TargetFormat.Msi, TargetFormat.Deb, TargetFormat.Rpm)

            // jpackage trims the bundled runtime with jlink and can't see reflectively
            // loaded modules, so it drops these and the packaged app crashes at runtime:
            //   - java.sql: required by SQLDelight's JDBC SQLite driver (NoClassDefFoundError:
            //     java/sql/DriverManager) — without it every database call fails.
            //   - jdk.unsupported: sun.misc.Unsafe, needed by KSafe for the DataStore backend
            //     and OS-backed key custody; without it KSafe silently falls back to a
            //     plain-JSON store.
            modules("java.sql", "jdk.unsupported")

            // Display name: passed to jpackage as --name, which becomes the "Name=" of the
            // Linux .desktop entry, the macOS .app bundle name and the Windows install
            // directory. Deliberately separate from the Debian package name below, which
            // has to stay a lowercase identifier.
            packageName = "spectacled Journals"
            // jpackage accepts only numeric versions, so drop a "-beta"-style channel suffix.
            packageVersion = libs.versions.appVersionString.get().substringBefore("-")
            description = "Write dated journal entries and sync them over CalDAV"
            vendor = "Techbee e.U."
            // Deliberately ASCII: jpackage runs as a separate process and decodes its
            // arguments with the platform locale, so a "©" turns into mojibake in the
            // packages whenever the builder's locale is not UTF-8.
            copyright = "Copyright (c) 2026 Techbee e.U."

            linux {
                iconFile.set(project.file("src/commonMain/composeResources/drawable/icon_journals_png.png"))

                // Debian package identity: a conventional short lowercase name (Debian
                // Policy 5.6.1), which is also the /opt/<name> installation path. The
                // reverse-DNS id lives on in bundleID / applicationId, not here.
                packageName = "spectacled-journals"
                debMaintainer = "spectacled@techbee.at"   // -> "Techbee e.U. <spectacled@techbee.at>"
                appCategory = "utils"                     // "Section:" of the deb control file, "Group:" of the rpm spec
                rpmLicenseType = "Apache-2.0"             // "License:" of the rpm spec (SPDX id, as Fedora uses)
                menuGroup = "Office;Calendar;"            // "Categories=" of the .desktop entry

                // jpackage writes no .desktop file at all unless this is set, so without
                // it the package installs without a launcher and the display name and
                // categories above have nothing to apply to.
                shortcut = true
            }
            windows {
                iconFile.set(project.file("src/commonMain/composeResources/drawable/icon_journals_ico.ico"))

                // Without these the MSI installs the app with no Start menu entry and no
                // desktop icon at all. jpackage always creates the desktop icon; the DSL
                // has no equivalent of its --win-shortcut-prompt opt-out checkbox.
                menu = true
                menuGroup = "spectacled"
                shortcut = true

                // Identifies the product across versions. jpackage generates a random one
                // when it is missing, which makes every new version install alongside the
                // old one instead of upgrading it, so this must stay fixed forever.
                upgradeUuid = "319FE6F6-8D85-46D2-BD2D-490DD8E6D77D"
            }
            macOS {
                dockName = "spectacled Journals"
                iconFile.set(project.file("src/commonMain/composeResources/drawable/icon_journals_icns.icns"))
                bundleID = "at.techbee.spectacled.journals"

                // LSApplicationCategoryType and LSMinimumSystemVersion of the bundle:
                // where the app is filed, and which macOS versions refuse to run it.
                appCategory = "public.app-category.productivity"
                minimumSystemVersion = "11.0"

                // Sign the .app with the "Developer ID Application" certificate only when a
                // signing identity is provided (CI release builds on macOS). Local and
                // Linux/Windows builds keep working unsigned with no Apple setup required.
                // Notarization + stapling of the resulting .dmg is done in the release
                // workflow (create-release.yml) via `xcrun notarytool` / `stapler`.
                System.getenv("MACOS_SIGN_IDENTITY")?.takeIf { it.isNotBlank() }?.let { signIdentity ->
                    signing {
                        sign.set(true)
                        identity.set(signIdentity)
                    }
                }
            }
        }
    }
}

// GNOME matches a window to its .desktop entry by WM_CLASS, which Java derives from the
// main class name, so without StartupWMClass the dock shows a generic icon and
// "at-techbee-spectacled-…-MainKt" instead of the app icon and name. jpackage has no
// option for it, but it takes the .desktop template of the .deb and .rpm from
// --resource-dir when that holds "<display name>.desktop"; Compose passes no resource
// dir on Linux, so this one is the jpackage default template plus that line.
val linuxDesktopEntryDir = layout.buildDirectory.dir("jpackage-resources/linux")
val prepareLinuxDesktopEntry by tasks.registering {
    val displayName = compose.desktop.application.nativeDistributions.packageName!!
    val wmClass = compose.desktop.application.mainClass!!.replace('.', '-')
    val outputDir = linuxDesktopEntryDir
    inputs.property("displayName", displayName)
    inputs.property("wmClass", wmClass)
    outputs.dir(outputDir)
    doLast {
        val dir = outputDir.get().asFile
        dir.deleteRecursively()
        dir.mkdirs()
        // The upper-case placeholders are filled in by jpackage.
        dir.resolve("$displayName.desktop").writeText(
            """
            [Desktop Entry]
            Name=APPLICATION_NAME
            Comment=APPLICATION_DESCRIPTION
            Exec=APPLICATION_LAUNCHER
            Icon=APPLICATION_ICON
            Terminal=false
            Type=Application
            Categories=DEPLOY_BUNDLE_CATEGORY
            StartupWMClass=$wmClass
            DESKTOP_MIMES

            """.trimIndent()
        )
    }
}
tasks.withType<AbstractJPackageTask>()
    .matching { it.targetFormat == TargetFormat.Deb || it.targetFormat == TargetFormat.Rpm }
    .configureEach {
        dependsOn(prepareLinuxDesktopEntry)
        inputs.dir(linuxDesktopEntryDir)
        freeArgs.addAll(linuxDesktopEntryDir.map { listOf("--resource-dir", it.asFile.absolutePath) })
    }

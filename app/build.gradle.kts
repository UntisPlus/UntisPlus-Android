import com.google.protobuf.gradle.id
import org.gradle.internal.extensions.stdlib.capitalized
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile
import java.io.FileInputStream
import java.util.Properties

plugins {
	alias(libs.plugins.agp.application)
	alias(libs.plugins.kotlin.android)
	alias(libs.plugins.kotlin.compose)
	alias(libs.plugins.kotlin.serialization)
	alias(libs.plugins.mikepenz.aboutlibraries)
	alias(libs.plugins.ksp)
	alias(libs.plugins.mannodermaus.android.junit5)
	alias(libs.plugins.kotlin.parcelize)
	alias(libs.plugins.protobuf)
}

// Version override for the release workflow. Debug builds use their own
// dev channel version and embed the current git commit so the app can compare
// itself against the UntisPlus dev branch.
val versionNameValue = "v2.0.1"
val devVersionNameValue = "$versionNameValue-dev"

// Use the provider API so the external process and its output are tracked by the
// configuration cache; a plain ProcessBuilder is not supported there.
val gitCommitSha: String = providers.exec {
	commandLine("git", "rev-parse", "--short=7", "HEAD")
	workingDir(rootDir)
	isIgnoreExitValue = true
}.standardOutput.asText
	.map { it.trim().ifEmpty { "unknown" } }
	.get()

// SSO identity providers proven to render correctly inside the app's own WebView and
// complete auto-login on this project's target devices. A school's SSO button is only
// shown when its detected provider is in this list; any other provider falls back to
// the regular username/password login. The value lives in gradle.properties
// (ssoProviders=) so CI picks it up automatically; override for a trial build with e.g.:
//   ./gradlew assembleDebug -PssoProviders=OFFICE_365,GOOGLE
val ssoProviders = providers.gradleProperty("ssoProviders").orNull
	?.split(",")
	?.map { it.trim() }
	?.filter { it.isNotEmpty() }
	?.ifEmpty { listOf("OFFICE_365") }
	?: listOf("OFFICE_365")

// Derives a monotonic versionCode from versionName so bumping the name
// (e.g. v1.0.1 or v1.1.0) automatically raises the code for app stores.
// Stable releases end in 99; -betaN ends in N (1-98), keeping betas below final.

fun deriveVersionCode(name: String): Int {
	val match = Regex("v?(\\d+)\\.(\\d+)\\.(\\d+)(?:[-.]beta\\.?(\\d+))?").find(name)
		?: throw IllegalArgumentException("Cannot parse versionName '$name'")
	val base = match.groupValues[1].toInt() * 1_000_000 +
		match.groupValues[2].toInt() * 10_000 +
		match.groupValues[3].toInt() * 100
	val beta = match.groupValues[4]
	return if (beta.isEmpty()) base + 99 else base + beta.toInt()
}

android {
	compileSdk = 36
	namespace = "com.deelabs.untisplus"

	// Google's dependency metadata is not useful to a fully FOSS release and
	// is removed from both APK and AAB outputs.
	dependenciesInfo {
		includeInApk = false
		includeInBundle = false
	}

	androidResources {
		generateLocaleConfig = true
	}

	defaultConfig {
		applicationId = "com.deelabs.untisplus"
		minSdk = 21
		targetSdk = 36
		versionCode = deriveVersionCode(versionNameValue)
		versionName = versionNameValue
		vectorDrawables.useSupportLibrary = true
		testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

		buildConfigField(
			"String[]",
			"SSO_ENABLED_PROVIDERS",
			"{\"${ssoProviders.joinToString("\", \"")}\"}"
		)
		buildConfigField("String", "RELEASE_VERSION_NAME", "\"$versionNameValue\"")
		buildConfigField("String", "DEV_VERSION_NAME", "\"$devVersionNameValue\"")
		buildConfigField("String", "GIT_COMMIT_SHA", "\"${gitCommitSha}\"")

		ksp {
			arg("room.schemaLocation", "$projectDir/schemas")
		}
	}

	signingConfigs {
		val propertiesFile = file("signing.properties")

		val signingProperties = Properties()
		if (propertiesFile.exists()) {
			signingProperties.load(FileInputStream(propertiesFile))
		}

		if (file("UntisPlus.jks").exists()) {
			create("release") {
				storeFile = file("UntisPlus.jks")
				storePassword = signingProperties["keystorePassword"] as String? ?: System.getenv("KEYSTORE_PASSWORD")
				keyAlias = "release"
				keyPassword = signingProperties["keyReleasePassword"] as String? ?: System.getenv("KEY_RELEASE_PASSWORD")
			}

			getByName("debug") {
				storeFile = file("UntisPlus.jks")
				storePassword = signingProperties["keystorePassword"] as String? ?: System.getenv("KEYSTORE_PASSWORD")
				keyAlias = "debug"
				keyPassword = signingProperties["keyDebugPassword"] as String? ?: System.getenv("KEY_DEBUG_PASSWORD")
			}
		}
	}

	buildTypes {
		release {
			isMinifyEnabled = true
			isShrinkResources = true
			proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")

			if (file("UntisPlus.jks").exists()) {
				signingConfig = signingConfigs.getByName("release")
			}
		}

		create("dev") {
			applicationIdSuffix = ".dev"
			versionNameSuffix = "-beta+${gitCommitSha}"
			isMinifyEnabled = true
			isShrinkResources = true
			proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")

			if (file("UntisPlus.jks").exists()) {
				signingConfig = signingConfigs.getByName("release")
			}
		}

		create("devDebug") {
			applicationIdSuffix = ".dev.debug"
			versionNameSuffix = "-beta-debug+${gitCommitSha}"
			isMinifyEnabled = false
			isShrinkResources = false

			if (file("UntisPlus.jks").exists()) {
				signingConfig = signingConfigs.getByName("debug")
			}
		}

		debug {
			isMinifyEnabled = false
			isShrinkResources = false
			applicationIdSuffix = ".debug"
			versionNameSuffix = "-dev+${gitCommitSha}"

			kotlinOptions {
				freeCompilerArgs = listOf("-Xdebug")
			}

			if (file("UntisPlus.jks").exists()) {
				signingConfig = signingConfigs.getByName("debug")
			}
		}
	}

	buildFeatures {
		buildConfig = true
		compose = true
	}

	compileOptions {
		isCoreLibraryDesugaringEnabled = true

		sourceCompatibility = JavaVersion.VERSION_17
		targetCompatibility = JavaVersion.VERSION_17
	}

	kotlinOptions {
		jvmTarget = JavaVersion.VERSION_17.toString()
	}

	packaging {
		resources.excludes.add("META-INF/gradle/incremental.annotation.processors")
	}

	lint {
		// Translations are managed via Crowdin (crowdin.yml); default-locale strings can be
		// removed before the translations catch up, so don't fail the release on either the
		// missing- or the leftover-translation check. ImpliedQuantity fires on plural
		// translations (e.g. "un jour") that Crowdin produces without a %d placeholder;
		// they are not fixable here without hand-editing res/values-*.
		disable += "MissingTranslation"
		disable += "ExtraTranslation"
		disable += "ImpliedQuantity"
	}
}

kotlin {
	jvmToolchain(21)
}

aboutLibraries {
	collect.includePlatform = false
	library.duplicationMode = com.mikepenz.aboutlibraries.plugin.DuplicateMode.MERGE
}

protobuf {
	protoc {
		artifact = "com.google.protobuf:protoc:4.28.0"
	}

	// Generates the java Protobuf-lite code for the Protobufs in this project. See
	// https://github.com/google/protobuf-gradle-plugin#customizing-protobuf-compilation
	// for more information.
	generateProtoTasks {
		all().configureEach {
			builtins {
				id("java") {
					option("lite")
				}
			}
		}
	}

	androidComponents {
		onVariants(selector().all()) { variant ->
			// Dev channel gets its own monotonic versionCode so F-Droid can ship
			// both the stable and dev builds without colliding.
			if (variant.buildType == "dev" || variant.buildType == "devDebug") {
				variant.outputs.forEach { output ->
					output.versionCode.set(deriveVersionCode(versionNameValue) + 1)
				}
			}
			afterEvaluate {
				val capName = variant.name.capitalized()
				tasks.getByName<KotlinCompile>("ksp${capName}Kotlin") {
					setSource(tasks.getByName("generate${capName}Proto").outputs)
				}
			}
		}
	}
}

// Deterministic archives for reproducible F-Droid builds (SOURCE_DATE_EPOCH
// is provided by the build server / fdroidserver).
tasks.withType<AbstractArchiveTask>().configureEach {
	isPreserveFileTimestamps = false
	isReproducibleFileOrder = true
}

// fdroidserver always invokes `assemble<Flavor>Release` for a Builds entry;
// alias it to our `dev` build type so the dev entry can be verified as-is.
tasks.register("assembleDevRelease") {
	dependsOn("assembleDev")
}

dependencies {
	implementation(libs.androidx.activity.compose)
	implementation(libs.androidx.appcompat)
	implementation(libs.androidx.compose.animation)
	implementation(libs.androidx.compose.material3)
	implementation(libs.androidx.compose.runtime.livedata)
	implementation(libs.androidx.compose.ui)
	implementation(libs.androidx.compose.ui.tooling)
	implementation(libs.androidx.constraintlayout)
	implementation(libs.androidx.datastore)
	implementation(libs.androidx.fragment)
	implementation(libs.androidx.glance)
	implementation(libs.androidx.lifecycle)
	implementation(libs.androidx.lifecycle.compose)
	implementation(libs.androidx.navigation.compose)
	implementation(libs.androidx.preference)
	implementation(libs.androidx.recyclerview)
	implementation(libs.androidx.room.ktx)
	implementation(libs.androidx.room.runtime)
	implementation(libs.androidx.swiperefreshlayout)
	implementation(libs.androidx.work)
	implementation(libs.colormath)
	implementation(libs.coil)
	implementation(libs.coil.network.okhttp)
	implementation(libs.koin.android)
	implementation(libs.koin.androidx.compose)
	implementation(libs.koin.androidx.workmanager)
	implementation(libs.koin.core)
	implementation(libs.kotlin.reflect)
	implementation(libs.kotlinx.coroutines)
	implementation(libs.kotlinx.datetime)
	implementation(libs.kotlinx.serialization.cbor)
	implementation(libs.kotlinx.serialization.json)
	implementation(libs.ktor.client.cio)
	implementation(libs.ktor.client.content.negotiation)
	implementation(libs.ktor.serialization)
	implementation(libs.material)
	implementation(libs.material.theme.adapter)
	implementation(libs.mikepenz.aboutlibraries.compose)
	implementation(libs.mikepenz.aboutlibraries.core)
	implementation(libs.zxing)
	implementation(libs.protobuf.javalite)
	implementation(libs.androidx.transition.ktx)
	implementation(libs.andrew0000.cache)
	implementation(libs.sapuseven.protostore)
	implementation(libs.fornewid.placeholder.material3)
	implementation(libs.fornewid.material.motion.compose.core)

	coreLibraryDesugaring(libs.desugar.jdk.libs)

	ksp(libs.androidx.room.compiler)

	testImplementation(libs.junit.jupiter.api)
	testImplementation(libs.junit.jupiter.params)
	testRuntimeOnly(libs.junit.jupiter.engine)
	testRuntimeOnly(libs.junit.vintage.engine)

	testImplementation(libs.junit)
	testImplementation(libs.ktor.client.mock)
	testImplementation(libs.mock)
	testImplementation(libs.mockito)
	testImplementation(libs.koin.test)
	testImplementation(libs.koin.test.junit5)
	testImplementation(libs.hamcrest)
	testImplementation(libs.hamcrest.library)

	androidTestImplementation(libs.androidx.test)
	androidTestImplementation(libs.androidx.test.runner)
	androidTestImplementation(libs.androidx.compose.ui.test)
	androidTestImplementation(libs.koin.android.test)
	androidTestImplementation(libs.koin.test)
	debugImplementation(libs.androidx.compose.ui.test.manifest)

	// fix for Crash from missing `beginTransactionReadOnly()` method in Room due to sqlite version mismatch
	// see https://issuetracker.google.com/issues/400483860#comment7
	implementation("androidx.sqlite:sqlite:2.5.1")
	implementation("androidx.sqlite:sqlite-ktx:2.5.1")
	configurations.configureEach {
		resolutionStrategy {
			force("androidx.sqlite:sqlite:2.5.1")
			force("androidx.sqlite:sqlite-ktx:2.5.1")
		}
	}
	// end fix

	implementation(project(":api"))
	implementation(project(":material-color-utils"))
	implementation(project(":shared"))
}

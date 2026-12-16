plugins { id("com.android.application") }

android {
    namespace = "com.singfin.tv"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.singfin.tv"
        minSdk = 26
        targetSdk = 34
        versionCode = 2
        versionName = "1.1"
    }
    buildTypes {
        release {
            // Sideloaded only: sign with this computer's debug key, so updates built here install over it
            signingConfig = signingConfigs.getByName("debug")
        }
    }
    lint { disable += "ExpiredTargetSdkVersion" }
}

dependencies { testImplementation("junit:junit:4.13.2") }

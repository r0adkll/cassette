plugins { id("cassette.ui") }

kotlin {
  sourceSets {
    commonMain.dependencies {
      implementation(project(":features:settings:api"))
      implementation(project(":features:bikes:api"))
      implementation(project(":features:bikes:summary"))
      implementation(project(":features:capture:api"))
      implementation(project(":features:alerts:api"))
      implementation(project(":surfaces:wear:sync"))
      implementation(libs.navigationevent.compose)
      implementation(libs.kotlinx.datetime)
    }
    commonTest.dependencies { implementation(project(":features:settings:test")) }
    jvmTest.dependencies { implementation(compose.desktop.currentOs) }
  }
}

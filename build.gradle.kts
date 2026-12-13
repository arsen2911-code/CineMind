buildscript { repositories { google(); mavenCentral() }; dependencies { classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:2.4.0") } }
plugins {
 id("com.android.application") version "9.4.1" apply false
 id("com.google.devtools.ksp") version "2.3.9" apply false
}

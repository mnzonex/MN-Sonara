$ErrorActionPreference = "Stop"

$requiredGradleVersion = "9.1.0"

if (-not (Get-Command gradle -ErrorAction SilentlyContinue)) {
    throw "Gradle is not installed or is not on PATH. Open the project in Android Studio or install Gradle, then rerun this script."
}

Write-Host "Generating the Gradle Wrapper for Gradle $requiredGradleVersion..."
gradle wrapper --gradle-version $requiredGradleVersion --distribution-type bin

if ($LASTEXITCODE -ne 0) {
    throw "Gradle Wrapper generation failed."
}

$requiredFiles = @(
    "gradlew",
    "gradlew.bat",
    "gradle/wrapper/gradle-wrapper.jar",
    "gradle/wrapper/gradle-wrapper.properties"
)

$missing = $requiredFiles | Where-Object { -not (Test-Path $_) }
if ($missing.Count -gt 0) {
    throw "Wrapper generation did not create: $($missing -join ', ')"
}

Write-Host "Wrapper generated. Review and commit gradlew, gradlew.bat, and gradle/wrapper/gradle-wrapper.jar."

# DAYFLOW

**Take control of your time. Build your future.**

DAYFLOW is a native Android productivity and digital-wellbeing app. It is being developed offline-first with local storage and a privacy-focused approach.

## Phase 1 foundation

- Today dashboard with task creation, completion and deletion
- Habits list with daily check-off
- Focus timer with 15, 25 and 45 minute presets
- Progress snapshot
- Room database for locally persisted tasks and habits
- GitHub Actions debug APK build

## Technology

- Kotlin
- Jetpack Compose and Material 3
- Room database
- Coroutines and Flow
- GitHub Actions

## Build

The GitHub Actions workflow generates the Gradle wrapper, builds `:app:assembleDebug`, and uploads an artifact named **DAYFLOW-debug-apk**.

Open the repository's **Actions** tab, select the latest successful **DAYFLOW Android CI** run, and download its artifact.

## Privacy and permissions

Phase 1 requests no special permissions and does not monitor or block other apps. Future digital-wellbeing features will use transparent onboarding, explicit user authorization, and an emergency exit. Focus sessions will remain user-controlled.

## Current limitation

The Phase 1 focus timer runs while the app is open in the foreground. Background timing, usage analytics, and app blocking are planned for later milestones and are not claimed as implemented.

# KIASUO AI

Android app prototype for a personal school diary assistant.

## Current status

- Native Android app using Kotlin and Jetpack Compose.
- Main screen plus Grades, Schedule, Homework and AI Assistant sections.
- Explicit empty states: no school data is fabricated.
- No credentials, cookies or session tokens are collected.
- Live KИАСУО integration and AI provider are not connected yet.

## Build

GitHub Actions builds a debug APK on every push to `main` and on manual workflow dispatch.

Open **Actions → Android APK → latest successful run → Artifacts** and download `KIASUO-AI-debug`.

## Next integration step

Investigate an officially supported KИАСУО integration or documented export/sign-in flow before implementing synchronization. Never ask users to paste Госуслуги passwords or session tokens into the app.

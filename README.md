# FocusStudy Hub

Android study planner built with Kotlin and Jetpack Compose. It connects to a dedicated Supabase project for authentication, user goals, curriculum metadata, lessons, ministry-style question banks, study plans, flashcards, mind maps, and notes.

## Current foundation
- Email/password sign-up, sign-in, and sign-out through Supabase Auth.
- RTL Arabic dashboard and target-score setup.
- Dedicated Postgres schema with Row Level Security.
- GitHub Actions workflow for debug APK builds.

## In progress
- Import and verification of the complete 2026/2027 first-secondary curriculum from Ministry sources.
- AI provider integration for lesson explanations, flashcards, mind maps, and video scripts. No private AI key is embedded in the APK.

Official Ministry textbook library: https://studentbooks.moe.gov.eg/Books

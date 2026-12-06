# DAYFLOW

**Take control of your time. Build your future.**

DAYFLOW is a native Android productivity and digital-wellbeing app, designed with local-first data handling and explicit user control.

## Features

- Today dashboard with task creation, completion and deletion
- Habits and daily check-offs
- Focus timer and progress overview
- Study Intelligence: app-level usage totals for today, with user-controlled Study / Other / Ignore categories
- Optional app blocking for apps the user selects and only during a focus-blocking session they start
- Local preferences and task data

## Privacy and sensitive access

DAYFLOW does not request broad visibility into every installed package. The manifest declares a launcher-activity query so the app can discover launchable apps needed by its app list, rather than using `QUERY_ALL_PACKAGES`.

Study Intelligence uses Android's special Usage Access setting (`PACKAGE_USAGE_STATS`) to read app-level foreground-time summaries. This information is processed on-device by the current implementation; the app does not include a network upload feature for usage records.

App blocking is optional and requires the user to manually enable DAYFLOW's Accessibility Service in Android Settings. The service subscribes only to window-state-change events, checks whether the foreground package is one of the user's selected apps, and does not request access to window content (`canRetrieveWindowContent=false`). It does not inspect text, forms, passwords, or page contents. Blocking can be activated only by the user's in-app session switch and can be ended from the blocked screen.

Android may still show prominent warnings for sideloaded apps that request Usage Access or Accessibility access. Removing broad package visibility does not guarantee that Play Protect warnings will disappear. DAYFLOW does not attempt to hide its behaviour or bypass Play Protect.

## Build

GitHub Actions runs `:app:assembleDebug` and uploads the **DAYFLOW-debug-apk** artifact. A successful build confirms compilation and packaging, not a Play Protect certification or complete on-device security review.

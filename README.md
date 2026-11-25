# Bug Tracker (offline-first)

Android sample for CS 4405, Unit 3. Issue tickets are stored locally with Room,
synchronized with a REST backend through Retrofit, and pushed/pulled by a
WorkManager job that retries with exponential backoff when the device is
offline or the server fails.

## Modules

- `data/local` – Room entity, type converters, DAO, database
- `data/remote` – Retrofit API, DTOs, network client
- `data/repository` – offline-first repository (single source of truth = Room)
- `sync` – `SyncWorker` and `SyncScheduler` (retry with backoff)
- `ui` – `IssueEditorViewModel` (draft survives rotation and process death)

## Branching model

- `main` – always releasable; every release is tagged (`v1.0`, `v1.0.1`, `v1.1`)
- `feature/*` – one branch per feature, merged with `--no-ff`
- `hotfix/*` – branched from a release tag, merged back into `main` and tagged

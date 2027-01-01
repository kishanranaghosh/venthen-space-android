# Venthen Space Android Client

Production-oriented Kotlin & Jetpack Compose Android client for the **Venthen Space** backend, built with **MVVM + Clean Architecture**, **Dagger Hilt**, **Retrofit + OkHttp**, **Room** (metadata cache only), **Coil 3** (memory-only image loading), and the official **Clerk Android SDK** (`com.clerk:clerk-android-api`).

## 1. Architecture & Package Layout

Dependency direction flows strictly inward (`ui -> domain <- data`):

- `app/`: `VenthenApplication` (`@HiltAndroidApp`, initializes Clerk SDK & memory-only Coil `ImageLoader`), `MainActivity` (`@AndroidEntryPoint`).
- `di/`: `DatabaseModule`, `NetworkModule`, `RepositoryModule`.
- `domain/`: Framework-free models (`SpaceItem`, `AuthState`, `UploadCandidate`, `ApiKeyInfo`, `SpaceError`), repository interfaces (`AuthRepository`, `FileRepository`, `ApiKeyRepository`), and focused use cases.
- `data/`:
  - `auth/`: `ClerkTokenProvider`, `AuthInterceptor`, `TokenRefreshAuthenticator`, `ClerkAuthRepositoryImpl`.
  - `remote/`: `FilesApiService`, `FoldersApiService`, `IntegrationsApiService`, tolerant Kotlinx Serialization DTOs, `HttpErrorMapper`, and `StreamingUriRequestBody`.
  - `local/`: `VenthenDatabase`, `FileDao`, `FileEntity` (minimal metadata only, partitioned by `ownerId`).
  - `repository/`: `FileRepositoryImpl` (includes bounded-concurrency recursive traversal for Starred/Trash/Move views), `ApiKeyRepositoryImpl`.
- `ui/`: Compose Material 3 screens & `@HiltViewModel` ViewModels for **Auth** (Google & GitHub only), **Files**, **Starred**, **Trash**, **Preview**, **Profile**, and **Integrations** (Developer API keys).

## 2. Dependency Versions

Recorded in `gradle/libs.versions.toml`:

- Android Gradle Plugin: `9.4.1` (built-in Kotlin)
- Kotlin: `2.4.0`
- KSP: `2.3.6`
- Dagger Hilt: `2.61` (`androidx.hilt:hilt-navigation-compose:1.2.0`)
- Room: `2.7.1`
- Retrofit: `2.11.0` / OkHttp: `4.12.0` / Kotlinx Serialization JSON: `1.8.0`
- Compose BOM: `2026.02.01` / Navigation Compose: `2.8.7`
- Coil 3: `3.1.0`
- Clerk Android SDK: `com.clerk:clerk-android-api:1.4.0`

## 3. Configuration & OAuth Redirect Setup

- **Application ID**: `dev.venthen.space`
- **Clerk OAuth Redirect Deep Links** (registered by `clerk-android-api` `SSOReceiverActivity`):
  - `clerk://dev.venthen.space.callback`
  - `clerk://dev.venthen.space.oauth`
  - Register these redirect URLs in your Clerk Dashboard native/OAuth settings and enable **Google** and **GitHub** social connections.
- **Local configuration** (`local.properties`, gitignored):
  ```properties
  CLERK_PUBLISHABLE_KEY=pk_test_...
  API_BASE_URL_DEBUG=http://10.0.2.2:3000/
  API_BASE_URL_RELEASE=https://your-production-domain.example/
  ```
- **Cleartext HTTP**: Enabled **only** in `debug` (`app/src/debug/AndroidManifest.xml`) for local emulator development (`10.0.2.2`). `release` enforces HTTPS (`android:usesCleartextTraffic="false"`).

## 4. Storage, Cache, and Security Guarantees

- **No files or media stored on device**: Room persists minimal metadata only (`ownerId`, `id`, `name`, `parentId`, `mimeType`, `size`, `isFolder`, `isStarred`, `isTrash`, `createdAtEpochMs`, `updatedAtEpochMs`). It does **not** store `fileUrl`, `thumbnailUrl`, `providerFileId`, file bytes, tokens, or API keys.
- **No disk caches**: OkHttp `cache(null)` and Coil `CachePolicy.DISABLED` / `diskCache(null)` ensure no HTTP responses or image previews are written to disk.
- **Explicit export only**: Files are written to device storage only when the user explicitly selects **Save As** via Android's Storage Access Framework (`ActivityResultContracts.CreateDocument`).
- **Owner isolation & sign-out**: Room queries are partitioned by Clerk `ownerId`, and sign-out / account switches clear Room rows and in-memory URL caches.
- **Credentials**: Only Clerk session JWTs are used for user API requests. `CLERK_SECRET_KEY`, ImageKit private keys, and Venthen developer API keys are never embedded in the app.

## 5. Build & Test Commands

```bash
# Run JVM unit tests (mappers, Room partitioning, repository sync, use cases, ViewModels)
./gradlew testDebugUnitTest --no-daemon

# Build debug APK
./gradlew assembleDebug --no-daemon
```

## 6. Backend Prerequisites (Venthen Space Next.js Repo)

This workspace contains the Android client (`dev.venthen.space`) only; the Next.js backend repository is not present here. Before running end-to-end against a live backend, verify the following in the Next.js repository:

1. **Clerk native session JWT verification**: Confirm `clerkMiddleware` and `auth()` accept `Authorization: Bearer <clerk-session-token>` from native Android sessions (or add a server-side Clerk token verification adapter).
2. **`/api/v1/*` middleware exemption**: Exempt `/api/v1/*` from Clerk's blanket `auth.protect()` so server-to-server Venthen API key auth reaches `apiKeyOwner()`.
3. **Clerk Dashboard**: Enable Google and GitHub social connections and register `clerk://dev.venthen.space.callback` and `clerk://dev.venthen.space.oauth`.
4. **Database migrations**: Ensure `0001_add_provider_file_id.sql` and `0002_add_api_key_status.sql` are applied.
# venthen-space-android

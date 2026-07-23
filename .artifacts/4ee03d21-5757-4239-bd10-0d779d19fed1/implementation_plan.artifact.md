# Implement Room Auto-Migration

Change the database migration strategy from destructive recreation to auto-migration to prevent data loss in production.

## User Review Required

> [!IMPORTANT]
> This change removes `.fallbackToDestructiveMigration()`. Going forward, any schema changes **must** be accompanied by an incremented version and an entry in the `autoMigrations` list (or a manual migration). Failure to do so will cause the app to crash for users with an older database version.

## Proposed Changes

### Database Configuration

#### [MODIFY] [AppDatabase.kt](file:///home/dama/AndroidStudioProjects/Efoy/app/src/main/java/com/truwrk/efoy/data/AppDatabase.kt)
- Increment the database version from 9 to 10.
- Add `autoMigrations = [AutoMigration(from = 9, to = 10)]` to the `@Database` annotation.
- Remove the `.fallbackToDestructiveMigration()` call from the database builder.
- Add necessary imports for `AutoMigration`.

## Verification Plan

### Automated Tests
- Run `./gradlew :app:assembleDebug` to ensure the project builds and Room's KSP processor generates the migration code.
- If an Android device/emulator is available, I would normally verify that the app starts without crashing.

### Manual Verification
- After deployment, verify that existing data is preserved when the version is incremented.

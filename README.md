# NOTES. — Android starter project

A native Android Jetpack Compose notes app with a Liquid Glass-inspired interface.

## Included
- Create, edit, search, pin, archive and soft-delete notes
- Folders and tags
- Local persistence using Android SharedPreferences
- Liquid, AMOLED and Light appearance modes
- Adjustable editor font size
- JSON backup export and JSON/text import
- Markdown-style editor shortcuts for emphasis, headings, checklists, links and tables
- Animated screen transitions and translucent card styling

## Build
1. Install Android Studio (current stable) and Android SDK 35.
2. Open this folder in Android Studio.
3. Let Gradle sync.
4. Run on an Android device or emulator (Android 8.0+).

## Important implementation notes
This is a runnable starter, not a production release. Formatting shortcuts insert Markdown-style markup into the text editor; they do not yet render a WYSIWYG rich-text document. Notes are stored locally without encryption or cloud sync. Import/export currently supports JSON backup and text import. Before Play Store release, add automated tests, robust migration, encrypted storage, accessibility review, and backup/restore validation.

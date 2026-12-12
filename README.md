# Lingo

Lingo is a native Android app for studying Turkish with English or German explanations. The course ships in the APK. The manifest requests no internet permission. Pronunciation uses a local Turkish voice if one is installed.

## Run locally

Use JDK 17, Android SDK platform 35, build tools 35.0.0, platform tools and Python 3.10 or later. Set `ANDROID_HOME` to the SDK directory or configure `sdk.dir` in an untracked `local.properties`. The first Gradle build downloads dependencies.

```powershell
python tools/check.py
.\gradlew.bat testDebugUnitTest assembleDebug assembleDebugAndroidTest
.\gradlew.bat installDebug
.\gradlew.bat connectedDebugAndroidTest
```

On macOS or Linux use `./gradlew` and `python3`. The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`. Installation and connected tests require an authorized Android 8.0 or newer device or emulator.

## Device verification

Use the isolated QA build for tests that edit cards, language and progress. Run the following in PowerShell with a single authorized, unlocked device. If ADB lists two connections to the same phone, set `ANDROID_SERIAL` to one of them first. Keep the screen on. Use a disposable QA package, since these tests replace its test data.

```powershell
python -m unittest discover -s tools -p 'test_*.py'
.\gradlew.bat -PlingoQa=true assembleDebug assembleDebugAndroidTest
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
$runner = 'io.generalpawz.lingo.qa.test/androidx.test.runner.AndroidJUnitRunner'
foreach ($language in @('en','de')) {
    foreach ($phase in @('write','read')) {
        adb shell am force-stop io.generalpawz.lingo.qa
        adb shell am instrument -w -e class io.generalpawz.lingo.RestartTest -e phase $phase -e language $language $runner
    }
    adb shell am instrument -w -r -e language $language $runner
}
```

Inspect the raw instrumentation status for failures and skips. The audio synthesis test requires a locally installed Turkish voice. The missing-voice test exercises a translation fallback. The manually dispatched Android workflow uses a disposable emulator with airplane mode enabled, mobile data disabled and Wi-Fi off. The developer build uses `io.generalpawz.lingo` and production uses `io.generalpawz.lingo.turkish`. Back up progress in Settings before moving between them. The QA and regular debug jobs use the same output filenames, so rebuild without `-PlingoQa=true` before installing the regular debug app.

## Offline walkthrough

1. Open Lingo in airplane mode and choose English. Open Learn → Grammar. Tap each sentence to compare its parts, expand “Why it works”, then try a wrong answer and type a correction. After all three questions, check the topic picker for a check mark. Use “See it in a story” to jump to the relevant word. Lessons and Words remain available alongside Grammar.
2. Open Read and toggle word hints and translation separately. In the third Greetings story, tap Hoşça, select phrase, then tap kal. Save the phrase. Answer the comprehension question and check its supporting sentence.
3. In Explore, zoom the body diagram, select a region and save its word. Try Find the word, then choose Position and place the ball by tapping a numbered destination. Tap the speaker. With no offline Turkish voice installed, expect an installation hint.
4. In Cards, reveal an answer and grade it. Again schedules a ten-minute retry. Good and Easy mark a reviewed word as known in the reader until a lower grade. Open Collection to edit, group or suspend cards. Free practice uses the active group without updating the review schedule. Choose from translation, recall, typing, listening, dictation and multiple choice. Without a local Turkish voice the two audio prompts show a translation instead. Switch to German and reopen the app. Check the language, selected story, saved examples and review count.
5. Export a backup from Settings to a local file, add a temporary card and restore the backup. The temporary card should disappear. Check that opening malformed JSON leaves progress intact.

## Code and data

- `MainActivity.kt` hosts Compose navigation and speech. `GrammarScreen.kt`, `Lessons.kt`, `Reader.kt`, `Explore.kt` and `Cards.kt` contain the study screens.
- `Course.kt` reads the versioned course. `Study.kt` stores a serialized progress snapshot in Room and the explanation language in DataStore. Android's document picker handles manual JSON backups. Export before uninstalling.
- `Scheduler.kt` computes intervals from the grade and the previous memory state. Review timestamps use milliseconds since the Unix epoch.

## Author a course change

Edit UTF-8 files under `course/`. In `units.txt`, separate units with a line containing only `#`. Each block has an English and German title, three lessons, three stories and a vocabulary line. Use pipes between fields. Lesson fields are English title, German title, English explanation, German explanation and Turkish example. Story fields are Turkish, English and German.

Separate vocabulary entries with semicolons. Each entry uses `Turkish/English/German` with an optional fourth field for morphology such as `git>gid+iyor+um`. Define story tokens in the same or an earlier unit. The first definition of a Turkish key supplies its shared meaning. Put extra vocabulary in `vocabulary.txt`, one line per unit. In `scenes.txt`, keep vocabulary in the same order as the corresponding regions in `Explore.kt`.

Add missing dictionary stems in `stems.txt`. Each unit needs at least 50 distinct vocabulary keys and 30 eligible practice words. Keep `comprehension.txt` in story order. Each line contains a truth value (1 or 0), the one-based supporting sentence number, an English claim and a German claim, separated by pipes.

Use `context.txt` for word or phrase meanings specific to a story. Each line contains the one-based story number, the phrase as used in the story, and its English and German meanings, separated by pipes. The compiler checks that the phrase occurs there. Shared glossary entries must agree across files. The checked-in `progress-v1.json` pins lesson examples, story text and exercise prompts to existing learner progress. A new ordering needs a migration and a new reference map.

Use one ten-line block in `grammar.txt` per unit, separated by a line containing `#`. Keep the topic and practice question order stable because progress uses the question index within each unit.

1. Enter the two titles and a Turkish word from one of that unit’s stories. The reader opens at this word.
2. Give a short introduction in English and German.
3. Write two example lines. Mark the focus with brackets and split suffixes with `+`. Follow the Turkish sentence with both translations and both sets of matching glosses. Spaces inside brackets also separate parts.
4. Write a bilingual explanation, a line of forms separated by semicolons and a bilingual usage note.
5. Add three questions. Each line contains a prompt with one `___` gap, the correct answer, two distractors, both translations and both explanations. The UI shuffles the options.

Run `python tools/check.py --write` to regenerate `app/src/main/assets/tr.json`, then `python tools/check.py` to verify it. Commit the source and asset together. Saved progress uses positional indices for units, lessons, stories and words within a story. Changing their order requires a progress migration.

For further reading, Turkish Textbook covers [vowel harmony](https://www.turkishtextbook.com/lesson/vowel-harmony/), [specific objects](https://www.turkishtextbook.com/lesson/accusative-case-direct-object/), [past forms](https://www.turkishtextbook.com/lesson/past-tense-verbs/) and [the aorist](https://www.turkishtextbook.com/lesson/simple-present-tense-or-aorist/).

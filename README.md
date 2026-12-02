# LinguaGo – Language Learning & Translator (Kotlin, Jetpack Compose, Material 3)

## Open and run
1. Unzip, then in Android Studio choose **File > Open** and select the `LinguaGo` folder.
2. Wait for **Gradle Sync** to finish (first sync downloads dependencies; internet required).
   - If Android Studio offers an *Android Gradle Plugin upgrade*, you can accept it.
   - If it says the Android SDK is missing, click the install link it shows (API 35).
3. Pick an emulator or a phone and press **Run**.

Minimum Android version: 7.0 (API 24). Package: `com.example.linguago`.

## Features
- 4 tabs: Home, Learn, Translate, Profile
- Translator: ML Kit on-device translation (59 languages), auto-detect, swap, copy, share,
  text-to-speech, history, favorites, offline model manager, loading + error messages
- Learn: 54 lessons (Spanish, French, German; 6 topics x 3 levels), vocabulary search,
  favorites, flashcards, quizzes (multiple choice, fill-in-the-blank, sentence completion, matching)
- Home/Profile: daily goal, streak, word of the day, scores, saved items
- AdMob banners (Home and Learn > Lessons) and a capped interstitial after finished lessons/quizzes

## Translation service
Google ML Kit On-Device Translation + Language Identification.
- Free, no API key, no billing, no quota. Nothing secret is stored in the app.
- Each language model is about 30 MB and downloads once (internet needed for the first use of a language).
  After that, that language translates offline.
- Limits: quality is below cloud engines like Google Translate or DeepL; very long texts are slower
  (input is limited to 5,000 characters); no formality or glossary options.
- If you later want a cloud API (Google Cloud Translation, DeepL), put it behind your own backend
  server. Never put paid API keys inside the APK.

## AdMob: switch from test ads to your own
The project uses Google's official TEST IDs. Before publishing, edit `app/build.gradle.kts`
(`defaultConfig`) and replace all three values with IDs from https://admob.google.com :
- `manifestPlaceholders["admobAppId"]`  (App ID, format ca-app-pub-XXXX~YYYY)
- `ADMOB_BANNER_ID`  (Banner ad unit ID)
- `ADMOB_INTERSTITIAL_ID`  (Interstitial ad unit ID)
Never click your own live ads. Earnings depend on users, regions and ad demand and are not guaranteed.

Consent: the app uses Google's User Messaging Platform (UMP). Configure your consent message in the
AdMob console (Privacy & messaging) for EEA/UK users. Profile shows an "Ad privacy settings" button when required.

## Preparing for Google Play
1. Change the package name (`applicationId` + `namespace` in `app/build.gradle.kts`, then refactor the package).
2. Replace the test AdMob IDs (above). Update `versionCode` / `versionName` for each release.
3. Replace the launcher icon (`res/drawable/ic_launcher.xml`) with your own (Image Asset Studio).
4. **Build > Generate Signed App Bundle / APK**, choose *Android App Bundle*, create a keystore
   and keep it safe (you need it for every update).
5. Create the app in Play Console. Fill in the Data safety form (ads/advertising ID, no account data;
   translation history stays on the device), a privacy policy URL, content rating and target audience.
   If children are an intended audience, additional Families/ads rules apply.
6. Test the release build on a real device first (R8 minification is enabled for release).

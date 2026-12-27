# Sleeping Breaths

An Android app that counts a sleeping cat's or dog's breaths and keeps the numbers for the vet.
A rising breathing rate during sleep can be an early sign that heart disease is getting worse.

Dedicated to Glasha, a much-loved cat who had heart disease.
The cat in the app and on its icon, and the drawings that show how to count, were made with Gemini. None of them is a photo of Glasha.

- Tap at every breath for 30 or 60 seconds. The count is saved at once.
- See the history as a list and a chart, against the limit your vet gave you.
- Add past counts you made without the app, for example from a notebook.
- Save everything to a readable JSON file, and open it again on any phone.
- 19 languages: Arabic, Chinese (simplified and traditional), Dutch, English, French, German, Hindi, Indonesian, Italian,
  Japanese, Korean, Polish, Portuguese (Brazil), Russian, Spanish, Turkish, Ukrainian and Vietnamese. The app follows the phone, or you can choose one under More.

Free, with no ads, no account and no permissions, not even internet access. MIT licence. [Privacy policy](docs/privacy.md).

Questions: info@katekit.com

The app counts and remembers. It doesn't diagnose, and it's no substitute for a vet.

## Build

Needs JDK 17 and the Android SDK (platform 37), with `sdk.dir` set in `local.properties`.

    ./gradlew :app:testDebugUnitTest   # tests, and pictures of every screen in app/build/screens
    ./gradlew :app:assembleDebug       # app/build/outputs/apk/debug/app-debug.apk

## The one rule

Never lose a record. Database upgrades only add. Opening a backup only adds what is missing.
A count is saved before the result is shown.

## Where the advice comes from

- [VCA: home breathing rate](https://vcahospitals.com/know-your-pet/home-breathing-rate-) (30 breaths a minute, and counting again over two hours)
- [Tufts: monitoring heart disease at home](https://vet.tufts.edu/foster-hospital-small-animals/specialty-services/cardiology/heartsmart/heart-disease-treatments/monitoring-heart-disease-treatment-home) (counting for 30 seconds, not while panting)
- [Sleeping breathing rates in cats](https://pmc.ncbi.nlm.nih.gov/articles/PMC11383104) (under 30 in healthy cats)

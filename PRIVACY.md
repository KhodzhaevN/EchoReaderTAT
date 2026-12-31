# Privacy Policy

**Last updated:** December 30, 2026

Supertonic TTS is an open-source, on-device text-to-speech application. This service is provided by the developer at no cost and is intended for use as is.

This page is used to inform users regarding the policies with the collection, use, and disclosure of Personal Information if anyone decides to use the Service.

## Information Collection and Use

TeraTTS keeps reading positions, saved quotes and notes, listening statistics and up to 30 recent jumps per book in the app's local storage.

Reading position sync is off by default. If you select a shared folder for sync, the app writes a JSON file containing book identifiers, chapter numbers, positions, timestamps and excerpts of up to 80 characters from the text. The file name includes a random identifier for this installation. Anyone with access to that folder may read the files. Use a private folder. Disabling sync stops future exchanges and leaves existing files in the folder.

Automatic copy (Android 10 and later) is off until you turn it on. When on, the app writes a JSON file to Download/TeraTTS at most once a day and keeps the last three. The file contains reading positions with short excerpts, quotes, notes, voice settings of books, stresses, your dictionary, listening statistics and reading filters as plain text. Other apps with access to files may read it. The files stay when the app is removed.

*   **Translation:** When you touch a word, hold a phrase or show the translation under paragraphs, the sentence is translated by the translator chosen in the settings.
    *   *Google, and the phone when offline* (the default): the sentences are sent over HTTPS to a Google translation server, without an account or any identifier added by this app. Google sees your IP address and handles the text under its own policy.
    *   *Hints over words* (off until you turn them on): to pick the right meaning, the sentences around the page are translated by the same service even when the translation is not shown. With DeepL, Yandex or AI nothing is sent for hints.
    *   *Phone only*: Google ML Kit translates on the device. The text does not leave it. The language model is downloaded once.
    *   *DeepL, Yandex Translate, an AI service*: the sentences go to the service whose key you entered. For AI, the sentence and its paragraph are sent, and your question if you ask one.
    *   Translations are kept on the device so that the same text is not sent again. Your keys are stored on the device only. They are excluded from the reading copy, from sync and from Android cloud backup. A direct transfer from an old phone to a new one, if you use it, carries them over with the rest of the app.
*   **Catalogue:** The list of books is inside the app. When you download a book, the app connects to GitHub (the Standard Ebooks collection) or to Project Gutenberg. When you search Project Gutenberg, your query is sent there. These sites see your IP address.
*   **Offline Processing:** Local speech synthesis uses ONNX Runtime and a native Rust core. Optional export, backup and sync can transfer data off the device when you use them.
*   **Permissions:** The app requests certain permissions strictly for core functionality:
    *   **Internet:** Used for downloading voices and books, for translation as described above, for web pages you open by a link and for checking new versions.
    *   **Storage (READ_EXTERNAL_STORAGE):** Used to read ebook files or documents for text extraction.
    *   **Foreground Service:** Used to allow continuous audio playback while the app is in the background or when the screen is off.
    *   **Wake Lock:** Ensures the device doesn't sleep during synthesis or playback.
*   **A story made for you:** When you press "Сочинить историю", the genre, your wish and up to ten words from your cards are sent to the AI service whose key you entered. The story is kept on the device.
*   **Saying aloud:** When you tap "Сказать" or "Рассказать" after an episode, the speech recognition of your phone opens (usually Google's). It listens and may process the sound on its own servers under its own policy. This app has no access to the microphone and receives only the recognised text, which is not stored.
*   **ContexTAT:** If ContexTAT is installed on the same phone, saved words and the progress of cards are exchanged with it directly on the device.
*   **No Tracking:** We do not use any third-party analytics, tracking SDKs, or advertising libraries.

## Changes to This Privacy Policy

I may update our Privacy Policy from time to time. You are advised to review this page periodically for any changes. Any changes will be posted on this page and are effective immediately.

## Contact Us

If you have any questions or suggestions about this Privacy Policy, please contact:

**Email:** dev.brahmadeo@gmail.com

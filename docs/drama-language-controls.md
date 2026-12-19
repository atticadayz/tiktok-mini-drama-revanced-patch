# Mini Drama Language Controls — investigation

The goal is a drama-only **Drama Languages** action in the long-press menu:
- Audio: Chinese (original) / English (dubbed).
- Large drama subtitles: English / Off.
- Remember selections between episodes.
- Leave TikTok's existing Aa captions, ordinary videos, and all other patches unchanged.

This branch does not yet contain the finished menu or selector. Its first optional patch is a read-only diagnostic for TikTok 46.9.3, native series playback. The exact source APK SHA-256 is `56dc6309c1d485aaa0f1b04d097d57364371c7241567156a70ce1bf373ee34ed`.

## Static findings

- `classes3.dex`: `LX/04gn;->LJLZ(Ljava/lang/String;)V` switches an available audio language by mapping the language code to the player audio-info ID. It supports an original-track fallback. It cannot create a missing English or Chinese track.
- `classes4.dex`: `LX/05t4;->LJ(Lcom/ss/android/ugc/aweme/feed/model/Aweme;)LX/0J2G;` distinguishes translated audio from translated video and consults the item's audio/translated-video metadata.
- `classes6.dex`: `PaidContentMiniDramaInfo.getRecommendMultiLang()` exposes drama-specific language metadata. It is passed through native series routing; this is not evidence of independent subtitle switching.
- `classes3.dex` / `classes5.dex`: caption metadata contains `originalCaptionLanguage` and nullable `isBurninCaption`. It can describe the original caption, but does not prove that the visible large subtitles are the caption being described.
- `classes26.dex`: `PaidContentVideoViewHolder.onResumePlay(String)` accesses the currently playing item and is suitable for a narrow native drama diagnostic.

## Device test

Use the experimental patch bundle, not the main branch's release. Select **Inspect Mini Drama language tracks (test)** in addition to your normal patches. The test patch is off by default. When a native mini-drama resumes, a short on-screen toast reports its metadata; it also writes the same line to Android's local log under `MiniDramaLanguageProbe`.

For the same episode:
1. Set TikTok's app language to Chinese, open the episode, pause and resume. Record the toast, actual spoken audio, and large subtitle language.
2. Set app language to English and repeat at the same scene. Record the same observations.
3. Turn the original Aa captions off to distinguish them from the drama subtitles. Turn them back on afterward if desired.

Interpretation:
- TTS: number of advertised dubbing entries, not necessarily distinct languages.
- Video: whether a separate translated video object is available.
- DASH: number of original video's audio representations; multiple bitrates can represent the same language.
- Caption and Burn-in: original-caption language and reported burn-in flag; null/unknown is not proof that no track exists.

The probe does not upload data or read personal identifiers. It does not modify playback, subtitles, translations, locale, or ads. Native series may behave differently from embedded Minis; if the toast does not appear, the player route or item metadata must be investigated further.

## Implementation gates

Before shipping the requested selector, identify where the actual episode obtains original/dubbed audio and the large subtitle track or separate video rendition. If the large subtitles are encoded as pixels in the available video, a player preference cannot turn those pixels off; a clean rendition plus a separate caption source would be needed. Disable unavailable combinations instead of changing the user's app language or the existing Aa controls.

Build and on-device playback checks must pass with both the old ad patch and the new optional patch before merging. No production manifest or stable release should change during this investigation.


## Follow-up: request-language experiment and crash

The v0.2.28 experiment modified the shared CommonParamsTTNetHandler and an on-device test reported app startup crashes, including on a likely ordinary video. The failure could involve verification or execution of that global hook; the Android crash stack trace is not available, so the precise cause is not established. Main v0.2.29 removed the experiment.

The replacement **Chinese mini-drama API language (test)** changes four runtime annotations on abstract Retrofit methods in the original APK's classes26.dex only: two feed/preload declarations in ISeriesFeedApi and two video-preload declarations in MiniDramaVideoApi. Exact original URLs, method flags (public abstract), null method implementations, annotation types and expected values are checked before replacing the route and adding an Accept-Language header. It does not inject instructions, alter existing signatures or patch the common network handler. TikTok's URL parser supports static query strings; the common query writer may nevertheless override them. The app's interface and other requests should be unaffected, and subtitle/audio combinations remain unverified.

Keep this candidate separate from the regular source until on-device checks pass. Use the experimental branch manifest and select only the new language experiment and the usual ad/screenshot patches. Leave the old diagnostic disabled. First check app startup and ordinary feed playback; then open a fresh mini-drama from the drama catalog while TikTok is in English. Observe spoken language and large subtitles. If the drama still uses English audio, the preference may have been overridden or the selected player may use other endpoints. If the candidate fails, disable it and return to the regular patch source; do not clear app data unnecessarily. Do not regress to the shared-handler experiment without a crash trace and verification.

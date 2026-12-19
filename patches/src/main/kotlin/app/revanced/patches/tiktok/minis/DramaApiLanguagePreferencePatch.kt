package app.revanced.patches.tiktok.minis

import app.revanced.patcher.firstMethod
import app.revanced.patcher.patch.PatchException
import app.revanced.patcher.patch.bytecodePatch
import app.revanced.com.android.tools.smali.dexlib2.mutable.MutableAnnotation
import com.android.tools.smali.dexlib2.AnnotationVisibility
import com.android.tools.smali.dexlib2.iface.value.StringEncodedValue
import com.android.tools.smali.dexlib2.immutable.ImmutableAnnotation
import com.android.tools.smali.dexlib2.immutable.ImmutableAnnotationElement
import com.android.tools.smali.dexlib2.immutable.value.ImmutableArrayEncodedValue
import com.android.tools.smali.dexlib2.immutable.value.ImmutableStringEncodedValue

private data class DramaRoute(
    val owner: String,
    val method: String,
    val routeAnnotation: String,
    val headerAnnotation: String,
    val path: String,
)

/**
 * Annotation-only experiment for TikTok 46.9.3 (2024609030).
 *
 * Four public abstract Retrofit methods in classes26.dex have been
 * verified against the original APK. Change their runtime HTTP annotations
 * only. Never inject instructions or change registers, method signatures,
 * common network handlers, account/region settings, app language, or playback.
 *
 * The common-parameter implementation can overwrite explicit query values,
 * so this is an unverified preference, not a promised rendition selector.
 * The Accept-Language header is also confined to these same methods.
 * There is no diagnostic toast. Existing video subtitles may be burned in.
 */
@Suppress("unused")
val dramaApiLanguagePreferencePatch = bytecodePatch(
    name = "Chinese mini-drama API language (test)",
    description = "Annotation-only language preference on four drama-specific feed/preload APIs. No startup network hook or popups. The server may ignore the preference or return a rendition with large Chinese subtitles.",
    use = false,
) {
    compatibleWith("com.zhiliaoapp.musically"("46.9.3"))

    apply {
        val feedApi = "Lcom/ss/android/ugc/aweme/series/feed/tab/common/repo/ISeriesFeedApi;"
        val videoApi = "Lcom/ss/android/ugc/aweme/minidrama/common/preload/MiniDramaVideoApi;"
        val targets = listOf(
            DramaRoute(feedApi, "fetchSeriesFeedList", "LX/06uL;", "LX/06uv;", "tiktok/v1/paid_content/mini_drama/feed"),
            DramaRoute(feedApi, "preloadSeriesFeedList", "LX/06uL;", "LX/06uv;", "tiktok/v1/paid_content/mini_drama/feed_preload"),
            DramaRoute(videoApi, "getMiniDramaVideoList", "LX/074B;", "LX/074c;", "{path}"),
            DramaRoute(videoApi, "getMiniDramaVideoListByIds", "LX/074B;", "LX/074c;", "{path}"),
        )

        for (target in targets) {
            val method = firstMethod {
                definingClass == target.owner && name == target.method
            }
            if (method.accessFlags != 0x401 || method.implementation != null) {
                throw PatchException("Expected abstract drama API method: ${target.method}")
            }
            val route = method.annotations.singleOrNull { it.type == target.routeAnnotation }
                ?: throw PatchException("Missing expected drama route annotation: ${target.method}")
            val element = route.elements.singleOrNull { it.name == "value" }
                ?: throw PatchException("Missing drama route URL: ${target.method}")
            val original = element.value as? StringEncodedValue
                ?: throw PatchException("Unexpected drama route URL value: ${target.method}")
            if (route.visibility != AnnotationVisibility.RUNTIME || original.value != target.path ||
                method.annotations.any { it.type == target.headerAnnotation }
            ) {
                throw PatchException("Unexpected drama API metadata: ${target.method}")
            }

            // Preserve every other route annotation element. These static
            // query keys have no Retrofit replacement blocks; the existing
            // {path} placeholder, where present, remains in the URL path.
            val newPath = target.path + "?app_language=zh-Hant&locale=zh-Hant-TW"
            val newRoute = MutableAnnotation(
                ImmutableAnnotation(
                    route.visibility,
                    route.type,
                    route.elements.map {
                        if (it.name == "value") {
                            ImmutableAnnotationElement(it.name, ImmutableStringEncodedValue(newPath))
                        } else {
                            ImmutableAnnotationElement.of(it)
                        }
                    },
                ),
            )
            // The APK's Retrofit parser explicitly understands these two
            // @Headers annotation types and accepts static Name: Value entries.
            val languageHeader = MutableAnnotation(
                ImmutableAnnotation(
                    AnnotationVisibility.RUNTIME,
                    target.headerAnnotation,
                    listOf(
                        ImmutableAnnotationElement(
                            "value",
                            ImmutableArrayEncodedValue(
                                listOf(ImmutableStringEncodedValue("Accept-Language: zh-Hant-TW,zh;q=0.9")),
                            ),
                        ),
                    ),
                ),
            )
            if (!method.annotations.remove(route)) {
                throw PatchException("Could not replace original drama annotation: ${target.method}")
            }
            method.annotations.add(newRoute)
            method.annotations.add(languageHeader)
        }
    }
}

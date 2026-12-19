package app.revanced.patches.tiktok.minis

import app.revanced.patcher.firstMethod
import app.revanced.patcher.extensions.InstructionExtensions.addInstructions
import app.revanced.patcher.patch.PatchException
import app.revanced.patcher.patch.bytecodePatch
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction

private const val HOLDER = "Lcom/ss/android/ugc/aweme/series/commonfeed/holder/PaidContentVideoViewHolder;"
private const val AWEME = "Lcom/ss/android/ugc/aweme/feed/model/Aweme;"

/**
 * Opt-in diagnostic, not a language selector.
 * Verified DEX target: TikTok 46.9.3 build 2024609030,
 * classes26.dex, PaidContentVideoViewHolder.onResumePlay(String).
 * Only native series episodes with PaidContentMiniDramaInfo and a matching
 * playing item qualify. This does not change audio, captions, locale,
 * requests, playback, or the existing patches.
 *
 * The displayed values are metadata, not proof that a particular large
 * subtitle is burned in or that different audio representations are languages.
 * No URLs, titles, account identifiers, or episode IDs are logged.
 */
@Suppress("unused")
val miniDramaLanguageProbePatch = bytecodePatch(
    name = "Inspect Mini Drama language tracks (test)",
    description = "Experimental: shows audio-track counts, translated-video presence and caption metadata when a native mini-drama plays. Does not change languages.",
    use = false,
) {
    compatibleWith("com.zhiliaoapp.musically"("46.9.3"))

    apply {
        val method = firstMethod("paid_series_detail_page") {
            definingClass == HOLDER && name == "onResumePlay" &&
                returnType == "V" &&
                parameterTypes.map { it.toString() } == listOf("Ljava/lang/String;")
        }
        val implementation = method.implementation
            ?: throw PatchException("Missing native drama resume implementation")
        val refs = implementation.instructions.mapNotNull {
            (it as? ReferenceInstruction)?.reference?.toString()
        }
        if (implementation.registerCount != 5 ||
            "Lcom/ss/android/ugc/aweme/feed/adapter/VideoViewCell;->onResumePlay(Ljava/lang/String;)V" !in refs ||
            "Lcom/ss/android/ugc/aweme/feed/adapter/VideoBaseCell;->LLJLIL:$AWEME" !in refs ||
            "$AWEME->getAid()Ljava/lang/String;" !in refs
        ) {
            throw PatchException("Unexpected native drama resume layout")
        }

        // p0 is the holder, p1 is the playing source ID; v0-v2 are
        // unused local registers at entry. Neither input is modified.
        method.addInstructions(
            0,
            """
                iget-object v1, p0, Lcom/ss/android/ugc/aweme/feed/adapter/VideoBaseCell;->LLJLIL:Lcom/ss/android/ugc/aweme/feed/model/Aweme;
                if-eqz v1, :md_probe_done
                invoke-virtual {v1}, Lcom/ss/android/ugc/aweme/feed/model/Aweme;->getAid()Ljava/lang/String;
                move-result-object v2
                if-eqz v2, :md_probe_done
                invoke-virtual {v2, p1}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
                move-result v2
                if-eqz v2, :md_probe_done
                invoke-virtual {v1}, Lcom/ss/android/ugc/aweme/feed/model/Aweme;->getMPaidContentInfo()Lcom/ss/android/ugc/aweme/feed/model/PaidContentInfo;
                move-result-object v2
                if-eqz v2, :md_probe_done
                invoke-virtual {v2}, Lcom/ss/android/ugc/aweme/feed/model/PaidContentInfo;->getPaidContentMiniDramaInfo()Lcom/ss/android/ugc/aweme/feed/model/PaidContentMiniDramaInfo;
                move-result-object v2
                if-eqz v2, :md_probe_done

                new-instance v0, Ljava/lang/StringBuilder;
                invoke-direct {v0}, Ljava/lang/StringBuilder;-><init>()V
                const-string v2, "TTS:"
                invoke-virtual {v0, v2}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
                invoke-virtual {v1}, Lcom/ss/android/ugc/aweme/feed/model/Aweme;->getAudio()Lcom/ss/android/ugc/aweme/feed/model/Audio;
                move-result-object v2
                if-eqz v2, :md_no_tts
                invoke-virtual {v2}, Lcom/ss/android/ugc/aweme/feed/model/Audio;->getTtsInfos()Ljava/util/List;
                move-result-object v2
                if-eqz v2, :md_no_tts
                invoke-interface {v2}, Ljava/util/List;->size()I
                move-result v2
                goto :md_tts_count
                :md_no_tts
                const/4 v2, 0x0
                :md_tts_count
                invoke-virtual {v0, v2}, Ljava/lang/StringBuilder;->append(I)Ljava/lang/StringBuilder;

                const-string v2, " Video:"
                invoke-virtual {v0, v2}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
                invoke-virtual {v1}, Lcom/ss/android/ugc/aweme/feed/model/Aweme;->getTranslatedVideo()Lcom/ss/android/ugc/aweme/feed/model/video/TranslatedVideo;
                move-result-object v2
                if-eqz v2, :md_no_video
                invoke-virtual {v2}, Lcom/ss/android/ugc/aweme/feed/model/video/TranslatedVideo;->getVideo()Lcom/ss/android/ugc/aweme/feed/model/Video;
                move-result-object v2
                if-eqz v2, :md_no_video
                const-string v2, "Y"
                goto :md_video_value
                :md_no_video
                const-string v2, "N"
                :md_video_value
                invoke-virtual {v0, v2}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;

                const-string v2, " DASH:"
                invoke-virtual {v0, v2}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
                invoke-virtual {v1}, Lcom/ss/android/ugc/aweme/feed/model/Aweme;->getOriginalVideo()Lcom/ss/android/ugc/aweme/feed/model/Video;
                move-result-object v1
                if-eqz v1, :md_no_dash
                iget-object v2, v1, Lcom/ss/android/ugc/aweme/feed/model/Video;->bitRateAudio:Ljava/util/List;
                if-eqz v2, :md_no_dash
                invoke-interface {v2}, Ljava/util/List;->size()I
                move-result v2
                goto :md_dash_count
                :md_no_dash
                const/4 v2, 0x0
                :md_dash_count
                invoke-virtual {v0, v2}, Ljava/lang/StringBuilder;->append(I)Ljava/lang/StringBuilder;

                const-string v2, "\nCaption:"
                invoke-virtual {v0, v2}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
                if-eqz v1, :md_no_caption
                invoke-virtual {v1}, Lcom/ss/android/ugc/aweme/feed/model/Video;->getCaptionModel()Lcom/ss/android/ugc/aweme/feed/model/CaptionModel;
                move-result-object v1
                if-eqz v1, :md_no_caption
                iget-object v1, v1, Lcom/ss/android/ugc/aweme/feed/model/CaptionModel;->originalCaptionLanguage:Lcom/ss/android/ugc/aweme/feed/model/CaptionLanguage;
                if-eqz v1, :md_no_caption
                iget-object v2, v1, Lcom/ss/android/ugc/aweme/feed/model/CaptionLanguage;->languageCode:Ljava/lang/String;
                invoke-virtual {v0, v2}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
                const-string v2, " Burn-in:"
                invoke-virtual {v0, v2}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
                invoke-virtual {v1}, Lcom/ss/android/ugc/aweme/feed/model/CaptionLanguage;->isBurninCaption()Ljava/lang/Boolean;
                move-result-object v2
                invoke-virtual {v0, v2}, Ljava/lang/StringBuilder;->append(Ljava/lang/Object;)Ljava/lang/StringBuilder;
                goto :md_probe_display
                :md_no_caption
                const-string v2, "unknown"
                invoke-virtual {v0, v2}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;

                :md_probe_display
                invoke-virtual {v0}, Ljava/lang/StringBuilder;->toString()Ljava/lang/String;
                move-result-object v0
                const-string v2, "MiniDramaLanguageProbe"
                invoke-static {v2, v0}, Landroid/util/Log;->i(Ljava/lang/String;Ljava/lang/String;)I
                iget-object v1, p0, Lcom/ss/android/ugc/aweme/feed/adapter/VideoViewCell;->LLLLLILLIL:Landroid/view/ViewGroup;
                if-eqz v1, :md_probe_done
                invoke-virtual {v1}, Landroid/view/View;->getContext()Landroid/content/Context;
                move-result-object v1
                if-eqz v1, :md_probe_done
                const/4 v2, 0x1
                invoke-static {v1, v0, v2}, Landroid/widget/Toast;->makeText(Landroid/content/Context;Ljava/lang/CharSequence;I)Landroid/widget/Toast;
                move-result-object v0
                invoke-virtual {v0}, Landroid/widget/Toast;->show()V
                :md_probe_done
                nop
            """.trimIndent(),
        )
    }
}

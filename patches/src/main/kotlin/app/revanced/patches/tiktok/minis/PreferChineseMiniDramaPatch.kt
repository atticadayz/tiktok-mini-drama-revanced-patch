package app.revanced.patches.tiktok.minis

import app.revanced.patcher.firstMethod
import app.revanced.patcher.extensions.InstructionExtensions.addInstructions
import app.revanced.patcher.patch.PatchException
import app.revanced.patcher.patch.bytecodePatch
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction

private const val HANDLER = "Lcom/ss/android/ugc/aweme/net/partner/CommonParamsTTNetHandler;"
private const val BUILD_PARAMS = "LX/03JI;->LIZJ(Ljava/util/Map;Z)V"
private const val MAP_ENTRIES = "Ljava/util/LinkedHashMap;->entrySet()Ljava/util/Set;"

/**
 * Opt-in request-language experiment. TikTok 46.9.3, APK build
 * 2024609030. In classes3.dex, CommonParamsTTNetHandler populates a
 * fresh LinkedHashMap (v0) then copies its entries into the request.
 * Override only existing language keys, and only on explicit, read-only
 * mini-drama routes or a native collection-video GET route explicitly
 * carrying drama_request_type. No global locale, client captions,
 * ordinary video requests, authentication or ad state is modified.
 *
 * Server rendition selection has not been verified. This is NOT an
 * independent audio/subtitle selector. A Chinese rendition may include
 * burned-in Chinese text. No UI or diagnostic toasts are injected.
 */
@Suppress("unused")
val preferChineseMiniDramaPatch = bytecodePatch(
    name = "Prefer Chinese mini-drama rendition (test)",
    description = "Experimental: requests the Traditional Chinese rendition on supported drama routes without changing TikTok's app language. The large subtitles may also change to Chinese. No playback popup.",
    use = false,
) {
    compatibleWith("com.zhiliaoapp.musically"("46.9.3"))

    apply {
        val method = firstMethod("aweme_request_hpack_optimization_v2") {
            definingClass == HANDLER && name == "LJFF" && returnType == "V" &&
                parameterTypes.map { it.toString() } == listOf("LX/070Y;", "LX/071q;")
        }
        val implementation = method.implementation
            ?: throw PatchException("Missing TTNet common-parameter implementation")
        if (implementation.registerCount != 9) {
            throw PatchException("Unexpected TTNet parameter register layout")
        }

        val instructions = implementation.instructions
        val index = instructions.withIndex().filter { (_, insn) ->
            insn.opcode == Opcode.INVOKE_STATIC &&
                (insn as? ReferenceInstruction)?.reference?.toString() == BUILD_PARAMS
        }.singleOrNull()?.index ?: throw PatchException("Expected one common parameter map builder")
        val builder = instructions[index] as? FiveRegisterInstruction
            ?: throw PatchException("Unexpected common parameter map builder format")
        val next = instructions.getOrNull(index + 1) as? ReferenceInstruction
        if (builder.registerCount != 2 || builder.registerC != 0 || builder.registerD != 5 ||
            next?.reference?.toString() != MAP_ENTRIES
        ) {
            throw PatchException("Unexpected TTNet common parameter map flow")
        }
        // v0 is the freshly built, mutable map. p1 is the request holder.
        // v3 and v5 are live and are preserved; v1, v2 and v4 are dead
        // here and initialized by the original code before use.
        method.addInstructions(
            index + 1,
            """
                iget-object v1, p1, LX/070Y;->LIZJ:Lcom/bytedance/retrofit2/client/Request;
                if-eqz v1, :drama_locale_done
                invoke-virtual {v1}, Lcom/bytedance/retrofit2/client/Request;->getPath()Ljava/lang/String;
                move-result-object v1
                if-eqz v1, :drama_locale_done
                const-string v2, "/tiktok/v1/paid_content/mini_drama/feed"
                invoke-virtual {v2, v1}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
                move-result v4
                if-nez v4, :drama_locale_override
                const-string v2, "/tiktok/v1/paid_content/mini_drama/feed_preload"
                invoke-virtual {v2, v1}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
                move-result v4
                if-nez v4, :drama_locale_override
                const-string v2, "/tiktok/v1/paid_content/mini_drama/video"
                invoke-virtual {v2, v1}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
                move-result v4
                if-nez v4, :drama_locale_override
                const-string v2, "/tiktok/v1/paid_content/mini_drama/video_by_ids"
                invoke-virtual {v2, v1}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
                move-result v4
                if-nez v4, :drama_locale_override
                const-string v2, "/tiktok/md/mini_drama/feed/v1/"
                invoke-virtual {v2, v1}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
                move-result v4
                if-nez v4, :drama_locale_override
                const-string v2, "/tiktok/md/mini_drama/feed_preload/v1/"
                invoke-virtual {v2, v1}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
                move-result v4
                if-nez v4, :drama_locale_override
                const-string v2, "/tiktok/v1/paid_content/collection/mini_drama_list"
                invoke-virtual {v2, v1}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
                move-result v4
                if-nez v4, :drama_locale_override
                const-string v2, "/tiktok/v1/paid_content/mini_drama_center"
                invoke-virtual {v2, v1}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
                move-result v4
                if-nez v4, :drama_locale_override
                const-string v2, "/tiktok/v1/paid_content/mini_drama_center/preload"
                invoke-virtual {v2, v1}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
                move-result v4
                if-nez v4, :drama_locale_override
                const-string v2, "/tiktok/v2/paid_content/mini_drama_center"
                invoke-virtual {v2, v1}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
                move-result v4
                if-nez v4, :drama_locale_override

                const-string v2, "/tiktok/v3/paid_content/collection/video"
                invoke-virtual {v2, v1}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
                move-result v4
                if-eqz v4, :drama_locale_done
                iget-object v1, p1, LX/070Y;->LIZJ:Lcom/bytedance/retrofit2/client/Request;
                invoke-virtual {v1}, Lcom/bytedance/retrofit2/client/Request;->getMethod()Ljava/lang/String;
                move-result-object v2
                const-string v4, "GET"
                invoke-virtual {v4, v2}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
                move-result v4
                if-eqz v4, :drama_locale_done
                invoke-virtual {v1}, Lcom/bytedance/retrofit2/client/Request;->getUrl()Ljava/lang/String;
                move-result-object v1
                if-eqz v1, :drama_locale_done
                invoke-static {v1}, Landroid/net/Uri;->parse(Ljava/lang/String;)Landroid/net/Uri;
                move-result-object v1
                const-string v2, "drama_request_type"
                invoke-virtual {v1, v2}, Landroid/net/Uri;->getQueryParameter(Ljava/lang/String;)Ljava/lang/String;
                move-result-object v1
                if-eqz v1, :drama_locale_done
                invoke-virtual {v1}, Ljava/lang/String;->length()I
                move-result v4
                if-eqz v4, :drama_locale_done

                :drama_locale_override
                const-string v1, "app_language"
                invoke-virtual {v0, v1}, Ljava/util/LinkedHashMap;->containsKey(Ljava/lang/Object;)Z
                move-result v4
                if-eqz v4, :drama_locale_secondary
                const-string v2, "zh-Hant"
                invoke-virtual {v0, v1, v2}, Ljava/util/LinkedHashMap;->put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;

                :drama_locale_secondary
                const-string v1, "locale"
                invoke-virtual {v0, v1}, Ljava/util/LinkedHashMap;->containsKey(Ljava/lang/Object;)Z
                move-result v4
                if-eqz v4, :drama_locale_done
                const-string v2, "zh-Hant-TW"
                invoke-virtual {v0, v1, v2}, Ljava/util/LinkedHashMap;->put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;

                :drama_locale_done
                nop
            """.trimIndent(),
        )
    }
}

package app.revanced.patches.tiktok.minis

import app.revanced.patcher.firstMethod
import app.revanced.patcher.extensions.InstructionExtensions.addInstructions
import app.revanced.patcher.extensions.InstructionExtensions.replaceInstruction
import app.revanced.patcher.patch.PatchException
import app.revanced.patcher.patch.bytecodePatch
import app.revanced.com.android.tools.smali.dexlib2.mutable.MutableMethod
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction

private const val MINIS_SCREEN_PROTECTION = "LX/13S6;"
private const val WINDOW_ADD_FLAGS = "Landroid/view/Window;->addFlags(I)V"
private const val WINDOW_CLEAR_FLAGS = "Landroid/view/Window;->clearFlags(I)V"
private const val SERIES_SCREEN_PROTECTION = "LX/0841;->LJFF(Landroid/app/Activity;)V"
private const val SERIES_FRAGMENT =
    "Lcom/ss/android/ugc/aweme/series/innerfeed/fragment/SeriesInnerFeedDetailPageFragment;"
private const val SERIES_HOLDER =
    "Lcom/ss/android/ugc/aweme/series/commonfeed/holder/PaidContentVideoViewHolder;"

/**
 * Verified against the original TikTok 46.9.3 APK (version code 2024609030).
 *
 * classes31.dex: the Minis screen-protection helper has existing branches
 * for adding and clearing Android FLAG_SECURE. Select its normal unprotected
 * branch, keeping the helper's internal canRecordScreen state consistent.
 *
 * classes26.dex: the native series player applies the same window flag in
 * three specific methods. Clear the flag at those call sites instead, rather
 * than modifying the shared helper used by unrelated parts of TikTok.
 *
 * This changes only the identified app-level screenshot restrictions.
 * It does not modify video decoding, DRM, account security screens, direct
 * messages, Android settings, or any of the existing ad patches.
 */
@Suppress("unused")
val allowSeriesScreenshotsPatch = bytecodePatch(
    name = "Allow screenshots in Minis and series",
    description = "Allows screenshots in TikTok Minis and the native series player by removing their app-level secure-window restriction.",
    use = false,
) {
    compatibleWith("com.zhiliaoapp.musically"("46.9.3"))

    apply {
        val minis = firstMethod("makeScreenProtection, canRecordScreen:") {
            definingClass == MINIS_SCREEN_PROTECTION &&
                name == "LJFF" &&
                returnType == "V" &&
                parameterTypes.map { it.toString() } == listOf("Landroid/view/Window;", "Z")
        }
        val miniCode = minis.implementation
            ?: throw PatchException("Missing Minis screen-protection implementation")
        val miniInstructions = miniCode.instructions
        if (miniCode.registerCount != 5 ||
            miniInstructions.getOrNull(1)?.opcode != Opcode.IF_EQZ ||
            (miniInstructions[1] as? OneRegisterInstruction)?.registerA != 4 ||
            miniInstructions.count {
                (it as? ReferenceInstruction)?.reference?.toString() == WINDOW_ADD_FLAGS
            } != 1 ||
            miniInstructions.count {
                (it as? ReferenceInstruction)?.reference?.toString() == WINDOW_CLEAR_FLAGS
            } != 1) {
            throw PatchException("Unexpected Minis screen-protection control flow")
        }
        // v4 is the boolean parameter. False takes the original clearFlags
        // branch and updates canRecordScreen to true.
        minis.addInstructions(0, "const/4 v4, 0x0")

        fun allowSeriesCapture(
            method: MutableMethod,
            expectedRegisters: Int,
            activity: Int,
            scratch: Int,
        ) {
            val implementation = method.implementation
                ?: throw PatchException("Missing series screen-protection implementation")
            if (implementation.registerCount != expectedRegisters) {
                throw PatchException("Unexpected series screen-protection register layout")
            }
            val matches = implementation.instructions.withIndex().filter { (_, instruction) ->
                instruction.opcode == Opcode.INVOKE_STATIC &&
                    (instruction as? ReferenceInstruction)?.reference?.toString() ==
                        SERIES_SCREEN_PROTECTION
            }
            val match = matches.singleOrNull()
                ?: throw PatchException("Expected exactly one series screen-protection call")
            val invoke = match.value as? FiveRegisterInstruction
                ?: throw PatchException("Unexpected series screen-protection call format")
            if (invoke.registerCount != 1 || invoke.registerC != activity) {
                throw PatchException("Unexpected series activity register")
            }

            // The activity argument and scratch register are dead after the
            // original call in these exact methods (verified in classes26.dex).
            // Preserve all surrounding lifecycle code and clear only FLAG_SECURE.
            method.replaceInstruction(
                match.index,
                "invoke-virtual {v$activity}, Landroid/app/Activity;->getWindow()Landroid/view/Window;",
            )
            method.addInstructions(
                match.index + 1,
                """
                    move-result-object v$activity
                    if-eqz v$activity, :series_capture_done
                    const/16 v$scratch, 0x2000
                    invoke-virtual {v$activity, v$scratch}, Landroid/view/Window;->clearFlags(I)V
                    :series_capture_done
                    nop
                """.trimIndent(),
            )
        }

        val bind = firstMethod("paid_content_prevent_screen_recording", "disable screen capture, done") {
            definingClass == SERIES_HOLDER &&
                name == "LLLLLLLLLL" &&
                returnType == "V" &&
                parameterTypes.isEmpty()
        }
        allowSeriesCapture(bind, expectedRegisters = 7, activity = 5, scratch = 0)

        val resume = firstMethod("paid_content_prevent_screen_recording", "disable screen capture") {
            definingClass == SERIES_FRAGMENT &&
                name == "onResume" &&
                returnType == "V" &&
                parameterTypes.isEmpty()
        }
        allowSeriesCapture(resume, expectedRegisters = 7, activity = 0, scratch = 1)

        val visible = firstMethod("paid_content_prevent_screen_recording", "disable screen capture") {
            definingClass == SERIES_FRAGMENT &&
                name == "setUserVisibleHint" &&
                returnType == "V" &&
                parameterTypes.map { it.toString() } == listOf("Z")
        }
        allowSeriesCapture(visible, expectedRegisters = 15, activity = 0, scratch = 1)
    }
}

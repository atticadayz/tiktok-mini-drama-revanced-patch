package app.revanced.patches.tiktok.minis

import app.revanced.patcher.firstMethod
import app.revanced.patcher.extensions.InstructionExtensions.replaceInstruction
import app.revanced.patcher.patch.PatchException
import app.revanced.patcher.patch.bytecodePatch
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.TwoRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.WideLiteralInstruction

private const val BLOCK_AD_ASSEM =
    "Lcom/ss/android/ugc/aweme/minidrama/common/component/ad/MiniDramaBlockAdAssem;"
private const val BLOCK_DURATION = "LX/0tKi;->LJ:I"
private const val BLOCK_TIMER_CTOR =
    "LX/0tKh;-><init>(JLkotlin/jvm/functions/Function1;Lkotlin/jvm/functions/Function0;)V"

/**
 * Verified in classes26.dex of TikTok 46.9.3, version code 2024609030.
 * SHA-256: 56dc6309c1d485aaa0f1b04d097d57364371c7241567156a70ce1bf373ee34ed.
 *
 * This native drama-feed component is separate from the Mini rewarded-video
 * containers. It converts the blocking-ad duration in seconds to milliseconds,
 * creates a CountDownTimer, and unlocks scrolling through its normal observer
 * when the timer finishes.
 *
 * Replace only that calculated local duration with 100 ms. A positive duration
 * keeps Android's normal asynchronous countdown lifecycle (zero would invoke
 * onFinish synchronously inside start()). No forced exit, synthetic close,
 * global ad filter, or modification of the other rewarded-ad patch.
 */
@Suppress("unused")
val disableMiniDramaInterstitialAdsPatch = bytecodePatch(
    name = "Unlock Mini Drama bottom countdown",
    description = "Shortens the native Mini Drama swipe-blocking countdown to 100 ms, preserving normal scrolling and ad navigation.",
) {
    compatibleWith("com.zhiliaoapp.musically"("46.9.3"))

    apply {
        val method = firstMethod("[bindDramaBlockAdConfig] adId=") {
            definingClass == BLOCK_AD_ASSEM &&
                name == "LJLLI" &&
                returnType == "V" &&
                parameterTypes.size == 1 &&
                parameterTypes[0].toString() == "Lcom/ss/android/ugc/aweme/feed/model/Aweme;"
        }

        val instructions = method.implementation?.instructions
            ?: throw PatchException("Native Mini Drama blocking-ad bind method has no code")

        // Verified instruction sequence:
        // iget v0, v3, LX/0tKi;->LJ:I
        // int-to-long v1, v0
        // const-wide/16 v4, 1000
        // mul-long/2addr v1, v4
        // ... new callback instances ...
        // invoke-direct {v7, v1, v2, v5, v4}, LX/0tKh;-><init>(J... )V
        val matches = instructions.indices.filter { i ->
            if (i + 3 >= instructions.size) return@filter false
            val field = instructions[i]
            val conversion = instructions[i + 1]
            val scale = instructions[i + 2]
            val product = instructions[i + 3]
            field.opcode == Opcode.IGET &&
                (field as? ReferenceInstruction)?.reference?.toString() == BLOCK_DURATION &&
                conversion.opcode == Opcode.INT_TO_LONG &&
                scale.opcode == Opcode.CONST_WIDE_16 &&
                (scale as? WideLiteralInstruction)?.wideLiteral == 1000L &&
                product.opcode == Opcode.MUL_LONG_2ADDR &&
                (conversion as? TwoRegisterInstruction)?.registerB ==
                    (field as? TwoRegisterInstruction)?.registerA &&
                (product as? TwoRegisterInstruction)?.registerA ==
                    (conversion as? TwoRegisterInstruction)?.registerA &&
                (product as? TwoRegisterInstruction)?.registerB ==
                    (scale as? OneRegisterInstruction)?.registerA
        }

        if (matches.size != 1) {
            throw PatchException("Expected exactly one native Mini Drama countdown duration calculation, found ${matches.size}")
        }

        val productIndex = matches.single() + 3
        val destination = (instructions[productIndex] as TwoRegisterInstruction).registerA
        if (destination != 1 || instructions.drop(productIndex + 1).take(12).none {
                (it as? ReferenceInstruction)?.reference?.toString() == BLOCK_TIMER_CTOR
            }) {
            throw PatchException("Unexpected native Mini Drama countdown constructor or register")
        }

        method.replaceInstruction(productIndex, "const-wide/16 v$destination, 0x64")
    }
}

package app.revanced.patches.tiktok.minis

import app.revanced.patcher.firstMethod
import app.revanced.patcher.extensions.InstructionExtensions.addInstructions
import app.revanced.patcher.patch.PatchException
import app.revanced.patcher.patch.bytecodePatch
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction

/**
 * Verified against TikTok 46.9.3 (2024609030).
 * The native blocking-ad countdown posts the finished LiveData state.
 * Its dedicated observer enables swiping via LX/0tKo;->C3(false).
 *
 * Immediately after that normal unlock, use the drama panel's own
 * ViewPagerComponentAbility.Kp(currentIndex + 1), which delegates to
 * i03(index, true) and checks the adapter bounds.
 *
 * Require a live, visible ad and a matching current item ID before moving.
 * No synthetic touch events, ad-manager exit calls, or global feed hooks.
 * Optional and independently selectable so the verified 100 ms timer fix
 * remains usable by itself.
 */
@Suppress("unused")
val autoAdvanceMiniDramaBlockAdsPatch = bytecodePatch(
    name = "Auto-scroll past Mini Drama countdown ads",
    description = "Automatically advances one page after the native bottom countdown finishes, only while that same drama ad is current.",
    use = false,
) {
    compatibleWith("com.zhiliaoapp.musically"("46.9.3"))
    dependsOn(disableMiniDramaInterstitialAdsPatch)

    apply {
        val method = firstMethod {
            definingClass == "LY/AObserverS212S0100000_24_I1;" &&
                name == "onChanged\$7" &&
                returnType == "V" &&
                parameterTypes.map { it.toString() } == listOf(
                    "LY/AObserverS212S0100000_24_I1;",
                    "Ljava/lang/Object;",
                )
        }
        val implementation = method.implementation
            ?: throw PatchException("Missing native Mini Drama countdown observer")
        val instructions = implementation.instructions
        if (implementation.registerCount != 11) {
            throw PatchException("Unexpected Mini Drama observer register layout")
        }

        val matches = instructions.withIndex().filter { (_, instruction) ->
            instruction.opcode == Opcode.INVOKE_INTERFACE &&
                (instruction as? ReferenceInstruction)?.reference?.toString() ==
                    "LX/0tKo;->C3(Z)V"
        }
        if (matches.size != 1) {
            throw PatchException("Expected exactly one finished-state swipe unlock")
        }
        val match = matches.single()
        val invoke = match.value as? FiveRegisterInstruction
            ?: throw PatchException("Unexpected swipe unlock instruction")
        if (invoke.registerC != 0 || invoke.registerD != 2 ||
            instructions.getOrNull(match.index + 1)?.opcode != Opcode.RETURN_VOID) {
            throw PatchException("Unexpected Mini Drama finished-state branch")
        }

        // v4: MiniDramaBlockAdAssem; v8: its bound blocking-ad config;
        // v0: the delegate that has just unlocked scrolling.
        // All scratch registers below are dead at the following return-void.
        method.addInstructions(
            match.index + 1,
            """
                if-eqz v8, :auto_advance_done
                iget-object v1, v4, Lcom/ss/android/ugc/aweme/minidrama/common/component/ad/MiniDramaBlockAdAssem;->LLJL:Lcom/bytedance/tux/input/TuxTextView;
                if-eqz v1, :auto_advance_done
                invoke-virtual {v1}, Landroid/view/View;->isShown()Z
                move-result v3
                if-eqz v3, :auto_advance_done
                invoke-virtual {v1}, Landroid/view/View;->hasWindowFocus()Z
                move-result v3
                if-eqz v3, :auto_advance_done

                instance-of v1, v0, LX/0sgL;
                if-eqz v1, :auto_advance_done
                check-cast v0, LX/0sgL;
                iget-object v0, v0, LX/0sgL;->LIZ:Lcom/ss/android/ugc/aweme/series/innerfeed/panel/PaidContentVideoPanel;
                if-eqz v0, :auto_advance_done
                invoke-virtual {v0}, Lcom/ss/android/ugc/aweme/series/innerfeed/panel/PaidContentVideoPanel;->d2()Lcom/ss/android/ugc/feed/platform/panel/viewpager/IViewPagerComponentAbility;
                move-result-object v0
                if-eqz v0, :auto_advance_done

                invoke-interface {v0}, Lcom/ss/android/ugc/feed/platform/panel/viewpager/IViewPagerComponentAbility;->LLLZ()Lcom/ss/android/ugc/aweme/feed/model/Aweme;
                move-result-object v1
                if-eqz v1, :auto_advance_done
                iget-object v3, v8, LX/0tKi;->LIZ:Lcom/ss/android/ugc/aweme/feed/model/Aweme;
                if-eqz v3, :auto_advance_done

                invoke-static {v3}, LX/0shc;->LIZ(Lcom/ss/android/ugc/aweme/feed/model/Aweme;)Z
                move-result v5
                if-eqz v5, :auto_advance_done
                invoke-virtual {v1}, Lcom/ss/android/ugc/aweme/feed/model/Aweme;->getAid()Ljava/lang/String;
                move-result-object v1
                invoke-virtual {v3}, Lcom/ss/android/ugc/aweme/feed/model/Aweme;->getAid()Ljava/lang/String;
                move-result-object v3
                if-eqz v1, :auto_advance_done
                if-eqz v3, :auto_advance_done
                invoke-virtual {v3}, Ljava/lang/String;->isEmpty()Z
                move-result v5
                if-nez v5, :auto_advance_done
                invoke-virtual {v1, v3}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
                move-result v1
                if-eqz v1, :auto_advance_done

                invoke-interface {v0}, Lcom/ss/android/ugc/feed/platform/panel/viewpager/IViewPagerAbility;->LJIILLIIL()I
                move-result v1
                if-ltz v1, :auto_advance_done
                add-int/lit8 v1, v1, 0x1
                invoke-interface {v0, v1}, Lcom/ss/android/ugc/feed/platform/panel/viewpager/IViewPagerComponentAbility;->Kp(I)Z

                :auto_advance_done
                nop
            """.trimIndent(),
        )
    }
}

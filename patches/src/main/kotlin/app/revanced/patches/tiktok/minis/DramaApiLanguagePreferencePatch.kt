package app.revanced.patches.tiktok.minis

import app.revanced.patcher.firstMethod
import app.revanced.patcher.extensions.InstructionExtensions.addInstructions
import app.revanced.patcher.patch.PatchException
import app.revanced.patcher.patch.bytecodePatch
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.Opcodes
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.immutable.ImmutableClassDef
import com.android.tools.smali.dexlib2.writer.builder.DexBuilder
import com.android.tools.smali.smali.smaliFlexLexer
import com.android.tools.smali.smali.smaliParser
import com.android.tools.smali.smali.smaliTreeWalker
import org.antlr.runtime.CommonTokenStream
import org.antlr.runtime.TokenSource
import org.antlr.runtime.tree.CommonTreeNodeStream
import java.io.StringReader

private const val STATE = "Lapp/revanced/extension/tiktok/drama/LanguageState;"
private const val ACTION = "Lapp/revanced/extension/tiktok/drama/LanguageAction;"
private const val REQUEST = "Lcom/ss/android/ugc/aweme/series/seriesdetail/api/SeriesDetailApi\$GetPaidCollectionDetailApi\$InnerFeedRequest;"
private const val API = "Lcom/ss/android/ugc/aweme/series/seriesdetail/api/SeriesDetailApi\$GetPaidCollectionDetailApi;"
private const val AWEME = "Lcom/ss/android/ugc/aweme/feed/model/Aweme;"
private const val PAID = "Lcom/ss/android/ugc/aweme/feed/model/PaidContentInfo;"
private const val PANEL = "Lcom/ss/android/ugc/aweme/series/innerfeed/panel/PaidContentVideoPanel;"
private const val CATEGORY = "Lcom/ss/android/ugc/aweme/feed/model/SeriesCategory;"
private const val COLLECTION = "Lcom/ss/android/ugc/aweme/model/CollectionDetailModel;"
private const val BASE_PANEL = "Lcom/ss/android/ugc/aweme/feed/panel/BaseListFragmentPanel;"
private const val LONG_CLICK = "Landroid/view/View\$OnLongClickListener;"
private const val BUILDER = "Landroid/app/AlertDialog\$Builder;"
private const val LISTENER = "Landroid/content/DialogInterface\$OnClickListener;"
private const val EDITOR = "Landroid/content/SharedPreferences\$Editor;"
private const val CHINESE_HEADER = "zh-Hant-TW, zh-Hant;q=0.91, zh;q=0.81"
private const val ENGLISH_HEADER = "en-US, en;q=0.91"
private const val PREFS = "revanced_mini_drama_language_v1"

// Assemble complete classes rather than splicing branches and register
// mutations into a method used by all network requests. This preserves the
// helper methods' own labels, try/catch tables and register allocations.
private fun assembleDramaClass(source: String): ImmutableClassDef {
    val lexer = smaliFlexLexer(StringReader(source.trimIndent()), 23)
    val tokens = CommonTokenStream(lexer as TokenSource)
    val parser = smaliParser(tokens)
    val tree = parser.smali_file()
    if (lexer.numberOfSyntaxErrors != 0 || parser.numberOfSyntaxErrors != 0) {
        throw PatchException("Could not assemble mini-drama language helper")
    }
    val walker = smaliTreeWalker(CommonTreeNodeStream(tree.tree).apply { tokenStream = tokens })
    walker.setDexBuilder(DexBuilder(Opcodes.getDefault()))
    val definition = walker.smali_file()
    if (walker.numberOfSyntaxErrors != 0) {
        throw PatchException("Could not assemble mini-drama language helper methods")
    }
    return ImmutableClassDef.of(definition)
}

private fun stateSmali() = """
.class public final $STATE
.super Ljava/lang/Object;

.field private static volatile preferences:Landroid/content/SharedPreferences;
.field private static volatile armed:Z
.field public static volatile lastApplied:Ljava/lang/String;

# Local preferences only, per collection ID. No account/locale settings.
.method public static prefs(Landroid/content/Context;)Landroid/content/SharedPreferences;
    .locals 2
    sget-object v0, $STATE->preferences:Landroid/content/SharedPreferences;
    if-nez v0, :return
    if-nez p0, :context
    sget-object v0, LX/04UN;->LIZ:LX/04T2;
    if-eqz v0, :missing
    invoke-interface {v0}, LX/04T2;->getApplicationContext()Landroid/content/Context;
    move-result-object p0
    :context
    if-eqz p0, :missing
    const-string v0, "$PREFS"
    const/4 v1, 0x0
    invoke-virtual {p0, v0, v1}, Landroid/content/Context;->getSharedPreferences(Ljava/lang/String;I)Landroid/content/SharedPreferences;
    move-result-object v0
    sput-object v0, $STATE->preferences:Landroid/content/SharedPreferences;
    :return
    return-object v0
    :missing
    const/4 v0, 0x0
    return-object v0
.end method

# Return a copy only when the user explicitly chose a language for this ID.
.method private static attach(Ljava/util/List;Ljava/lang/String;)Ljava/util/List;
    .locals 4
    :try_start
    if-eqz p0, :unchanged
    if-eqz p1, :unchanged
    const/4 v0, 0x0
    invoke-static {v0}, $STATE->prefs(Landroid/content/Context;)Landroid/content/SharedPreferences;
    move-result-object v0
    if-eqz v0, :unchanged
    const-string v1, ""
    invoke-interface {v0, p1, v1}, Landroid/content/SharedPreferences;->getString(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;
    move-result-object v0
    const-string v1, "zh-Hant"
    invoke-virtual {v1, v0}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
    move-result v1
    if-eqz v1, :english
    const-string v0, "$CHINESE_HEADER"
    goto :add_header
    :english
    const-string v1, "en"
    invoke-virtual {v1, v0}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
    move-result v1
    if-eqz v1, :unchanged
    const-string v0, "$ENGLISH_HEADER"
    :add_header
    new-instance v1, Ljava/util/ArrayList;
    invoke-direct {v1, p0}, Ljava/util/ArrayList;-><init>(Ljava/util/Collection;)V
    new-instance v2, LX/05lr;
    const-string v3, "Accept-Language"
    invoke-direct {v2, v3, v0}, LX/05lr;-><init>(Ljava/lang/String;Ljava/lang/String;)V
    const/4 v0, 0x0
    invoke-virtual {v1, v0, v2}, Ljava/util/ArrayList;->add(ILjava/lang/Object;)V
    const/4 v0, 0x1
    sput-boolean v0, $STATE->armed:Z
    :try_end
    return-object v1
    :unchanged
    return-object p0
    .catch Ljava/lang/Throwable; {:try_start .. :try_end} :failed
    :failed
    move-exception v0
    return-object p0
.end method

.method public static headersGet(Ljava/util/List;Ljava/util/Map;)Ljava/util/List;
    .locals 2
    :try_start
    if-eqz p1, :unchanged
    const-string v0, "collection_id"
    invoke-interface {p1, v0}, Ljava/util/Map;->get(Ljava/lang/Object;)Ljava/lang/Object;
    move-result-object v0
    if-eqz v0, :unchanged
    invoke-virtual {v0}, Ljava/lang/Object;->toString()Ljava/lang/String;
    move-result-object v0
    invoke-static {p0, v0}, $STATE->attach(Ljava/util/List;Ljava/lang/String;)Ljava/util/List;
    move-result-object v1
    :try_end
    return-object v1
    :unchanged
    return-object p0
    .catch Ljava/lang/Throwable; {:try_start .. :try_end} :failed
    :failed
    move-exception v0
    return-object p0
.end method

.method public static headersPost(Ljava/util/List;$REQUEST)Ljava/util/List;
    .locals 2
    :try_start
    if-eqz p1, :unchanged
    iget-object v0, p1, $REQUEST->collectionId:Ljava/lang/Long;
    if-eqz v0, :unchanged
    invoke-virtual {v0}, Ljava/lang/Long;->toString()Ljava/lang/String;
    move-result-object v0
    invoke-static {p0, v0}, $STATE->attach(Ljava/util/List;Ljava/lang/String;)Ljava/util/List;
    move-result-object v1
    :try_end
    return-object v1
    :unchanged
    return-object p0
    .catch Ljava/lang/Throwable; {:try_start .. :try_end} :failed
    :failed
    move-exception v0
    return-object p0
.end method

# The stock common map overwrites Retrofit query parameters. The only
# requests we change are the v3 episode requests marked by attach() above.
# During startup and until a marked request is made, return immediately.
# No existing registers are clobbered by the call into this helper.
.method public static applyEpisodeLocale(Ljava/util/Map;LX/070Y;)V
    .locals 4
    sget-boolean v0, $STATE->armed:Z
    if-eqz v0, :done
    :try_start
    if-eqz p0, :done
    if-eqz p1, :done
    iget-object v0, p1, LX/070Y;->LIZJ:Lcom/bytedance/retrofit2/client/Request;
    if-eqz v0, :done
    invoke-virtual {v0}, Lcom/bytedance/retrofit2/client/Request;->getPath()Ljava/lang/String;
    move-result-object v1
    const-string v2, "/tiktok/v3/paid_content/collection/video"
    invoke-virtual {v2, v1}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
    move-result v2
    if-nez v2, :header
    const-string v2, "tiktok/v3/paid_content/collection/video"
    invoke-virtual {v2, v1}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
    move-result v2
    if-eqz v2, :done
    :header
    const-string v1, "Accept-Language"
    invoke-virtual {v0, v1}, Lcom/bytedance/retrofit2/client/Request;->getFirstHeader(Ljava/lang/String;)LX/05lr;
    move-result-object v0
    if-eqz v0, :done
    iget-object v0, v0, LX/05lr;->LIZIZ:Ljava/lang/String;
    const-string v1, "$CHINESE_HEADER"
    invoke-virtual {v1, v0}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
    move-result v1
    if-eqz v1, :english
    const-string v1, "zh-Hant"
    const-string v2, "zh-Hant-TW"
    goto :change
    :english
    const-string v1, "$ENGLISH_HEADER"
    invoke-virtual {v1, v0}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
    move-result v1
    if-eqz v1, :done
    const-string v1, "en"
    const-string v2, "en-US"
    :change
    const-string v3, "app_language"
    invoke-interface {p0, v3, v1}, Ljava/util/Map;->put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;
    const-string v3, "locale"
    invoke-interface {p0, v3, v2}, Ljava/util/Map;->put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;
    sput-object v1, $STATE->lastApplied:Ljava/lang/String;
    :try_end
    :done
    return-void
    .catch Ljava/lang/Throwable; {:try_start .. :try_end} :failed
    :failed
    move-exception v0
    return-void
.end method
"""

private fun actionSmali() = """
.class public final $ACTION
.super Ljava/lang/Object;
.implements $LONG_CLICK
.implements $LISTENER
.field private final panel:$PANEL
.field private id:Ljava/lang/String;

.method public constructor <init>($PANEL)V
    .locals 0
    invoke-direct {p0}, Ljava/lang/Object;-><init>()V
    iput-object p1, p0, $ACTION->panel:$PANEL
    return-void
.end method

.method private static miniDrama($AWEME)Z
    .locals 1
    if-eqz p0, :no
    invoke-virtual {p0}, $AWEME->getMPaidContentInfo()$PAID
    move-result-object v0
    if-eqz v0, :no
    invoke-virtual {v0}, $PAID->getPaidContentMiniDramaInfo()Lcom/ss/android/ugc/aweme/feed/model/PaidContentMiniDramaInfo;
    move-result-object v0
    if-eqz v0, :no
    const/4 v0, 0x1
    return v0
    :no
    const/4 v0, 0x0
    return v0
.end method

# The native panel uses MINI_DRAMA for the dedicated episode bar. Also
# accept the verified paid-content episode metadata when the category is
# not populated yet. No ordinary video view is touched.
.method private static isDramaPanel($PANEL)Z
    .locals 2
    if-eqz p0, :no
    sget-object v1, $CATEGORY->MINI_DRAMA:$CATEGORY
    iget-object v0, p0, $PANEL->k1:$CATEGORY
    if-eq v0, v1, :yes
    invoke-virtual {p0}, $PANEL->w1()$COLLECTION
    move-result-object v0
    if-eqz v0, :episode
    iget-object v0, v0, $COLLECTION->category:$CATEGORY
    if-eq v0, v1, :yes
    :episode
    invoke-virtual {p0}, $BASE_PANEL->LJII()$AWEME
    move-result-object v0
    invoke-static {v0}, $ACTION->miniDrama($AWEME)Z
    move-result v0
    return v0
    :yes
    const/4 v0, 0x1
    return v0
    :no
    const/4 v0, 0x0
    return v0
.end method

# Install the extra gesture on the exact same view used by the stock
# episode selector click listener. No normal tap listener is replaced.
.method public static bind(${PANEL}Landroid/view/View;)V
    .locals 1
    :try_start
    if-eqz p1, :done
    invoke-static {p0}, $ACTION->isDramaPanel($PANEL)Z
    move-result v0
    if-eqz v0, :done
    new-instance v0, $ACTION
    invoke-direct {v0, p0}, $ACTION-><init>($PANEL)V
    invoke-virtual {p1, v0}, Landroid/view/View;->setOnLongClickListener($LONG_CLICK)V
    :try_end
    :done
    return-void
    .catch Ljava/lang/Throwable; {:try_start .. :try_end} :failed
    :failed
    move-exception v0
    return-void
.end method

# When the modern episode bar updates, the real current drama item
# is available. This is a fallback if initial category information was
# not yet loaded when the native click listener was installed.
.method public static bindEpisode($PANEL$AWEME)V
    .locals 2
    :try_start
    if-eqz p0, :done
    invoke-static {p1}, $ACTION->miniDrama($AWEME)Z
    move-result v0
    if-eqz v0, :done
    iget-object v0, p0, $PANEL->N2:Landroid/view/View;
    if-eqz v0, :done
    new-instance v1, $ACTION
    invoke-direct {v1, p0}, $ACTION-><init>($PANEL)V
    invoke-virtual {v0, v1}, Landroid/view/View;->setOnLongClickListener($LONG_CLICK)V
    :try_end
    :done
    return-void
    .catch Ljava/lang/Throwable; {:try_start .. :try_end} :failed
    :failed
    move-exception v0
    return-void
.end method

# Resolve the collection ID when the user actually presses the bar, not
# from the share package or any previously displayed episode.
.method public onLongClick(Landroid/view/View;)Z
    .locals 5
    :try_start
    if-eqz p1, :no
    iget-object v0, p0, $ACTION->panel:$PANEL
    invoke-static {v0}, $ACTION->isDramaPanel($PANEL)Z
    move-result v1
    if-eqz v1, :no
    invoke-virtual {v0}, $PANEL->x1()Ljava/lang/Long;
    move-result-object v1
    if-eqz v1, :fallback
    invoke-virtual {v1}, Ljava/lang/Long;->longValue()J
    move-result-wide v1
    const-wide/16 v3, 0x0
    cmp-long v3, v1, v3
    if-gtz v3, :id
    :fallback
    invoke-virtual {v0}, $BASE_PANEL->LJII()$AWEME
    move-result-object v0
    if-eqz v0, :no
    invoke-virtual {v0}, $AWEME->getMPaidContentInfo()$PAID
    move-result-object v0
    if-eqz v0, :no
    invoke-virtual {v0}, $PAID->getPaidCollectionId()J
    move-result-wide v1
    const-wide/16 v3, 0x0
    cmp-long v3, v1, v3
    if-lez v3, :no
    :id
    invoke-static {v1, v2}, Ljava/lang/Long;->toString(J)Ljava/lang/String;
    move-result-object v0
    iput-object v0, p0, $ACTION->id:Ljava/lang/String;
    invoke-virtual {p1}, Landroid/view/View;->getContext()Landroid/content/Context;
    move-result-object v0
    invoke-direct {p0, v0}, $ACTION->showDialog(Landroid/content/Context;)Z
    move-result v0
    :try_end
    return v0
    :no
    const/4 v0, 0x0
    return v0
    .catch Ljava/lang/Throwable; {:try_start .. :try_end} :failed
    :failed
    move-exception v0
    const/4 v0, 0x0
    return v0
.end method

.method private showDialog(Landroid/content/Context;)Z
    .locals 5
    :try_start
    if-eqz p1, :done
    invoke-static {p1}, LX/03k6;->LIZ(Landroid/content/Context;)Landroid/app/Activity;
    move-result-object v0
    if-eqz v0, :done
    invoke-virtual {v0}, Landroid/app/Activity;->isFinishing()Z
    move-result v1
    if-nez v1, :done
    invoke-static {v0}, $STATE->prefs(Landroid/content/Context;)Landroid/content/SharedPreferences;
    move-result-object v1
    if-eqz v1, :done
    iget-object v2, p0, $ACTION->id:Ljava/lang/String;
    const-string v3, ""
    invoke-interface {v1, v2, v3}, Landroid/content/SharedPreferences;->getString(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;
    move-result-object v1
    const-string v2, "zh-Hant"
    invoke-virtual {v2, v1}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
    move-result v2
    if-eqz v2, :english
    const-string v1, "Chinese"
    goto :dialog
    :english
    const-string v2, "en"
    invoke-virtual {v2, v1}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
    move-result v2
    if-eqz v2, :default
    const-string v1, "English"
    goto :dialog
    :default
    const-string v1, "App default"
    :dialog
    new-instance v2, Ljava/lang/StringBuilder;
    invoke-direct {v2}, Ljava/lang/StringBuilder;-><init>()V
    const-string v3, "Audio request: "
    invoke-virtual {v2, v3}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    invoke-virtual {v2, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    const-string v3, "\nLast applied request (this session): "
    invoke-virtual {v2, v3}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    sget-object v3, $STATE->lastApplied:Ljava/lang/String;
    if-nez v3, :last_value
    const-string v3, "Not yet"
    :last_value
    invoke-virtual {v2, v3}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    const-string v3, "\n\nChoose a language for this drama. Applies to the next uncached episode request; reopen the drama if needed. TikTok may ignore the request.\n\nLarge subtitles: English/Off unavailable until a separate track or clean video is confirmed. Aa captions are unchanged."
    invoke-virtual {v2, v3}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    invoke-virtual {v2}, Ljava/lang/StringBuilder;->toString()Ljava/lang/String;
    move-result-object v2
    new-instance v1, $BUILDER
    invoke-direct {v1, v0}, $BUILDER-><init>(Landroid/content/Context;)V
    const-string v3, "Drama Languages"
    invoke-virtual {v1, v3}, $BUILDER->setTitle(Ljava/lang/CharSequence;)$BUILDER
    invoke-virtual {v1, v2}, $BUILDER->setMessage(Ljava/lang/CharSequence;)$BUILDER
    const-string v3, "Chinese"
    invoke-virtual {v1, v3, p0}, $BUILDER->setPositiveButton(Ljava/lang/CharSequence;$LISTENER)$BUILDER
    const-string v3, "English"
    invoke-virtual {v1, v3, p0}, $BUILDER->setNegativeButton(Ljava/lang/CharSequence;$LISTENER)$BUILDER
    const-string v3, "Cancel"
    const/4 v4, 0x0
    invoke-virtual {v1, v3, v4}, $BUILDER->setNeutralButton(Ljava/lang/CharSequence;$LISTENER)$BUILDER
    invoke-virtual {v1}, $BUILDER->show()Landroid/app/AlertDialog;
    const/4 v0, 0x1
    :try_end
    return v0
    :done
    const/4 v0, 0x0
    return v0
    .catch Ljava/lang/Throwable; {:try_start .. :try_end} :failed
    :failed
    move-exception v0
    const/4 v0, 0x0
    return v0
.end method

.method public onClick(Landroid/content/DialogInterface;I)V
    .locals 3
    :try_start
    const/4 v0, -0x1
    if-ne p2, v0, :english
    const-string v0, "zh-Hant"
    goto :save
    :english
    const/4 v0, -0x2
    if-ne p2, v0, :done
    const-string v0, "en"
    :save
    const/4 v1, 0x0
    invoke-static {v1}, $STATE->prefs(Landroid/content/Context;)Landroid/content/SharedPreferences;
    move-result-object v1
    if-eqz v1, :done
    invoke-interface {v1}, Landroid/content/SharedPreferences;->edit()$EDITOR
    move-result-object v1
    iget-object v2, p0, $ACTION->id:Ljava/lang/String;
    invoke-interface {v1, v2, v0}, $EDITOR->putString(Ljava/lang/String;Ljava/lang/String;)$EDITOR
    move-result-object v1
    invoke-interface {v1}, $EDITOR->apply()V
    :try_end
    :done
    return-void
    .catch Ljava/lang/Throwable; {:try_start .. :try_end} :failed
    :failed
    move-exception v0
    return-void
.end method

"""

/**
 * TikTok 46.9.3, build 2024609030 only. The native episode-bar and episode request
 * bindings are verified against the original APK. A server rendition is
 * not guaranteed. Large subtitle removal needs a clean rendition.
 */
@Suppress("unused")
val dramaApiLanguagePreferencePatch = bytecodePatch(
    name = "Drama Languages (experimental)",
    description = "Long-press the native Episode button to open Drama Languages. Saves Chinese/English audio requests per drama and applies them to new episode loads. TikTok may ignore the preference; separate large subtitle switching is not yet available. Default off; Aa and app language unchanged.",
    use = false,
) {
    compatibleWith("com.zhiliaoapp.musically"("46.9.3"))

    apply {
        // Both native mini-drama episode-bar layouts assign their click
        // listener with F7. Hook directly after that precise call, passing
        // the same view and the actual drama panel.
        val barHooks = listOf(Triple("Q2", 10, 2), Triple("UD1", 11, 3)).map { (methodName, regs, view) ->
            val method = firstMethod {
                definingClass == PANEL && name == methodName &&
                    parameterTypes.isEmpty() && returnType == "V"
            }
            val impl = method.implementation ?: throw PatchException("Missing drama episode bar $methodName")
            if (impl.registerCount != regs) throw PatchException("Unexpected episode bar registers $methodName")
            val index = impl.instructions.withIndex().singleOrNull { (_, insn) ->
                insn.opcode == Opcode.INVOKE_STATIC &&
                    (insn as? ReferenceInstruction)?.reference?.toString() ==
                    "LX/00m8;->F7(Landroid/view/View\$OnClickListener;Landroid/view/View;)V"
            }?.index ?: throw PatchException("Missing unique episode click binding $methodName")
            val call = impl.instructions[index] as? FiveRegisterInstruction
                ?: throw PatchException("Unexpected episode click binding")
            if (call.registerCount != 2 || call.registerC != 1 || call.registerD != view) {
                throw PatchException("Unexpected episode click arguments $methodName")
            }
            Triple(method, index + 1, view)
        }
        val refresh = firstMethod {
            definingClass == PANEL && name == "j3" && returnType == "V" &&
                parameterTypes.map { it.toString() } == listOf(AWEME)
        }
        val refreshImpl = refresh.implementation ?: throw PatchException("Missing drama episode label refresh")
        val refreshRefs = refreshImpl.instructions.mapNotNull { (it as? ReferenceInstruction)?.reference?.toString() }
        if (refreshImpl.registerCount != 9 ||
            "$PANEL->L2:Lcom/bytedance/tux/input/TuxTextView;" !in refreshRefs ||
            "Lcom/ss/android/ugc/aweme/feed/model/PaidContentMiniDramaInfo;->getEpisodeNumInList()Ljava/lang/Integer;" !in refreshRefs
        ) throw PatchException("Unexpected native episode refresh")

        val episode = firstMethod("check_preload") {
            definingClass == "LX/0slw;" && name == "invoke" &&
                parameterTypes.isEmpty() && returnType == "Ljava/lang/Object;"
        }
        val episodeImpl = episode.implementation ?: throw PatchException("Missing native episode requester")
        if (episodeImpl.registerCount != 39) throw PatchException("Unexpected episode request register layout")
        data class Call(val index: Int, val smali: String)
        val calls = listOf(
            Triple("getPaidCollectionVideoListV3", 3,
                "invoke-static {v0, v3}, $STATE->headersGet(Ljava/util/List;Ljava/util/Map;)Ljava/util/List;"),
            Triple("postPaidCollectionVideoListV3", 2,
                "invoke-static {v0, v2}, $STATE->headersPost(Ljava/util/List;$REQUEST)Ljava/util/List;"),
        ).map { (name, requestRegister, smali) ->
            val ix = episodeImpl.instructions.withIndex().singleOrNull { (_, insn) ->
                insn.opcode == Opcode.INVOKE_INTERFACE &&
                    (insn as? ReferenceInstruction)?.reference?.toString()?.startsWith("$API->$name(") == true
            }?.index ?: throw PatchException("Missing unique episode call $name")
            val call = episodeImpl.instructions[ix] as? FiveRegisterInstruction
                ?: throw PatchException("Unexpected episode call encoding")
            if (call.registerCount != 4 || call.registerC != 6 || call.registerD != requestRegister ||
                call.registerE != 0 || call.registerF != 1 || episodeImpl.instructions[ix - 1].opcode != Opcode.MOVE_RESULT_OBJECT
            ) throw PatchException("Unexpected episode argument layout for $name")
            Call(ix, "$smali\nmove-result-object v0")
        }

        val common = firstMethod("aweme_request_hpack_optimization_v2") {
            definingClass == "Lcom/ss/android/ugc/aweme/net/partner/CommonParamsTTNetHandler;" &&
                name == "LJFF" && returnType == "V" &&
                parameterTypes.map { it.toString() } == listOf("LX/070Y;", "LX/071q;")
        }
        val commonImpl = common.implementation ?: throw PatchException("Missing common parameter map")
        if (commonImpl.registerCount != 9) throw PatchException("Unexpected TTNet register layout")
        val mapIndex = commonImpl.instructions.withIndex().singleOrNull { (_, insn) ->
            insn.opcode == Opcode.INVOKE_STATIC &&
                (insn as? ReferenceInstruction)?.reference?.toString() == "LX/03JI;->LIZJ(Ljava/util/Map;Z)V"
        }?.index ?: throw PatchException("Missing common map builder")
        val mapBuilder = commonImpl.instructions[mapIndex] as? FiveRegisterInstruction
            ?: throw PatchException("Unexpected common parameter map builder")
        if (mapBuilder.registerCount != 2 || mapBuilder.registerC != 0 || mapBuilder.registerD != 5 ||
            (commonImpl.instructions[mapIndex + 1] as? ReferenceInstruction)?.reference?.toString() !=
            "Ljava/util/LinkedHashMap;->entrySet()Ljava/util/Set;"
        ) throw PatchException("Unexpected common map flow")

        // Assemble both complete classes before injecting any instructions.
        val state = assembleDramaClass(stateSmali())
        val action = assembleDramaClass(actionSmali())
        val actionMethods = action.methods.map { it.name + "(" + it.parameterTypes.joinToString("") + ")" + it.returnType }.toSet()
        if (classDefs.any { it.type == STATE || it.type == ACTION } ||
            "onLongClick(Landroid/view/View;)Z" !in actionMethods ||
            "onClick(Landroid/content/DialogInterface;I)V" !in actionMethods
        ) throw PatchException("Unexpected mini-drama helper contract")
        classDefs.add(state)
        classDefs.add(action)

        // Branch-free calls. The existing click listener and playback
        // behavior stay intact; only recognized drama episode bars get
        // the additional long-press gesture.
        barHooks.forEach { (method, index, view) ->
            method.addInstructions(index, "invoke-static {p0, v$view}, $ACTION->bind(${PANEL}Landroid/view/View;)V")
        }
        refresh.addInstructions(0, "invoke-static {p0, p1}, $ACTION->bindEpisode($PANEL$AWEME)V")
        calls.sortedByDescending { it.index }.forEach { (ix, smali) -> episode.addInstructions(ix, smali) }
        common.addInstructions(mapIndex + 1,
            "invoke-static {v0, p1}, $STATE->applyEpisodeLocale(Ljava/util/Map;LX/070Y;)V")
    }
}

// CI preflight: actually assemble and serialize the injected classes; the
// patch bundle's normal Kotlin compilation does not exercise this code.
fun main() {
    val state = assembleDramaClass(stateSmali())
    val action = assembleDramaClass(actionSmali())
    val dex = com.android.tools.smali.dexlib2.writer.pool.DexPool(Opcodes.getDefault())
    dex.internClass(state)
    dex.internClass(action)
    val data = com.android.tools.smali.dexlib2.writer.io.MemoryDataStore()
    dex.writeTo(data)
    check(data.size > 0) { "Empty mini-drama helper DEX" }
    println("Mini-drama helper DEX verified: ${data.size} bytes")
}

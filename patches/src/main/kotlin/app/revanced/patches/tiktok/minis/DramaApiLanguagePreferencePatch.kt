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
private const val PACKAGE = "Lcom/ss/android/ugc/aweme/share/base/model/BaseSharePackage;"
private const val AWEME_PACKAGE = "Lcom/ss/android/ugc/aweme/share/improve/pkg/AwemeSharePackage;"
private const val AWEME = "Lcom/ss/android/ugc/aweme/feed/model/Aweme;"
private const val PAID = "Lcom/ss/android/ugc/aweme/feed/model/PaidContentInfo;"
private const val MENU = "LX/0HKW;"
private const val MENU_ACTION = "LX/0HHW;"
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
.implements $MENU_ACTION
.implements $LISTENER
.field private final id:Ljava/lang/String;

.method public constructor <init>(Ljava/lang/String;)V
    .locals 0
    invoke-direct {p0}, Ljava/lang/Object;-><init>()V
    iput-object p1, p0, $ACTION->id:Ljava/lang/String;
    return-void
.end method

# This is the same action-list config used by Playback speed and Captions.
# Abort unless the share package is a confirmed mini-drama episode and the
# list contains its native playback-speed/caption actions.
.method public static addToMenu($MENU)V
    .locals 9
    :try_start
    if-eqz p0, :done
    iget-object v0, p0, $MENU->LJIJJ:$PACKAGE
    instance-of v1, v0, $AWEME_PACKAGE
    if-eqz v1, :done
    check-cast v0, $AWEME_PACKAGE
    invoke-virtual {v0}, $AWEME_PACKAGE->LJJ()$AWEME
    move-result-object v0
    if-eqz v0, :done
    invoke-virtual {v0}, $AWEME->getMPaidContentInfo()$PAID
    move-result-object v0
    if-eqz v0, :done
    invoke-virtual {v0}, $PAID->getPaidContentMiniDramaInfo()Lcom/ss/android/ugc/aweme/feed/model/PaidContentMiniDramaInfo;
    move-result-object v1
    if-eqz v1, :done
    invoke-virtual {v0}, $PAID->getPaidCollectionId()J
    move-result-wide v2
    const-wide/16 v4, 0x0
    cmp-long v1, v2, v4
    if-lez v1, :done
    invoke-static {v2, v3}, Ljava/lang/Long;->toString(J)Ljava/lang/String;
    move-result-object v0
    iget-object v1, p0, $MENU->LJFF:Ljava/util/List;
    if-eqz v1, :done
    const/4 v2, -0x1
    const/4 v3, 0x0
    invoke-interface {v1}, Ljava/util/List;->size()I
    move-result v4
    :loop
    if-ge v3, v4, :append
    invoke-interface {v1, v3}, Ljava/util/List;->get(I)Ljava/lang/Object;
    move-result-object v5
    instance-of v6, v5, $MENU_ACTION
    if-eqz v6, :next
    check-cast v5, $MENU_ACTION
    invoke-interface {v5}, $MENU_ACTION->key()Ljava/lang/String;
    move-result-object v5
    const-string v6, "revanced_drama_languages"
    invoke-virtual {v6, v5}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
    move-result v6
    if-nez v6, :done
    const-string v6, "playback_speed"
    invoke-virtual {v6, v5}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
    move-result v6
    if-eqz v6, :captions
    add-int/lit8 v2, v3, 0x1
    goto :next
    :captions
    if-gez v2, :next
    const-string v6, "captions"
    invoke-virtual {v6, v5}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
    move-result v6
    if-eqz v6, :next
    move v2, v3
    :next
    add-int/lit8 v3, v3, 0x1
    goto :loop
    :append
    if-ltz v2, :done
    new-instance v5, Ljava/util/ArrayList;
    invoke-direct {v5, v1}, Ljava/util/ArrayList;-><init>(Ljava/util/Collection;)V
    new-instance v6, $ACTION
    invoke-direct {v6, v0}, $ACTION-><init>(Ljava/lang/String;)V
    invoke-virtual {v5, v2, v6}, Ljava/util/ArrayList;->add(ILjava/lang/Object;)V
    iput-object v5, p0, $MENU->LJFF:Ljava/util/List;
    :try_end
    :done
    return-void
    .catch Ljava/lang/Throwable; {:try_start .. :try_end} :failed
    :failed
    move-exception v0
    return-void
.end method

.method public LJIILL(Landroid/content/Context;$PACKAGE)V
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
    :try_end
    :done
    return-void
    .catch Ljava/lang/Throwable; {:try_start .. :try_end} :failed
    :failed
    move-exception v0
    return-void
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

# Native action defaults mirror the stock Playback speed action, with
# a distinct label, key and language/globe icon from this APK's raw resources.
.method public LJIIL()Ljava/lang/String;
    .locals 1
    const-string v0, "Drama Languages"
    return-object v0
.end method
.method public key()Ljava/lang/String;
    .locals 1
    const-string v0, "revanced_drama_languages"
    return-object v0
.end method
.method public LJJIJL()Ljava/lang/String;
    .locals 1
    const-string v0, ""
    return-object v0
.end method
.method public LJII()I
    .locals 1
    const v0, 0x7f010834
    return v0
.end method
.method public LJIIIIZZ()I
    .locals 1
    const v0, 0x7f010835
    return v0
.end method
.method public LIZLLL()F
    .locals 1
    const/high16 v0, -0x40800000
    return v0
.end method
.method public LJIIJ()LX/0tsN;
    .locals 1
    sget-object v0, LX/0tsN;->ShareButton:LX/0tsN;
    return-object v0
.end method
.method public LJJJLIIL()LX/0uFp;
    .locals 1
    sget-object v0, LX/0uFp;->NORMAL:LX/0uFp;
    return-object v0
.end method
.method public LJIJI(Landroid/widget/TextView;)V
    .locals 1
    const-string v0, "Drama Languages"
    invoke-virtual {p1, v0}, Landroid/widget/TextView;->setText(Ljava/lang/CharSequence;)V
    return-void
.end method
.method public LJJJJL(Landroid/view/View;$PACKAGE)V
    .locals 0
    invoke-static {p0, p1, p2}, LX/0HTO;->LIZ(${MENU_ACTION}Landroid/view/View;$PACKAGE)V
    return-void
.end method
.method public LJJL(Landroid/view/View;$PACKAGE)V
    .locals 0
    invoke-static {p0, p1, p2}, LX/0HTO;->LIZIZ(${MENU_ACTION}Landroid/view/View;$PACKAGE)V
    return-void
.end method
.method public LJJLIIIIJ(Landroid/content/Context;$PACKAGE)V
    .locals 0
    invoke-static {p1, p2, p0}, LX/0HTO;->LIZLLL(Landroid/content/Context;$PACKAGE$MENU_ACTION)V
    return-void
.end method
.method public LJJLIIIJJI(LX/0HFz;)I
    .locals 1
    invoke-static {p1}, LX/0HTO;->LIZJ(LX/0HFz;)I
    move-result v0
    return v0
.end method
.method public LJJLIIIJILLIZJL()I
    .locals 1
    const v0, 0x7f11530b
    return v0
.end method
.method public LJJJJJL()I
    .locals 1
    const/16 v0, 0x64
    return v0
.end method
.method public LJIIIZ()Z
    .locals 1
    const/4 v0, 0x0
    return v0
.end method
.method public LJJJJJ()Z
    .locals 1
    const/4 v0, 0x0
    return v0
.end method
.method public LJJJJZI()Z
    .locals 1
    const/4 v0, 0x0
    return v0
.end method
.method public LJJLIIIJJIZ()Z
    .locals 1
    const/4 v0, 0x0
    return v0
.end method
.method public LJIILIIL()I
    .locals 1
    const/4 v0, 0x0
    return v0
.end method
.method public LJIJJ()I
    .locals 1
    const/4 v0, 0x0
    return v0
.end method
.method public enable()Z
    .locals 1
    const/4 v0, 0x1
    return v0
.end method
.method public LJJIJIL()Z
    .locals 1
    const/4 v0, 0x1
    return v0
.end method
.method public LJIILLIIL()Ljava/lang/Integer;
    .locals 1
    const/4 v0, 0x0
    return-object v0
.end method
.method public LJJIJIIJI()Ljava/lang/Integer;
    .locals 1
    const/4 v0, 0x0
    return-object v0
.end method
.method public LJJJI()Ljava/lang/Integer;
    .locals 1
    const/4 v0, 0x0
    return-object v0
.end method
.method public LJI()V
    .locals 0
    return-void
.end method
.method public LJJIIZ(Landroid/view/View;$PACKAGE)V
    .locals 0
    return-void
.end method
.method public LJJIIZI(Landroid/widget/ImageView;Landroid/view/View;I)V
    .locals 0
    return-void
.end method
.method public LJJIJLIJ(Landroid/content/Context;$PACKAGE)V
    .locals 0
    return-void
.end method
.method public LJJIL($PACKAGE)V
    .locals 0
    return-void
.end method
.method public LJJJ(LX/0HLI;)V
    .locals 0
    return-void
.end method
"""

/**
 * TikTok 46.9.3, build 2024609030 only. The menu and episode request
 * bindings are verified against the original APK. A server rendition is
 * not guaranteed. Large subtitle removal needs a clean rendition.
 */
@Suppress("unused")
val dramaApiLanguagePreferencePatch = bytecodePatch(
    name = "Drama Languages (experimental)",
    description = "Adds Drama Languages to native mini-drama playback menus. Saves Chinese/English audio requests per drama and applies them to new episode loads. TikTok may ignore the preference; separate large subtitle switching is not yet available. Default off; Aa and app language unchanged.",
    use = false,
) {
    compatibleWith("com.zhiliaoapp.musically"("46.9.3"))

    apply {
        val constructor = firstMethod {
            definingClass == MENU && name == "<init>" &&
                parameterTypes.map { it.toString() } == listOf("LX/0HFy;")
        }
        val menuImpl = constructor.implementation ?: throw PatchException("Missing native share action config")
        val menuRefs = menuImpl.instructions.mapNotNull { (it as? ReferenceInstruction)?.reference?.toString() }
        if (menuImpl.registerCount != 11 || "$MENU->LJFF:Ljava/util/List;" !in menuRefs ||
            "$MENU->LJIJJ:$PACKAGE" !in menuRefs
        ) throw PatchException("Unexpected native share action config")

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

        // Validate both generated classes before changing anything. Check the
        // menu interface contract to catch version drift at patch time.
        val state = assembleDramaClass(stateSmali())
        val action = assembleDramaClass(actionSmali())
        val contract = classDefs.firstOrNull { it.type == MENU_ACTION }
            ?: throw PatchException("Missing native action interface")
        fun signature(method: com.android.tools.smali.dexlib2.iface.Method) =
            method.name + "(" + method.parameterTypes.joinToString("") + ")" + method.returnType
        val methods = action.methods.map(::signature).toSet()
        if (!contract.methods.filter { it.name != "<clinit>" }.all { signature(it) in methods } ||
            classDefs.any { it.type == STATE || it.type == ACTION }
        ) throw PatchException("Unexpected mini-drama helper contract")
        classDefs.add(state)
        classDefs.add(action)

        // Each original hook is a tiny, branch-free call. No original
        // register count or branch target is changed. The helper methods
        // themselves carry their own exception handlers.
        val returns = menuImpl.instructions.withIndex().filter { it.value.opcode == Opcode.RETURN_VOID }.map { it.index }
        if (returns.isEmpty()) throw PatchException("Missing action config return")
        returns.asReversed().forEach { ix ->
            constructor.addInstructions(ix, "invoke-static/range {p0 .. p0}, $ACTION->addToMenu($MENU)V")
        }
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

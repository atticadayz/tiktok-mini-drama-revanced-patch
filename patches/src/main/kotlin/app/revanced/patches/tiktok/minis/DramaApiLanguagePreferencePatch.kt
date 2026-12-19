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
private const val PROBE = "Lapp/revanced/extension/tiktok/drama/PlaybackProbe;"
private const val SDK_VERSION = "Landroid/os/Build\$VERSION;"
private const val FRAME = "Lapp/revanced/extension/tiktok/drama/VideoSurfaceProbe;"
private const val PIXEL_LISTENER = "Landroid/view/PixelCopy\$OnPixelCopyFinishedListener;"
private const val WINDOW_PARAMS = "Landroid/view/WindowManager\$LayoutParams;"
private const val BITMAP_CONFIG = "Landroid/graphics/Bitmap\$Config;"
private const val SCALE_TYPE = "Landroid/widget/ImageView\$ScaleType;"
private const val SIM = "Lcom/ss/android/ugc/playerkit/simapicommon/model/SimVideoUrlModel;"
private const val ITEM = "Lcom/ss/android/ugc/aweme/feed/model/CaptionItemModel;"
private const val VIDEOURL = "Lcom/ss/android/ugc/aweme/feed/model/VideoUrlModel;"
private const val URLMODEL = "Lcom/ss/android/ugc/aweme/base/model/UrlModel;"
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
// Distinct, valid Accept-Language values mark the two explicit split tests.
private const val MIX_A_HEADER = "en-US, en;q=0.92"
private const val MIX_B_HEADER = "zh-Hant-TW, zh-Hant;q=0.92, zh;q=0.82"
private const val VIDEO = "Lcom/ss/android/ugc/aweme/feed/model/Video;"
private const val AUDIO = "Lcom/ss/android/ugc/aweme/feed/model/Audio;"
private const val CAPTION = "Lcom/ss/android/ugc/aweme/feed/model/CaptionModel;"
private const val CAPLANG = "Lcom/ss/android/ugc/aweme/feed/model/CaptionLanguage;"
private const val MINI = "Lcom/ss/android/ugc/aweme/feed/model/PaidContentMiniDramaInfo;"
private const val TRANSLATED = "Lcom/ss/android/ugc/aweme/feed/model/video/TranslatedVideo;"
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
    if-eqz v1, :mix_a
    const-string v0, "$ENGLISH_HEADER"
    goto :add_header
    :mix_a
    const-string v1, "mixed-a"
    invoke-virtual {v1, v0}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
    move-result v1
    if-eqz v1, :mix_b
    const-string v0, "$MIX_A_HEADER"
    goto :add_header
    :mix_b
    const-string v1, "mixed-b"
    invoke-virtual {v1, v0}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
    move-result v1
    if-eqz v1, :unchanged
    const-string v0, "$MIX_B_HEADER"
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
    move-object v0, v1
    goto :change
    :english
    const-string v1, "$ENGLISH_HEADER"
    invoke-virtual {v1, v0}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
    move-result v1
    if-eqz v1, :mix_a
    const-string v1, "en"
    const-string v2, "en-US"
    move-object v0, v1
    goto :change
    :mix_a
    const-string v1, "$MIX_A_HEADER"
    invoke-virtual {v1, v0}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
    move-result v1
    if-eqz v1, :mix_b
    const-string v0, "Test A"
    const-string v1, "zh-Hant"
    const-string v2, "en-US"
    goto :change
    :mix_b
    const-string v1, "$MIX_B_HEADER"
    invoke-virtual {v1, v0}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
    move-result v1
    if-eqz v1, :done
    const-string v0, "Test B"
    const-string v1, "en"
    const-string v2, "zh-Hant-TW"
    :change
    const-string v3, "app_language"
    invoke-interface {p0, v3, v1}, Ljava/util/Map;->put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;
    const-string v3, "locale"
    invoke-interface {p0, v3, v2}, Ljava/util/Map;->put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;
    sput-object v0, $STATE->lastApplied:Ljava/lang/String;
    :try_end
    :done
    return-void
    .catch Ljava/lang/Throwable; {:try_start .. :try_end} :failed
    :failed
    move-exception v0
    return-void
.end method
"""


private fun probeSmali() = """
.class public final $PROBE
.super Ljava/lang/Object;
.field private static final events:Ljava/util/concurrent/ConcurrentLinkedQueue;
.field private static volatile last:Ljava/lang/String;

.method static constructor <clinit>()V
    .locals 1
    new-instance v0, Ljava/util/concurrent/ConcurrentLinkedQueue;
    invoke-direct {v0}, Ljava/util/concurrent/ConcurrentLinkedQueue;-><init>()V
    sput-object v0, $PROBE->events:Ljava/util/concurrent/ConcurrentLinkedQueue;
    return-void
.end method

# Compare asset identifiers without exposing URLs, IDs, headers or tokens.
.method private static fingerprint(Ljava/lang/String;)Ljava/lang/String;
    .locals 1
    if-eqz p0, :missing
    invoke-virtual {p0}, Ljava/lang/String;->length()I
    move-result v0
    if-eqz v0, :missing
    invoke-virtual {p0}, Ljava/lang/String;->hashCode()I
    move-result v0
    invoke-static {v0}, Ljava/lang/Integer;->toHexString(I)Ljava/lang/String;
    move-result-object v0
    return-object v0
    :missing
    const-string v0, "-"
    return-object v0
.end method

.method private static mini($AWEME)$MINI
    .locals 1
    if-eqz p0, :missing
    invoke-virtual {p0}, $AWEME->getMPaidContentInfo()$PAID
    move-result-object v0
    if-eqz v0, :missing
    invoke-virtual {v0}, $PAID->getPaidContentMiniDramaInfo()$MINI
    move-result-object v0
    return-object v0
    :missing
    const/4 v0, 0x0
    return-object v0
.end method

.method private static count(Ljava/util/List;)I
    .locals 1
    if-eqz p0, :missing
    invoke-interface {p0}, Ljava/util/List;->size()I
    move-result v0
    return v0
    :missing
    const/4 v0, 0x0
    return v0
.end method

.method private static mapCount(Ljava/util/Map;)I
    .locals 1
    if-eqz p0, :missing
    invoke-interface {p0}, Ljava/util/Map;->size()I
    move-result v0
    return v0
    :missing
    const/4 v0, 0x0
    return v0
.end method

# Strictly local, bounded, concurrent history. Repeated identical events
# are omitted. Never persist or transmit the history.
.method private static record(Ljava/lang/String;)V
    .locals 6
    if-eqz p0, :done
    sget-object v0, $PROBE->last:Ljava/lang/String;
    invoke-virtual {p0, v0}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
    move-result v0
    if-nez v0, :done
    sput-object p0, $PROBE->last:Ljava/lang/String;
    sget-object v0, $PROBE->events:Ljava/util/concurrent/ConcurrentLinkedQueue;
    new-instance v1, Ljava/lang/StringBuilder;
    invoke-direct {v1}, Ljava/lang/StringBuilder;-><init>()V
    invoke-static {}, Landroid/os/SystemClock;->elapsedRealtime()J
    move-result-wide v2
    const-wide/16 v4, 0x3e8
    div-long/2addr v2, v4
    invoke-virtual {v1, v2, v3}, Ljava/lang/StringBuilder;->append(J)Ljava/lang/StringBuilder;
    const-string v2, "s "
    invoke-virtual {v1, v2}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    invoke-virtual {v1, p0}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    invoke-virtual {v1}, Ljava/lang/StringBuilder;->toString()Ljava/lang/String;
    move-result-object v1
    invoke-virtual {v0, v1}, Ljava/util/concurrent/ConcurrentLinkedQueue;->offer(Ljava/lang/Object;)Z
    :trim
    invoke-virtual {v0}, Ljava/util/concurrent/ConcurrentLinkedQueue;->size()I
    move-result v1
    const/16 v2, 0x10
    if-le v1, v2, :done
    invoke-virtual {v0}, Ljava/util/concurrent/ConcurrentLinkedQueue;->poll()Ljava/lang/Object;
    goto :trim
    :done
    return-void
.end method

.method private static episodeKey($AWEME$MINI)Ljava/lang/String;
    .locals 2
    new-instance v0, Ljava/lang/StringBuilder;
    invoke-direct {v0}, Ljava/lang/StringBuilder;-><init>()V
    const-string v1, "ep="
    invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    invoke-virtual {p1}, $MINI->getEpisodeNumInList()Ljava/lang/Integer;
    move-result-object v1
    invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/Object;)Ljava/lang/StringBuilder;
    const-string v1, " aid="
    invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    invoke-virtual {p0}, $AWEME->getAid()Ljava/lang/String;
    move-result-object v1
    invoke-static {v1}, $PROBE->fingerprint(Ljava/lang/String;)Ljava/lang/String;
    move-result-object v1
    invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    invoke-virtual {v0}, Ljava/lang/StringBuilder;->toString()Ljava/lang/String;
    move-result-object v0
    return-object v0
.end method

.method private static videoKey($VIDEO)Ljava/lang/String;
    .locals 3
    if-eqz p0, :missing
    new-instance v0, Ljava/lang/StringBuilder;
    invoke-direct {v0}, Ljava/lang/StringBuilder;-><init>()V
    const-string v1, "vid="
    invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    invoke-virtual {p0}, $VIDEO->getVideoId()Ljava/lang/String;
    move-result-object v1
    invoke-static {v1}, $PROBE->fingerprint(Ljava/lang/String;)Ljava/lang/String;
    move-result-object v1
    invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    const-string v1, " uri="
    invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    invoke-virtual {p0}, $VIDEO->getPlayAddr()$VIDEOURL
    move-result-object v1
    if-eqz v1, :no_uri
    invoke-virtual {v1}, $URLMODEL->getUri()Ljava/lang/String;
    move-result-object v1
    goto :uri
    :no_uri
    const/4 v1, 0x0
    :uri
    invoke-static {v1}, $PROBE->fingerprint(Ljava/lang/String;)Ljava/lang/String;
    move-result-object v1
    invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    invoke-virtual {v0}, Ljava/lang/StringBuilder;->toString()Ljava/lang/String;
    move-result-object v0
    return-object v0
    :missing
    const-string v0, "none"
    return-object v0
.end method

.method public static recordEpisode($AWEME)V
    .locals 3
    :try_start
    invoke-static {p0}, $PROBE->mini($AWEME)$MINI
    move-result-object v0
    if-eqz v0, :done
    new-instance v1, Ljava/lang/StringBuilder;
    invoke-direct {v1}, Ljava/lang/StringBuilder;-><init>()V
    const-string v2, "EP "
    invoke-virtual {v1, v2}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    invoke-static {p0, v0}, $PROBE->episodeKey($AWEME$MINI)Ljava/lang/String;
    move-result-object v2
    invoke-virtual {v1, v2}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    const-string v2, " "
    invoke-virtual {v1, v2}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    invoke-virtual {p0}, $AWEME->getVideo()$VIDEO
    move-result-object v2
    invoke-static {v2}, $PROBE->videoKey($VIDEO)Ljava/lang/String;
    move-result-object v2
    invoke-virtual {v1, v2}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    invoke-virtual {v1}, Ljava/lang/StringBuilder;->toString()Ljava/lang/String;
    move-result-object v1
    invoke-static {v1}, $PROBE->record(Ljava/lang/String;)V
    :try_end
    :done
    return-void
    .catch Ljava/lang/Throwable; {:try_start .. :try_end} :failed
    :failed
    move-exception v0
    return-void
.end method

.method public static recordPlayer($AWEME$SIM)V
    .locals 1
    const-string v0, "PLAYER"
    invoke-static {p0, p1, v0}, $PROBE->player($AWEME${SIM}Ljava/lang/String;)V
    return-void
.end method

.method public static recordCached($AWEME$SIM)V
    .locals 1
    const-string v0, "CACHE"
    invoke-static {p0, p1, v0}, $PROBE->player($AWEME${SIM}Ljava/lang/String;)V
    return-void
.end method

.method public static recordBasic($AWEME$SIM)V
    .locals 1
    const-string v0, "MODEL"
    invoke-static {p0, p1, v0}, $PROBE->player($AWEME${SIM}Ljava/lang/String;)V
    return-void
.end method

# Enumerate only language codes of concrete translated-audio model entries.
.method private static audioLanguages(Ljava/util/List;)Ljava/lang/String;
    .locals 5
    new-instance v0, Ljava/lang/StringBuilder;
    invoke-direct {v0}, Ljava/lang/StringBuilder;-><init>()V
    if-eqz p0, :finish
    invoke-interface {p0}, Ljava/util/List;->iterator()Ljava/util/Iterator;
    move-result-object v1
    const/4 v2, 0x0
    :next
    const/16 v3, 0x8
    if-ge v2, v3, :finish
    invoke-interface {v1}, Ljava/util/Iterator;->hasNext()Z
    move-result v3
    if-eqz v3, :finish
    invoke-interface {v1}, Ljava/util/Iterator;->next()Ljava/lang/Object;
    move-result-object v3
    add-int/lit8 v2, v2, 0x1
    if-eqz v3, :next
    instance-of v4, v3, LX/0Io9;
    if-eqz v4, :next
    check-cast v3, LX/0Io9;
    const-string v4, ","
    invoke-virtual {v0, v4}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    invoke-virtual {v3}, LX/0Io9;->getLanguageCode()Ljava/lang/String;
    move-result-object v3
    invoke-virtual {v0, v3}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    goto :next
    :finish
    invoke-virtual {v0}, Ljava/lang/StringBuilder;->toString()Ljava/lang/String;
    move-result-object v0
    return-object v0
.end method

# The actual prepared player model (not proof of decoded frames).
.method private static player($AWEME${SIM}Ljava/lang/String;)V
    .locals 4
    :try_start
    if-eqz p1, :done
    invoke-static {p0}, $PROBE->mini($AWEME)$MINI
    move-result-object v0
    if-eqz v0, :done
    new-instance v1, Ljava/lang/StringBuilder;
    invoke-direct {v1}, Ljava/lang/StringBuilder;-><init>()V
    invoke-virtual {v1, p2}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    const-string v2, " "
    invoke-virtual {v1, v2}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    invoke-static {p0, v0}, $PROBE->episodeKey($AWEME$MINI)Ljava/lang/String;
    move-result-object v2
    invoke-virtual {v1, v2}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    const-string v2, " uri="
    invoke-virtual {v1, v2}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    invoke-virtual {p1}, $SIM->getUri()Ljava/lang/String;
    move-result-object v2
    invoke-static {v2}, $PROBE->fingerprint(Ljava/lang/String;)Ljava/lang/String;
    move-result-object v2
    invoke-virtual {v1, v2}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    const-string v2, " dash="
    invoke-virtual {v1, v2}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    invoke-virtual {p1}, $SIM->getDashVideoId()Ljava/lang/String;
    move-result-object v2
    invoke-static {v2}, $PROBE->fingerprint(Ljava/lang/String;)Ljava/lang/String;
    move-result-object v2
    invoke-virtual {v1, v2}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    const-string v2, " sub="
    invoke-virtual {v1, v2}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    invoke-virtual {p1}, $SIM->getSubtitleId()I
    move-result v2
    invoke-virtual {v1, v2}, Ljava/lang/StringBuilder;->append(I)Ljava/lang/StringBuilder;
    const-string v2, "/"
    invoke-virtual {v1, v2}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    invoke-virtual {p1}, $SIM->getSimSubtitleUrlModelMap()Ljava/util/Map;
    move-result-object v2
    invoke-static {v2}, $PROBE->mapCount(Ljava/util/Map;)I
    move-result v2
    invoke-virtual {v1, v2}, Ljava/lang/StringBuilder;->append(I)Ljava/lang/StringBuilder;
    const-string v2, " lang="
    invoke-virtual {v1, v2}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    invoke-virtual {p1}, $SIM->getTranslationTargetLanguageCode()Ljava/lang/String;
    move-result-object v2
    invoke-virtual {v1, v2}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    const-string v2, " audio="
    invoke-virtual {v1, v2}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    invoke-virtual {p1}, $SIM->getSimAudios()Ljava/util/List;
    move-result-object v3
    invoke-static {v3}, $PROBE->count(Ljava/util/List;)I
    move-result v2
    invoke-virtual {v1, v2}, Ljava/lang/StringBuilder;->append(I)Ljava/lang/StringBuilder;
    invoke-static {v3}, $PROBE->audioLanguages(Ljava/util/List;)Ljava/lang/String;
    move-result-object v2
    invoke-virtual {v1, v2}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    const-string v2, "/"
    invoke-virtual {v1, v2}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    invoke-virtual {p1}, $SIM->getAudioBitrate()Ljava/util/List;
    move-result-object v2
    invoke-static {v2}, $PROBE->count(Ljava/util/List;)I
    move-result v2
    invoke-virtual {v1, v2}, Ljava/lang/StringBuilder;->append(I)Ljava/lang/StringBuilder;
    const-string v2, " dub="
    invoke-virtual {v1, v2}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    invoke-virtual {p1}, $SIM->getShouldPlayTranslatedAudio()Z
    move-result v2
    invoke-virtual {v1, v2}, Ljava/lang/StringBuilder;->append(Z)Ljava/lang/StringBuilder;
    const-string v2, " translatedVideo="
    invoke-virtual {v1, v2}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    invoke-virtual {p1}, $SIM->getIsTranslatedVideo()Z
    move-result v2
    invoke-virtual {v1, v2}, Ljava/lang/StringBuilder;->append(Z)Ljava/lang/StringBuilder;
    invoke-virtual {v1}, Ljava/lang/StringBuilder;->toString()Ljava/lang/String;
    move-result-object v1
    invoke-static {v1}, $PROBE->record(Ljava/lang/String;)V
    :try_end
    :done
    return-void
    .catch Ljava/lang/Throwable; {:try_start .. :try_end} :failed
    :failed
    move-exception v0
    return-void
.end method

.method private static detail($VIDEO)Ljava/lang/String;
    .locals 8
    if-eqz p0, :none
    new-instance v0, Ljava/lang/StringBuilder;
    invoke-direct {v0}, Ljava/lang/StringBuilder;-><init>()V
    invoke-static {p0}, $PROBE->videoKey($VIDEO)Ljava/lang/String;
    move-result-object v1
    invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    const-string v1, " format="
    invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    invoke-virtual {p0}, $VIDEO->getFormat()Ljava/lang/String;
    move-result-object v1
    invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    const-string v1, " videoModel="
    invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    invoke-virtual {p0}, $VIDEO->hasVideoModel()Z
    move-result v1
    invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Z)Ljava/lang/StringBuilder;
    const-string v1, " dashAudio="
    invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    iget-object v1, p0, $VIDEO->bitRateAudio:Ljava/util/List;
    invoke-static {v1}, $PROBE->count(Ljava/util/List;)I
    move-result v1
    invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(I)Ljava/lang/StringBuilder;
    invoke-virtual {p0}, $VIDEO->getCaptionModel()$CAPTION
    move-result-object v2
    if-eqz v2, :finish
    const-string v1, "\nCaption tracks: "
    invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    iget-object v3, v2, $CAPTION->captionList:Ljava/util/List;
    invoke-static {v3}, $PROBE->count(Ljava/util/List;)I
    move-result v1
    invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(I)Ljava/lang/StringBuilder;
    if-eqz v3, :source
    invoke-interface {v3}, Ljava/util/List;->iterator()Ljava/util/Iterator;
    move-result-object v3
    const/4 v4, 0x0
    :loop
    const/16 v1, 0x8
    if-ge v4, v1, :source
    invoke-interface {v3}, Ljava/util/Iterator;->hasNext()Z
    move-result v1
    if-eqz v1, :source
    invoke-interface {v3}, Ljava/util/Iterator;->next()Ljava/lang/Object;
    move-result-object v5
    check-cast v5, $ITEM
    add-int/lit8 v4, v4, 0x1
    if-eqz v5, :loop
    const-string v1, " ["
    invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    iget-object v1, v5, $ITEM->languageCode:Ljava/lang/String;
    invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    const-string v1, "#"
    invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    iget v1, v5, $ITEM->subId:I
    invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(I)Ljava/lang/StringBuilder;
    const-string v1, " type="
    invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    iget-object v1, v5, $ITEM->subtitleType:Ljava/lang/Long;
    invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/Object;)Ljava/lang/StringBuilder;
    const-string v1, " fmt="
    invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    iget-object v1, v5, $ITEM->format:Ljava/lang/String;
    invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    const-string v1, "]"
    invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    goto :loop
    :source
    iget-object v2, v2, $CAPTION->originalCaptionLanguage:$CAPLANG
    if-eqz v2, :finish
    const-string v1, " src="
    invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    iget-object v1, v2, $CAPLANG->languageCode:Ljava/lang/String;
    invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    const-string v1, " burnInFlag="
    invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    invoke-virtual {v2}, $CAPLANG->isBurninCaption()Ljava/lang/Boolean;
    move-result-object v1
    invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/Object;)Ljava/lang/StringBuilder;
    :finish
    invoke-virtual {v0}, Ljava/lang/StringBuilder;->toString()Ljava/lang/String;
    move-result-object v0
    return-object v0
    :none
    const-string v0, "none"
    return-object v0
.end method

.method public static report($AWEME)Ljava/lang/String;
    .locals 6
    :try_start
    new-instance v0, Ljava/lang/StringBuilder;
    invoke-direct {v0}, Ljava/lang/StringBuilder;-><init>()V
    const-string v1, "Drama playback report 0.2.37\nMetadata only; asset identifiers are fingerprints. Pause on a visible large subtitle before tapping Video surface.\nLast applied request (session): "
    invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    sget-object v1, $STATE->lastApplied:Ljava/lang/String;
    invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    const-string v1, "\n"
    invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    invoke-static {p0}, $PROBE->mini($AWEME)$MINI
    move-result-object v2
    if-eqz v2, :history
    invoke-static {p0, v2}, $PROBE->episodeKey($AWEME$MINI)Ljava/lang/String;
    move-result-object v1
    invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    const-string v1, " DASH delivery="
    invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    invoke-virtual {v2}, $MINI->isDashDelivery()Ljava/lang/Integer;
    move-result-object v1
    invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/Object;)Ljava/lang/StringBuilder;
    const-string v1, " recommendLang="
    invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    invoke-virtual {v2}, $MINI->getRecommendMultiLang()Ljava/lang/String;
    move-result-object v1
    invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    const-string v1, " translatedVideo="
    invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    invoke-virtual {p0}, $AWEME->getIsPlayingTranslatedVideo()Z
    move-result v1
    invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Z)Ljava/lang/StringBuilder;
    const-string v1, "\nOriginal video: "
    invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    invoke-virtual {p0}, $AWEME->getOriginalVideo()$VIDEO
    move-result-object v1
    invoke-static {v1}, $PROBE->detail($VIDEO)Ljava/lang/String;
    move-result-object v1
    invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    const-string v1, "\nSelected video: "
    invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    invoke-virtual {p0}, $AWEME->getVideo()$VIDEO
    move-result-object v1
    invoke-static {v1}, $PROBE->detail($VIDEO)Ljava/lang/String;
    move-result-object v1
    invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    const-string v1, "\nTTS audio="
    invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    invoke-virtual {p0}, $AWEME->getAudio()$AUDIO
    move-result-object v1
    if-eqz v1, :no_audio
    invoke-virtual {v1}, $AUDIO->getTtsInfos()Ljava/util/List;
    move-result-object v1
    invoke-static {v1}, $PROBE->count(Ljava/util/List;)I
    move-result v1
    goto :audio_count
    :no_audio
    const/4 v1, 0x0
    :audio_count
    invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(I)Ljava/lang/StringBuilder;
    :history
    const-string v1, "\n\nRecent model events (up to 16; time since boot):\n"
    invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    sget-object v2, $PROBE->events:Ljava/util/concurrent/ConcurrentLinkedQueue;
    invoke-virtual {v2}, Ljava/util/concurrent/ConcurrentLinkedQueue;->iterator()Ljava/util/Iterator;
    move-result-object v2
    const/4 v3, 0x0
    :next
    const/16 v1, 0x10
    if-ge v3, v1, :finish
    invoke-interface {v2}, Ljava/util/Iterator;->hasNext()Z
    move-result v1
    if-eqz v1, :finish
    invoke-interface {v2}, Ljava/util/Iterator;->next()Ljava/lang/Object;
    move-result-object v1
    invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/Object;)Ljava/lang/StringBuilder;
    const-string v1, "\n"
    invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    add-int/lit8 v3, v3, 0x1
    goto :next
    :finish
    invoke-virtual {v0}, Ljava/lang/StringBuilder;->toString()Ljava/lang/String;
    move-result-object v0
    :try_end
    return-object v0
    .catch Ljava/lang/Throwable; {:try_start .. :try_end} :failed
    :failed
    move-exception v0
    const-string v0, "Playback report unavailable for this episode."
    return-object v0
.end method
"""

private fun frameSmali() = """
.class public final $FRAME
.super Ljava/lang/Object;
.implements $PIXEL_LISTENER
.field private final activity:Landroid/app/Activity;
.field private final panel:$PANEL
.field private final aid:Ljava/lang/String;
.field private final bitmap:Landroid/graphics/Bitmap;

.method private constructor <init>(Landroid/app/Activity;${PANEL}Ljava/lang/String;Landroid/graphics/Bitmap;)V
    .locals 0
    invoke-direct {p0}, Ljava/lang/Object;-><init>()V
    iput-object p1, p0, $FRAME->activity:Landroid/app/Activity;
    iput-object p2, p0, $FRAME->panel:$PANEL
    iput-object p3, p0, $FRAME->aid:Ljava/lang/String;
    iput-object p4, p0, $FRAME->bitmap:Landroid/graphics/Bitmap;
    return-void
.end method

# Only inspect a user-requested, visible video surface. Never alter
# secure window flags, source surfaces, playback, or subtitle settings.
.method private static allowed(Landroid/app/Activity;)Z
    .locals 2
    if-eqz p0, :no
    invoke-virtual {p0}, Landroid/app/Activity;->isFinishing()Z
    move-result v0
    if-nez v0, :no
    invoke-virtual {p0}, Landroid/app/Activity;->isDestroyed()Z
    move-result v0
    if-nez v0, :no
    invoke-virtual {p0}, Landroid/app/Activity;->getWindow()Landroid/view/Window;
    move-result-object v0
    if-eqz v0, :no
    invoke-virtual {v0}, Landroid/view/Window;->getAttributes()$WINDOW_PARAMS
    move-result-object v0
    iget v0, v0, $WINDOW_PARAMS->flags:I
    and-int/lit16 v0, v0, 0x2000
    if-nez v0, :no
    const/4 v0, 0x1
    return v0
    :no
    const/4 v0, 0x0
    return v0
.end method

.method private static message(Landroid/app/Activity;Ljava/lang/String;)V
    .locals 3
    :try_start
    if-eqz p0, :done
    invoke-virtual {p0}, Landroid/app/Activity;->isFinishing()Z
    move-result v0
    if-nez v0, :done
    invoke-virtual {p0}, Landroid/app/Activity;->isDestroyed()Z
    move-result v0
    if-nez v0, :done
    new-instance v0, $BUILDER
    invoke-direct {v0, p0}, $BUILDER-><init>(Landroid/content/Context;)V
    const-string v1, "Video surface test"
    invoke-virtual {v0, v1}, $BUILDER->setTitle(Ljava/lang/CharSequence;)$BUILDER
    invoke-virtual {v0, p1}, $BUILDER->setMessage(Ljava/lang/CharSequence;)$BUILDER
    const-string v1, "Close"
    const/4 v2, 0x0
    invoke-virtual {v0, v1, v2}, $BUILDER->setPositiveButton(Ljava/lang/CharSequence;$LISTENER)$BUILDER
    invoke-virtual {v0}, $BUILDER->show()Landroid/app/AlertDialog;
    :try_end
    :done
    return-void
    .catch Ljava/lang/Throwable; {:try_start .. :try_end} :failed
    :failed
    move-exception v0
    return-void
.end method

# BaseListFragmentPanel.LJLJL() is the currently selected feed holder;
# check the holder and panel episode IDs independently. X() returns the
# exact player interface for this holder, not a screen or parent view.
.method public static capture(Landroid/app/Activity;$PANEL)V
    .locals 9
    :try_start
    invoke-static {p0}, $FRAME->allowed(Landroid/app/Activity;)Z
    move-result v0
    if-eqz v0, :secure
    if-eqz p1, :unavailable
    invoke-virtual {p1}, $BASE_PANEL->LJII()$AWEME
    move-result-object v0
    if-eqz v0, :unavailable
    invoke-virtual {v0}, $AWEME->getAid()Ljava/lang/String;
    move-result-object v0
    if-eqz v0, :unavailable
    invoke-virtual {p1}, $BASE_PANEL->LJLJL()LX/06Po;
    move-result-object v1
    if-eqz v1, :unavailable
    invoke-interface {v1}, LX/06Po;->getAweme()$AWEME
    move-result-object v2
    if-eqz v2, :unavailable
    invoke-virtual {v2}, $AWEME->getAid()Ljava/lang/String;
    move-result-object v2
    invoke-virtual {v0, v2}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
    move-result v2
    if-eqz v2, :unavailable
    invoke-interface {v1}, LX/06Po;->X()Lcom/ss/android/ugc/aweme/feed/adapter/playerview/BaseFeedPlayerView;
    move-result-object v1
    if-eqz v1, :unavailable
    invoke-interface {v1}, LX/07e8;->getVideoView()Landroid/view/View;
    move-result-object v2
    if-eqz v2, :unavailable
    invoke-virtual {v2}, Landroid/view/View;->isShown()Z
    move-result v3
    if-eqz v3, :unavailable
    invoke-virtual {v2}, Landroid/view/View;->isAttachedToWindow()Z
    move-result v3
    if-eqz v3, :unavailable
    new-instance v3, Landroid/graphics/Rect;
    invoke-direct {v3}, Landroid/graphics/Rect;-><init>()V
    invoke-virtual {v2, v3}, Landroid/view/View;->getGlobalVisibleRect(Landroid/graphics/Rect;)Z
    move-result v3
    if-eqz v3, :unavailable
    invoke-virtual {v2}, Landroid/view/View;->getWidth()I
    move-result v3
    invoke-virtual {v2}, Landroid/view/View;->getHeight()I
    move-result v4
    if-lez v3, :unavailable
    if-lez v4, :unavailable
    invoke-interface {v1}, LX/07e8;->getSurface()Landroid/view/Surface;
    move-result-object v1
    if-eqz v1, :unavailable
    invoke-virtual {v1}, Landroid/view/Surface;->isValid()Z
    move-result v2
    if-eqz v2, :unavailable

    # Downscale the in-memory preview to at most 960 pixels per side.
    invoke-static {v3, v4}, Ljava/lang/Math;->max(II)I
    move-result v2
    const/16 v5, 0x3c0
    if-le v2, v5, :size_ready
    mul-int/2addr v3, v5
    div-int/2addr v3, v2
    mul-int/2addr v4, v5
    div-int/2addr v4, v2
    :size_ready
    const/4 v2, 0x1
    invoke-static {v2, v3}, Ljava/lang/Math;->max(II)I
    move-result v3
    invoke-static {v2, v4}, Ljava/lang/Math;->max(II)I
    move-result v4
    sget-object v2, $BITMAP_CONFIG->ARGB_8888:$BITMAP_CONFIG
    invoke-static {v3, v4, v2}, Landroid/graphics/Bitmap;->createBitmap(II$BITMAP_CONFIG)Landroid/graphics/Bitmap;
    move-result-object v2
    new-instance v5, $FRAME
    invoke-direct {v5, p0, p1, v0, v2}, $FRAME-><init>(Landroid/app/Activity;${PANEL}Ljava/lang/String;Landroid/graphics/Bitmap;)V
    invoke-static {}, Landroid/os/Looper;->getMainLooper()Landroid/os/Looper;
    move-result-object v6
    new-instance v7, Landroid/os/Handler;
    invoke-direct {v7, v6}, Landroid/os/Handler;-><init>(Landroid/os/Looper;)V
    invoke-static {v1, v2, v5, v7}, Landroid/view/PixelCopy;->request(Landroid/view/Surface;Landroid/graphics/Bitmap;${PIXEL_LISTENER}Landroid/os/Handler;)V
    :try_end
    return-void
    :secure
    const-string v0, "The window is protected or unavailable. No video surface was copied."
    invoke-static {p0, v0}, $FRAME->message(Landroid/app/Activity;Ljava/lang/String;)V
    return-void
    :unavailable
    const-string v0, "No active video surface was found for this episode. Pause on a visible subtitle and try again."
    invoke-static {p0, v0}, $FRAME->message(Landroid/app/Activity;Ljava/lang/String;)V
    return-void
    .catch Ljava/lang/Throwable; {:try_start .. :try_end} :failed
    :failed
    move-exception v0
    const-string v0, "The video surface could not be inspected. No conclusion can be drawn."
    invoke-static {p0, v0}, $FRAME->message(Landroid/app/Activity;Ljava/lang/String;)V
    return-void
.end method

.method public onPixelCopyFinished(I)V
    .locals 6
    :try_start
    iget-object v0, p0, $FRAME->activity:Landroid/app/Activity;
    invoke-static {v0}, $FRAME->allowed(Landroid/app/Activity;)Z
    move-result v1
    if-eqz v1, :done
    if-eqz p1, :check_episode
    new-instance v1, Ljava/lang/StringBuilder;
    invoke-direct {v1}, Ljava/lang/StringBuilder;-><init>()V
    const-string v2, "Surface copy unavailable (Android status "
    invoke-virtual {v1, v2}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    invoke-virtual {v1, p1}, Ljava/lang/StringBuilder;->append(I)Ljava/lang/StringBuilder;
    const-string v2, "). This does not establish whether subtitles are embedded."
    invoke-virtual {v1, v2}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    invoke-virtual {v1}, Ljava/lang/StringBuilder;->toString()Ljava/lang/String;
    move-result-object v1
    invoke-static {v0, v1}, $FRAME->message(Landroid/app/Activity;Ljava/lang/String;)V
    goto :done
    :check_episode
    iget-object v1, p0, $FRAME->panel:$PANEL
    invoke-virtual {v1}, $BASE_PANEL->LJII()$AWEME
    move-result-object v1
    if-eqz v1, :done
    invoke-virtual {v1}, $AWEME->getAid()Ljava/lang/String;
    move-result-object v1
    iget-object v2, p0, $FRAME->aid:Ljava/lang/String;
    invoke-virtual {v2, v1}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
    move-result v1
    if-eqz v1, :done
    iget-object v1, p0, $FRAME->bitmap:Landroid/graphics/Bitmap;
    new-instance v2, Landroid/widget/ImageView;
    invoke-direct {v2, v0}, Landroid/widget/ImageView;-><init>(Landroid/content/Context;)V
    const/4 v3, 0x1
    invoke-virtual {v2, v3}, Landroid/widget/ImageView;->setAdjustViewBounds(Z)V
    sget-object v3, $SCALE_TYPE->FIT_CENTER:$SCALE_TYPE
    invoke-virtual {v2, v3}, Landroid/widget/ImageView;->setScaleType($SCALE_TYPE)V
    invoke-virtual {v0}, Landroid/app/Activity;->getResources()Landroid/content/res/Resources;
    move-result-object v3
    invoke-virtual {v3}, Landroid/content/res/Resources;->getDisplayMetrics()Landroid/util/DisplayMetrics;
    move-result-object v3
    iget v3, v3, Landroid/util/DisplayMetrics;->heightPixels:I
    mul-int/lit8 v3, v3, 0x2
    div-int/lit8 v3, v3, 0x3
    invoke-virtual {v2, v3}, Landroid/widget/ImageView;->setMaxHeight(I)V
    invoke-virtual {v2, v1}, Landroid/widget/ImageView;->setImageBitmap(Landroid/graphics/Bitmap;)V
    new-instance v1, $BUILDER
    invoke-direct {v1, v0}, $BUILDER-><init>(Landroid/content/Context;)V
    const-string v3, "Video surface only"
    invoke-virtual {v1, v3}, $BUILDER->setTitle(Ljava/lang/CharSequence;)$BUILDER
    invoke-virtual {v1, v2}, $BUILDER->setView(Landroid/view/View;)$BUILDER
    const-string v3, "Close"
    const/4 v4, 0x0
    invoke-virtual {v1, v3, v4}, $BUILDER->setPositiveButton(Ljava/lang/CharSequence;$LISTENER)$BUILDER
    invoke-virtual {v1}, $BUILDER->show()Landroid/app/AlertDialog;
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
.field private activity:Landroid/app/Activity;
.field private testing:Z
.field private reporting:Z
.field private reportText:Ljava/lang/String;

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
    invoke-static {p1}, $PROBE->recordEpisode($AWEME)V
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


.method private static count(Ljava/util/List;)I
    .locals 1
    if-eqz p0, :empty
    invoke-interface {p0}, Ljava/util/List;->size()I
    move-result v0
    return v0
    :empty
    const/4 v0, 0x0
    return v0
.end method

.method private mediaInfo()Ljava/lang/String;
    .locals 5
    :try_start
    iget-object v0, p0, $ACTION->panel:$PANEL
    if-eqz v0, :missing
    invoke-virtual {v0}, $BASE_PANEL->LJII()$AWEME
    move-result-object v0
    if-eqz v0, :missing
    invoke-static {v0}, $ACTION->miniDrama($AWEME)Z
    move-result v1
    if-eqz v1, :missing
    new-instance v1, Ljava/lang/StringBuilder;
    invoke-direct {v1}, Ljava/lang/StringBuilder;-><init>()V
    const-string v2, "\n\nCurrent episode metadata\nDASH delivery: "
    invoke-virtual {v1, v2}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    invoke-virtual {v0}, $AWEME->getMPaidContentInfo()$PAID
    move-result-object v2
    invoke-virtual {v2}, $PAID->getPaidContentMiniDramaInfo()$MINI
    move-result-object v2
    invoke-virtual {v2}, $MINI->isDashDelivery()Ljava/lang/Integer;
    move-result-object v2
    invoke-virtual {v1, v2}, Ljava/lang/StringBuilder;->append(Ljava/lang/Object;)Ljava/lang/StringBuilder;
    const-string v2, "\nAlternate video: "
    invoke-virtual {v1, v2}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    invoke-virtual {v0}, $AWEME->getTranslatedVideo()$TRANSLATED
    move-result-object v2
    if-eqz v2, :no_alt
    invoke-virtual {v2}, $TRANSLATED->getVideo()$VIDEO
    move-result-object v2
    if-eqz v2, :no_alt
    const-string v2, "yes"
    goto :alt
    :no_alt
    const-string v2, "no"
    :alt
    invoke-virtual {v1, v2}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    const-string v2, " | TTS audio: "
    invoke-virtual {v1, v2}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    invoke-virtual {v0}, $AWEME->getAudio()$AUDIO
    move-result-object v2
    if-eqz v2, :no_tts
    invoke-virtual {v2}, $AUDIO->getTtsInfos()Ljava/util/List;
    move-result-object v2
    invoke-static {v2}, $ACTION->count(Ljava/util/List;)I
    move-result v2
    goto :tts
    :no_tts
    const/4 v2, 0x0
    :tts
    invoke-virtual {v1, v2}, Ljava/lang/StringBuilder;->append(I)Ljava/lang/StringBuilder;
    invoke-virtual {v0}, $AWEME->getOriginalVideo()$VIDEO
    move-result-object v0
    if-eqz v0, :finish
    const-string v2, "\nDASH audio: "
    invoke-virtual {v1, v2}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    iget-object v2, v0, $VIDEO->bitRateAudio:Ljava/util/List;
    invoke-static {v2}, $ACTION->count(Ljava/util/List;)I
    move-result v2
    invoke-virtual {v1, v2}, Ljava/lang/StringBuilder;->append(I)Ljava/lang/StringBuilder;
    invoke-virtual {v0}, $VIDEO->getCaptionModel()$CAPTION
    move-result-object v0
    if-eqz v0, :finish
    const-string v2, " | Caption tracks: "
    invoke-virtual {v1, v2}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    iget-object v2, v0, $CAPTION->captionList:Ljava/util/List;
    invoke-static {v2}, $ACTION->count(Ljava/util/List;)I
    move-result v2
    invoke-virtual {v1, v2}, Ljava/lang/StringBuilder;->append(I)Ljava/lang/StringBuilder;
    iget-object v0, v0, $CAPTION->originalCaptionLanguage:$CAPLANG
    if-eqz v0, :finish
    const-string v2, "\nCaption source: "
    invoke-virtual {v1, v2}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    iget-object v2, v0, $CAPLANG->languageCode:Ljava/lang/String;
    invoke-virtual {v1, v2}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    const-string v2, " | Burn-in: "
    invoke-virtual {v1, v2}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    invoke-virtual {v0}, $CAPLANG->isBurninCaption()Ljava/lang/Boolean;
    move-result-object v2
    invoke-virtual {v1, v2}, Ljava/lang/StringBuilder;->append(Ljava/lang/Object;)Ljava/lang/StringBuilder;
    :finish
    invoke-virtual {v1}, Ljava/lang/StringBuilder;->toString()Ljava/lang/String;
    move-result-object v0
    :try_end
    return-object v0
    :missing
    const-string v0, "\n\nCurrent episode metadata unavailable."
    return-object v0
    .catch Ljava/lang/Throwable; {:try_start .. :try_end} :failed
    :failed
    move-exception v0
    const-string v0, "\n\nCurrent episode metadata unavailable."
    return-object v0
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
    iput-object v0, p0, $ACTION->activity:Landroid/app/Activity;
    const/4 v1, 0x0
    iput-boolean v1, p0, $ACTION->testing:Z
    iput-boolean v1, p0, $ACTION->reporting:Z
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
    if-eqz v2, :mix_a
    const-string v1, "English"
    goto :dialog
    :mix_a
    const-string v2, "mixed-a"
    invoke-virtual {v2, v1}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
    move-result v2
    if-eqz v2, :mix_b
    const-string v1, "Test A"
    goto :dialog
    :mix_b
    const-string v2, "mixed-b"
    invoke-virtual {v2, v1}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
    move-result v2
    if-eqz v2, :default
    const-string v1, "Test B"
    goto :dialog
    :default
    const-string v1, "App default"
    :dialog
    new-instance v2, Ljava/lang/StringBuilder;
    invoke-direct {v2}, Ljava/lang/StringBuilder;-><init>()V
    const-string v3, "Saved request: "
    invoke-virtual {v2, v3}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    invoke-virtual {v2, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    const-string v3, "\nLast applied request (this session): "
    invoke-virtual {v2, v3}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    sget-object v3, $STATE->lastApplied:Ljava/lang/String;
    if-nez v3, :last_value
    const-string v3, "Not yet"
    :last_value
    invoke-virtual {v2, v3}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    const-string v3, "\n\nReopen the drama to apply your choice. Playback report is read-only; it includes recent model events and copyable metadata. Aa captions are unchanged."
    invoke-virtual {v2, v3}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    invoke-direct {p0}, $ACTION->mediaInfo()Ljava/lang/String;
    move-result-object v3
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
    const-string v3, "Playback report"
    invoke-virtual {v1, v3, p0}, $BUILDER->setNeutralButton(Ljava/lang/CharSequence;$LISTENER)$BUILDER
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



.method private showReport()V
    .locals 5
    :try_start
    iget-object v0, p0, $ACTION->activity:Landroid/app/Activity;
    if-eqz v0, :done
    invoke-virtual {v0}, Landroid/app/Activity;->isFinishing()Z
    move-result v1
    if-nez v1, :done
    iget-object v1, p0, $ACTION->panel:$PANEL
    if-eqz v1, :done
    invoke-virtual {v1}, $BASE_PANEL->LJII()$AWEME
    move-result-object v1
    invoke-static {v1}, $PROBE->report($AWEME)Ljava/lang/String;
    move-result-object v2
    iput-object v2, p0, $ACTION->reportText:Ljava/lang/String;
    const/4 v1, 0x1
    iput-boolean v1, p0, $ACTION->reporting:Z
    new-instance v1, $BUILDER
    invoke-direct {v1, v0}, $BUILDER-><init>(Landroid/content/Context;)V
    const-string v3, "Playback report"
    invoke-virtual {v1, v3}, $BUILDER->setTitle(Ljava/lang/CharSequence;)$BUILDER
    invoke-virtual {v1, v2}, $BUILDER->setMessage(Ljava/lang/CharSequence;)$BUILDER
    const-string v3, "Copy report"
    invoke-virtual {v1, v3, p0}, $BUILDER->setPositiveButton(Ljava/lang/CharSequence;$LISTENER)$BUILDER
    const-string v3, "Video surface"
    invoke-virtual {v1, v3, p0}, $BUILDER->setNegativeButton(Ljava/lang/CharSequence;$LISTENER)$BUILDER
    const-string v3, "Split tests"
    invoke-virtual {v1, v3, p0}, $BUILDER->setNeutralButton(Ljava/lang/CharSequence;$LISTENER)$BUILDER
    invoke-virtual {v1}, $BUILDER->show()Landroid/app/AlertDialog;
    :try_end
    :done
    return-void
    .catch Ljava/lang/Throwable; {:try_start .. :try_end} :failed
    :failed
    move-exception v0
    return-void
.end method

.method private copyReport()V
    .locals 4
    :try_start
    iget-object v0, p0, $ACTION->activity:Landroid/app/Activity;
    if-eqz v0, :done
    iget-object v1, p0, $ACTION->reportText:Ljava/lang/String;
    if-eqz v1, :done
    const-string v2, "clipboard"
    invoke-virtual {v0, v2}, Landroid/content/Context;->getSystemService(Ljava/lang/String;)Ljava/lang/Object;
    move-result-object v2
    check-cast v2, Landroid/content/ClipboardManager;
    if-eqz v2, :done
    const-string v3, "Drama playback report"
    invoke-static {v3, v1}, Landroid/content/ClipData;->newPlainText(Ljava/lang/CharSequence;Ljava/lang/CharSequence;)Landroid/content/ClipData;
    move-result-object v3
    invoke-virtual {v2, v3}, Landroid/content/ClipboardManager;->setPrimaryClip(Landroid/content/ClipData;)V
    :try_end
    :done
    return-void
    .catch Ljava/lang/Throwable; {:try_start .. :try_end} :failed
    :failed
    move-exception v0
    return-void
.end method

.method private showTests()V
    .locals 4
    :try_start
    iget-object v0, p0, $ACTION->activity:Landroid/app/Activity;
    if-eqz v0, :done
    invoke-virtual {v0}, Landroid/app/Activity;->isFinishing()Z
    move-result v1
    if-nez v1, :done
    const/4 v1, 0x0
    iput-boolean v1, p0, $ACTION->reporting:Z
    const/4 v1, 0x1
    iput-boolean v1, p0, $ACTION->testing:Z
    new-instance v1, $BUILDER
    invoke-direct {v1, v0}, $BUILDER-><init>(Landroid/content/Context;)V
    const-string v2, "Chinese audio + English large subtitles?"
    invoke-virtual {v1, v2}, $BUILDER->setTitle(Ljava/lang/CharSequence;)$BUILDER
    const-string v2, "These tests separate the request's app language from its locale/header. Try A, reopen the drama, and check audio and large subtitles. If both still change together, try B. Neither test changes your app language or Aa captions. Off is not supported yet."
    invoke-virtual {v1, v2}, $BUILDER->setMessage(Ljava/lang/CharSequence;)$BUILDER
    const-string v2, "Test A"
    invoke-virtual {v1, v2, p0}, $BUILDER->setPositiveButton(Ljava/lang/CharSequence;$LISTENER)$BUILDER
    const-string v2, "Test B"
    invoke-virtual {v1, v2, p0}, $BUILDER->setNegativeButton(Ljava/lang/CharSequence;$LISTENER)$BUILDER
    const-string v2, "Cancel"
    const/4 v3, 0x0
    invoke-virtual {v1, v2, v3}, $BUILDER->setNeutralButton(Ljava/lang/CharSequence;$LISTENER)$BUILDER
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
    iget-boolean v1, p0, $ACTION->reporting:Z
    if-eqz v1, :not_report
    const/4 v0, -0x1
    if-ne p2, v0, :report_tests
    invoke-direct {p0}, $ACTION->copyReport()V
    goto :done
    :report_tests
    const/4 v0, -0x2
    if-ne p2, v0, :split_tests
    # API 24+ only. No activity/player callback or normal video hook.
    sget v0, $SDK_VERSION->SDK_INT:I
    const/16 v1, 0x18
    if-lt v0, v1, :done
    iget-object v0, p0, $ACTION->activity:Landroid/app/Activity;
    iget-object v1, p0, $ACTION->panel:$PANEL
    invoke-static {v0, v1}, $FRAME->capture(Landroid/app/Activity;$PANEL)V
    goto :done
    :split_tests
    const/4 v0, -0x3
    if-ne p2, v0, :done
    invoke-direct {p0}, $ACTION->showTests()V
    goto :done
    :not_report
    iget-boolean v1, p0, $ACTION->testing:Z
    if-nez v1, :test
    const/4 v0, -0x3
    if-ne p2, v0, :chinese
    invoke-direct {p0}, $ACTION->showReport()V
    goto :done
    :chinese
    const/4 v0, -0x1
    if-ne p2, v0, :english
    const-string v0, "zh-Hant"
    goto :save
    :english
    const/4 v0, -0x2
    if-ne p2, v0, :done
    const-string v0, "en"
    goto :save
    :test
    const/4 v0, -0x1
    if-ne p2, v0, :test_b
    const-string v0, "mixed-a"
    goto :save
    :test_b
    const/4 v0, -0x2
    if-ne p2, v0, :done
    const-string v0, "mixed-b"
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
    const/4 v0, 0x0
    sput-object v0, $STATE->lastApplied:Ljava/lang/String;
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
    description = "Long-press the native Episode button to open Drama Languages. Saves Chinese/English requests per drama; includes a copyable read-only playback report and two optional mixed-language tests. Reopen to apply. Large subtitle Off is not yet available. Default off; Aa and app language unchanged.",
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

        // Observe prepared player models, including cache hits. Anchor only
        // on the exact 46.9.3 method and verified register layout.
        val player = firstMethod {
            definingClass == "LX/083q;" && name == "LJI" &&
                parameterTypes.map { it.toString() } == listOf(AWEME, "Ljava/lang/String;", "Ljava/lang/String;") &&
                returnType == SIM
        }
        val playerImpl = player.implementation ?: throw PatchException("Missing player model converter")
        if (playerImpl.registerCount != 20) throw PatchException("Unexpected player converter registers")
        val playerIndex = playerImpl.instructions.withIndex().singleOrNull { (_, insn) ->
            insn.opcode == Opcode.INVOKE_VIRTUAL &&
                (insn as? ReferenceInstruction)?.reference?.toString() == "$SIM->setVidProfileLabels(Ljava/lang/String;)V"
        }?.index ?: throw PatchException("Missing prepared player model anchor")
        val playerCall = playerImpl.instructions[playerIndex] as? FiveRegisterInstruction
            ?: throw PatchException("Unexpected player anchor encoding")
        if (playerCall.registerCount != 2 || playerCall.registerC != 5 || playerCall.registerD != 0)
            throw PatchException("Unexpected prepared player model arguments")

        val basic = firstMethod("awemeToVideoUrlModel: use cache model") {
            definingClass == "LX/083q;" && name == "LJFF" &&
                parameterTypes.map { it.toString() } == listOf(AWEME) && returnType == SIM
        }
        val basicImpl = basic.implementation ?: throw PatchException("Missing basic player converter")
        if (basicImpl.registerCount != 5) throw PatchException("Unexpected basic converter registers")
        val basicIndex = basicImpl.instructions.withIndex().singleOrNull { (_, insn) ->
            insn.opcode == Opcode.INVOKE_VIRTUAL &&
                (insn as? ReferenceInstruction)?.reference?.toString() == "$SIM->setTransParams(Ljava/lang/String;)V"
        }?.index ?: throw PatchException("Missing basic video anchor")
        val basicCall = basicImpl.instructions[basicIndex] as? FiveRegisterInstruction
            ?: throw PatchException("Unexpected basic anchor encoding")
        if (basicCall.registerCount != 2 || basicCall.registerC != 2 || basicCall.registerD != 0)
            throw PatchException("Unexpected basic model arguments")
        val cacheIndex = basicImpl.instructions.withIndex().firstOrNull { (_, insn) ->
            insn.opcode == Opcode.RETURN_OBJECT
        }?.index ?: throw PatchException("Missing cached model return")
        val cacheReturn = basicImpl.instructions[cacheIndex] as? com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
            ?: throw PatchException("Unexpected cached return encoding")
        if (cacheReturn.registerA != 0 || basicImpl.instructions[cacheIndex - 1].opcode != Opcode.CHECK_CAST ||
            (basicImpl.instructions[cacheIndex - 1] as? ReferenceInstruction)?.reference?.toString() != SIM)
            throw PatchException("Unexpected cached model flow")

        // Assemble all complete classes before injecting any instructions.
        val state = assembleDramaClass(stateSmali())
        val action = assembleDramaClass(actionSmali())
        val probe = assembleDramaClass(probeSmali())
        val frame = assembleDramaClass(frameSmali())
        if (classDefs.any { it.type == STATE || it.type == ACTION || it.type == PROBE || it.type == FRAME })
            throw PatchException("Duplicate mini-drama helper classes")
        classDefs.add(state)
        classDefs.add(action)
        classDefs.add(probe)
        classDefs.add(frame)
        player.addInstructions(playerIndex + 1, "invoke-static {v7, v5}, $PROBE->recordPlayer($AWEME$SIM)V")
        basic.addInstructions(basicIndex + 1, "invoke-static {p0, v2}, $PROBE->recordBasic($AWEME$SIM)V")
        basic.addInstructions(cacheIndex, "invoke-static {p0, v0}, $PROBE->recordCached($AWEME$SIM)V")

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
    dex.internClass(assembleDramaClass(probeSmali()))
    dex.internClass(assembleDramaClass(frameSmali()))
    val data = com.android.tools.smali.dexlib2.writer.io.MemoryDataStore()
    dex.writeTo(data)
    check(data.size > 0) { "Empty mini-drama helper DEX" }
    println("Mini-drama helper DEX verified: ${data.size} bytes")
}


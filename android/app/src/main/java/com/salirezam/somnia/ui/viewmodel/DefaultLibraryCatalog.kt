package com.salirezam.somnia.ui

import com.salirezam.somnia.model.IllustrationMotif
import com.salirezam.somnia.model.Playlist
import com.salirezam.somnia.model.PlaylistEntry
import com.salirezam.somnia.model.Story
import com.salirezam.somnia.model.StoryIllustration
import com.salirezam.somnia.model.StoryLanguage
import com.salirezam.somnia.model.VoiceProfile
import com.salirezam.somnia.model.buildStoryScenes
import com.salirezam.somnia.network.PersianVocalizer

internal fun initialVoices(): List<VoiceProfile> = listOf(
    VoiceProfile(
        id = "voice_dad",
        nameFa = "صدای بابا",
        nameEn = "Dad's Voice",
        sampleSeconds = 12,
        isReady = true
    ),
    VoiceProfile(
        id = "voice_mom",
        nameFa = "صدای مامان",
        nameEn = "Mom's Voice",
        sampleSeconds = 11,
        isReady = true
    ),
    VoiceProfile(
        id = "voice_grandma",
        nameFa = "صدای مادربزرگ",
        nameEn = "Grandma's Voice",
        sampleSeconds = 10,
        isReady = false
    )
)

private fun createInitialStory(
    id: String,
    title: String,
    text: String,
    language: StoryLanguage,
    durationMinutes: Int,
    enabledVoiceIds: List<String>,
    isAudioReady: Boolean,
    motif: IllustrationMotif
): Story {
    val scenes = buildStoryScenes(title, text, motif)
    return Story(
        id = id,
        title = title,
        text = text,
        language = language,
        durationMinutes = durationMinutes,
        enabledVoiceIds = enabledVoiceIds,
        isAudioReady = isAudioReady,
        illustration = StoryIllustration(
            prompt = scenes.first().prompt,
            motif = motif
        ),
        scenes = scenes
    )
}

fun builtInStoryDefaultText(storyId: String): String? = when (storyId) {
    "story_bunny" -> PersianVocalizer.vocalizeWithGooglePhoneticsAndLexicon(
        "یکی بود، یکی نبود، زیر گنبد کبود، در جنگلی سبز و آرام خرگوش کوچولویی به اسم پنبه زندگی می‌کرد. پنبه گوش‌های دراز و نرم داشت و هر روز عصر وقتی خورشید پشت تپه‌های مخملی غروب می‌کرد، کنار جویبار می‌نشست و به صدای آرام آب گوش می‌داد.\n" +
            "یک شب که آسمان پر از ستاره‌های درخشان شده بود، پنبه دید یک ستاره‌ی نقره‌ای بالای درخت بلوط کهنسال چشمک می‌زند. او با کنجکاوی و شادی از تپه‌ی خزه‌پوش بالا رفت تا به ستاره نزدیک‌تر شود و نور گرم و مهربانش را از نزدیک ببیند.\n" +
            "ناگهان از لابه‌لای شاخه‌های تاریک، صدای خش‌خش نرمی آمد و چند کرم شب‌تاب طلایی دور پنبه شروع به رقصیدن کردند. کرم‌های شب‌تاب راه لانه را مثل فانوس‌های کوچک برایش روشن کردند و گفتند که ستاره‌ی نقره‌ای هر شب مراقب خواب همه‌ی بچه‌های جنگل است.\n" +
            "پنبه با دلی آرام به لانه‌ی گرم و نرمش برگشت و پتوی برگی‌اش را روی خودش کشید. او آرزوهای قشنگش را آهسته در گوش نسیم شبانه زمزمه کرد، چشم‌هایش را بست و با لبخندی شیرین به خوابی عمیق و آرام فرو رفت."
    )

    "story_bear" -> PersianVocalizer.vocalizeWithGooglePhoneticsAndLexicon(
        "در دامنه‌ی کوهستان برفی، خرس قهوه‌ای کوچکی به اسم فندق در کلبه‌ی چوبی و گرمش زندگی می‌کرد. هر شب وقتی مادرش چراغ نفتی را کم‌نور می‌کرد، فندق شال‌گردن پشمی‌اش را دور گردنش می‌پیچید و از پشت پنجره به ماه گرد و طلایی نگاه می‌کرد.\n" +
            "امشب یک ابر پنبه‌ای و سفید درست جلوی پنجره‌ی اتاق فندق پایین آمد و آرام ایستاد. فندق با خوشحالی روی ابر نرم پرید و ابر مثل یک قایق آرام در دریای سرمه‌ای آسمان به سمت ماه حرکت کرد.\n" +
            "در میانه‌ی راه، ستاره‌های کوچک دور ابر جمع شدند و با صدای بلورین و آرام برای فندق قصه گفتند. نسیم شبانه بوی کاج و عسل می‌داد و تمام آسمان پر از نور ملایم و طلایی شده بود.\n" +
            "وقتی ابر دوباره فندق را به تخت‌خواب گرمش برگرداند، پلک‌های خرس کوچولو سنگین شده بود. او خمیازه‌ی نرمی کشید، سرش را روی بالش پر گذاشت و تا صبح خواب سفرهای قشنگ به آسمان را دید."
    )

    "story_lullaby" -> PersianVocalizer.vocalizeWithGooglePhoneticsAndLexicon(
        "وقتی چراغ‌های خانه‌ها یکی‌یکی خاموش می‌شوند و سکوت شیرین شب همه‌جا را پر می‌کند، جنگل قدیمی بیدار می‌شود تا لالایی شبانه‌اش را بخواند. برگ‌های درخت بید با وزش نسیم خنک به هم می‌خورند و آهنگی ملایم و آرام می‌سازند.\n" +
            "بر فراز بلندترین شاخه‌ی درخت بید، جغد دانا و مهربانی با پرهای نقره‌ای نشسته است. او فانوس کوچکش را روشن می‌کند تا هیچ پرنده و سنجاب کوچولویی از تاریکی شب نترسد.\n" +
            "جغد مهربان آرام‌ترین لالایی جنگل را آغاز می‌کند؛ صدایی گرم و دل‌نشین که از میان درختان می‌گذرد و به اتاق همه‌ی بچه‌ها می‌رسد. با هر نت از این لالایی، گل‌های شب‌بو عطر خوشی در هوا پخش می‌کنند و ستاره‌ها نورشان را ملایم‌تر می‌کنند.\n" +
            "حالا دیگر تمام جوجه‌ها و سنجاب‌های جنگل در لانه‌هایشان چشم‌هایشان را بسته‌اند. وقت خواب است عزیزم؛ چشم‌های قشنگت را ببند و بگذار لالایی شبانه تو را به دنیای رویاهای شیرین ببرد."
    )

    "story_cotton_en" ->
        "Once upon a time, in a quiet emerald forest surrounded by misty hills, there lived a little white bunny named Cotton. Every evening when the golden sun dipped below the horizon, the forest grew peaceful and still.\n" +
            "One starry night, Cotton hopped along the soft mossy path to visit the old willow tree by the silver brook. Along the way, friendly golden fireflies drifted out from the ferns, lighting up the twilight like tiny floating lanterns.\n" +
            "Near the hollow of the willow tree, a gentle breeze rustled the leaves in a soft, rhythmic hush. Wise Old Owl looked down with a warm smile and told Cotton that the crescent moon was watching over every cozy burrow tonight.\n" +
            "Feeling safe and sleepy, Cotton returned to his warm nest of soft clover andautumn leaves. He curled his fluffy paws under his chin, closed his eyes, and drifted into the sweetest bedtime dreams."

    else -> null
}

internal fun initialStories(): List<Story> {
    val allVoices = listOf("voice_dad", "voice_mom", "voice_grandma")
    return listOf(
        createInitialStory(
            id = "story_bunny",
            title = "خرگوش کوچولو و ستاره نقره‌ای",
            text = builtInStoryDefaultText("story_bunny")!!,
            language = StoryLanguage.FA,
            durationMinutes = 15,
            enabledVoiceIds = allVoices,
            isAudioReady = true,
            motif = IllustrationMotif.SLEEPING_FOX
        ),
        createInitialStory(
            id = "story_bear",
            title = "سفر خرس خواب‌آلود به ماه",
            text = builtInStoryDefaultText("story_bear")!!,
            language = StoryLanguage.FA,
            durationMinutes = 20,
            enabledVoiceIds = listOf("voice_mom", "voice_dad"),
            isAudioReady = true,
            motif = IllustrationMotif.MOON_BEAR
        ),
        createInitialStory(
            id = "story_lullaby",
            title = "افسانه لالایی شبانه",
            text = builtInStoryDefaultText("story_lullaby")!!,
            language = StoryLanguage.FA,
            durationMinutes = 12,
            enabledVoiceIds = allVoices,
            isAudioReady = false,
            motif = IllustrationMotif.STARLIGHT_OWL
        ),
        createInitialStory(
            id = "story_cotton_en",
            title = "Cotton and the Quiet Forest",
            text = builtInStoryDefaultText("story_cotton_en")!!,
            language = StoryLanguage.EN,
            durationMinutes = 10,
            enabledVoiceIds = allVoices,
            isAudioReady = true,
            motif = IllustrationMotif.SILVER_BUNNY
        )
    )
}

internal fun initialPlaylists(): List<Playlist> = listOf(
    Playlist(
        id = "playlist_bedtime",
        titleFa = "لالایی‌های امشب",
        titleEn = "Tonight's Bedtime",
        entries = listOf(
            PlaylistEntry(storyId = "story_bunny", voiceId = "voice_dad"),
            PlaylistEntry(storyId = "story_bear", voiceId = "voice_mom"),
            PlaylistEntry(storyId = "story_cotton_en", voiceId = "voice_dad")
        )
    ),
    Playlist(
        id = "playlist_short",
        titleFa = "قصه‌های کوتاه خواب",
        titleEn = "Short Nap Stories",
        entries = listOf(
            PlaylistEntry(storyId = "story_lullaby", voiceId = "voice_dad"),
            PlaylistEntry(storyId = "story_cotton_en", voiceId = "voice_mom")
        )
    )
)

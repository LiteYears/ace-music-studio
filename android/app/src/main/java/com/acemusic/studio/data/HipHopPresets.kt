package com.acemusic.studio.data

/**
 * Rich, searchable Hip-Hop Beat Studio building blocks and curated recipes.
 * Covering subgenres, drums, bass/808s, instruments, sound combinations,
 * effect chains, mixing styles, moods, and descriptive creative keywords.
 */
enum class BeatBlockCategory(val label: String, val shortLabel: String) {
    SUBGENRE("Subgenres", "Genre"),
    DRUMS("Drums & Groove", "Drums"),
    BASS("Bass & 808", "808/Bass"),
    INSTRUMENT("Instruments", "Instr."),
    COMBO("Sound Combos", "Combos"),
    EFFECT("Effect Chains", "FX"),
    MIX("Mixing Styles", "Mix"),
    MOOD("Moods", "Mood"),
    KEYWORD("Creative Keywords", "Vibe")
}

data class BeatBuildingBlock(
    val id: String,
    val label: String,
    val promptPhrase: String,
    val category: BeatBlockCategory,
    val tags: List<String> = emptyList(),
    val suggestedBpm: Int? = null
)

data class HipHopPreset(
    val id: String,
    val title: String,
    val subgenre: String,
    val bpm: Int,
    val key: String,
    val durationSec: Int,
    val mood: String,
    val caption: String,
    val accentIndex: Int = 0 // 0=coral, 1=gold, 2=emerald/slate, 3=crimson
)

object HipHopStudioData {

    val blocks: List<BeatBuildingBlock> = listOf(
        // ---- SUBGENRES (24) ----
        BeatBuildingBlock("sg-boombap", "90s Boom Bap", "90s East Coast boom bap hip-hop beat", BeatBlockCategory.SUBGENRE, listOf("classic", "golden era", "nyc", "old school"), 90),
        BeatBuildingBlock("sg-trap", "Modern Trap", "modern trap instrumental", BeatBlockCategory.SUBGENRE, listOf("atlanta", "hard", "808"), 140),
        BeatBuildingBlock("sg-darktrap", "Dark Trap", "dark cinematic trap beat", BeatBlockCategory.SUBGENRE, listOf("menacing", "evil", "minor", "heavy"), 138),
        BeatBuildingBlock("sg-melodictrap", "Melodic Trap", "melodic emotional trap beat", BeatBlockCategory.SUBGENRE, listOf("sad", "guitar", "piano", "singing"), 134),
        BeatBuildingBlock("sg-ukdrill", "UK Drill", "UK drill instrumental", BeatBlockCategory.SUBGENRE, listOf("london", "sliding", "aggressive"), 142),
        BeatBuildingBlock("sg-nydrill", "NY Drill", "Brooklyn NY drill beat", BeatBlockCategory.SUBGENRE, listOf("nyc", "sample", "heavy"), 144),
        BeatBuildingBlock("sg-chicagodrill", "Chicago Drill", "early Chicago drill beat", BeatBlockCategory.SUBGENRE, listOf("raw", "brass", "dark"), 136),
        BeatBuildingBlock("sg-lofi", "Lo-Fi Hip-Hop", "warm dusty lo-fi hip-hop chillhop beat", BeatBlockCategory.SUBGENRE, listOf("study", "chill", "cozy", "vinyl"), 82),
        BeatBuildingBlock("sg-jazzrap", "Jazz Rap", "soulful jazz rap instrumental", BeatBlockCategory.SUBGENRE, listOf("smooth", "rhodes", "sax", "90s"), 88),
        BeatBuildingBlock("sg-gfunk", "West Coast G-Funk", "West Coast G-funk hip-hop beat", BeatBlockCategory.SUBGENRE, listOf("california", "la", "whine", "bounce"), 96),
        BeatBuildingBlock("sg-phonk", "Memphis Phonk", "lo-fi Memphis phonk beat", BeatBlockCategory.SUBGENRE, listOf("cowbell", "memphis", "dark", "tape"), 130),
        BeatBuildingBlock("sg-driftphonk", "Drift Phonk", "aggressive drift phonk beat", BeatBlockCategory.SUBGENRE, listOf("cowbell", "distorted", "fast", "car"), 128),
        BeatBuildingBlock("sg-cloud", "Cloud Rap", "ethereal cloud rap instrumental", BeatBlockCategory.SUBGENRE, listOf("dreamy", "ambient", "reverb", "hazy"), 122),
        BeatBuildingBlock("sg-pluggnb", "Pluggnb", "dreamy pluggnb beat", BeatBlockCategory.SUBGENRE, listOf("shiny", "bells", "rnb", "smooth"), 136),
        BeatBuildingBlock("sg-rage", "Rage / Hypertrap", "futuristic rage hypertrap beat", BeatBlockCategory.SUBGENRE, listOf("synth", "saw", "aggressive", "mosh"), 150),
        BeatBuildingBlock("sg-detroit", "Detroit / Flint", "bouncy Detroit Flint rap beat", BeatBlockCategory.SUBGENRE, listOf("fast", "piano", "punchy", "midwest"), 160),
        BeatBuildingBlock("sg-neosoul", "Neo-Soul Hip-Hop", "warm neo-soul hip-hop beat", BeatBlockCategory.SUBGENRE, listOf("dilla", "rhodes", "pocket", "warm"), 86),
        BeatBuildingBlock("sg-trapsoul", "Trap Soul", "late-night R&B trap soul beat", BeatBlockCategory.SUBGENRE, listOf("moody", "filtered", "smooth", "vocals"), 118),
        BeatBuildingBlock("sg-industrial", "Industrial Hip-Hop", "raw industrial experimental hip-hop beat", BeatBlockCategory.SUBGENRE, listOf("distorted", "metallic", "noise", "harsh"), 112),
        BeatBuildingBlock("sg-afrotrap", "Afrobeat Trap", "Afrobeat trap fusion beat", BeatBlockCategory.SUBGENRE, listOf("percussive", "summer", "dance", "bounce"), 108),
        BeatBuildingBlock("sg-southern", "Southern Crunk", "heavy southern crunk bounce beat", BeatBlockCategory.SUBGENRE, listOf("club", "chant", "brass", "sub"), 102),
        BeatBuildingBlock("sg-grimy", "Grimy Underground", "grimy underground hip-hop beat", BeatBlockCategory.SUBGENRE, listOf("raw", "dusty", "street", "boom bap"), 85),
        BeatBuildingBlock("sg-grime", "UK Grime", "sharp UK grime 140 instrumental", BeatBlockCategory.SUBGENRE, listOf("london", "square", "skippy", "energy"), 140),
        BeatBuildingBlock("sg-latin", "Latin Trap", "atmospheric Latin trap beat", BeatBlockCategory.SUBGENRE, listOf("guitar", "moody", "slow", "bounce"), 126),

        // ---- DRUMS & GROOVE (18) ----
        BeatBuildingBlock("dr-sp1200", "SP-1200 Crunchy", "crunchy 12-bit SP-1200 boom bap drums", BeatBlockCategory.DRUMS, listOf("vintage", "gritty", "90s", "sampler")),
        BeatBuildingBlock("dr-mpc", "MPC 3000 Swing", "swung MPC 3000 drum pocket", BeatBlockCategory.DRUMS, listOf("groove", "dilla", "humanized")),
        BeatBuildingBlock("dr-tr808", "Crisp TR-808", "crisp TR-808 drum kit", BeatBlockCategory.DRUMS, listOf("classic", "trap", "electronic")),
        BeatBuildingBlock("dr-triplets", "Triplet Hi-Hats", "rapid rolling triplet hi-hats", BeatBlockCategory.DRUMS, listOf("trap", "rolls", "fast", "ticks")),
        BeatBuildingBlock("dr-drillhat", "Skippy Drill Hats", "syncopated counter-bounce drill hi-hats", BeatBlockCategory.DRUMS, listOf("uk", "ny", "triplet", "glide")),
        BeatBuildingBlock("dr-drillsnare", "Delayed Drill Snare", "snappy off-beat drill snare", BeatBlockCategory.DRUMS, listOf("uk", "sharp", "crack")),
        BeatBuildingBlock("dr-punchkick", "Punchy Thump Kick", "hard-hitting punchy kick drum", BeatBlockCategory.DRUMS, listOf("knock", "chest", "tight")),
        BeatBuildingBlock("dr-distkick", "Distorted Kick", "saturated clipping distortion kick", BeatBlockCategory.DRUMS, listOf("rage", "phonk", "heavy")),
        BeatBuildingBlock("dr-rimshot", "Tight Rimshot", "crisp woody snare rimshot", BeatBlockCategory.DRUMS, listOf("clean", "minimal", "afro", "lofi")),
        BeatBuildingBlock("dr-claplayer", "Stacked Claps", "layered crisp handclaps and snaps", BeatBlockCategory.DRUMS, listOf("wide", "bounce", "trap")),
        BeatBuildingBlock("dr-breakbeat", "Chopped Breakbeat", "chopped acoustic funk breakbeat", BeatBlockCategory.DRUMS, listOf("vinyl", "sample", "live", "organic")),
        BeatBuildingBlock("dr-brushsnare", "Brushed Jazz Snare", "soft brushed jazz snare", BeatBlockCategory.DRUMS, listOf("lofi", "smooth", "lounge")),
        BeatBuildingBlock("dr-ghost", "Ghost Note Pocket", "subtle snare ghost notes and shuffled hats", BeatBlockCategory.DRUMS, listOf("groove", "live", "bounce")),
        BeatBuildingBlock("dr-cowbell", "Phonk Cowbell", "driving Memphis metallic cowbell rhythm", BeatBlockCategory.DRUMS, listOf("drift", "808", "hook")),
        BeatBuildingBlock("dr-openhat", "Sizzling Open Hats", "accented sizzling open hi-hats", BeatBlockCategory.DRUMS, listOf("drive", "downbeat", "sharp")),
        BeatBuildingBlock("dr-afroperc", "Afro Percussion", "syncopated conga, shaker, and woodblock percussion", BeatBlockCategory.DRUMS, listOf("tribal", "groove", "organic")),
        BeatBuildingBlock("dr-halftime", "Half-Time Feel", "heavy half-time drum cadence", BeatBlockCategory.DRUMS, listOf("slow", "weight", "massive")),
        BeatBuildingBlock("dr-doubletime", "Double-Time Bounce", "energetic double-time hi-hat cadence", BeatBlockCategory.DRUMS, listOf("fast", "hype", "detroit")),

        // ---- BASS & 808 (12) ----
        BeatBuildingBlock("bs-deepsub", "Deep Sub 808", "deep warm sub 808 bassline", BeatBlockCategory.BASS, listOf("low", "clean", "rumble")),
        BeatBuildingBlock("bs-slide808", "Sliding Drill 808", "heavy portamento sliding 808 bass", BeatBlockCategory.BASS, listOf("glide", "pitch", "uk", "ny")),
        BeatBuildingBlock("bs-spinz", "Spinz-Style 808", "punchy sustained Spinz-style 808", BeatBlockCategory.BASS, listOf("trap", "knock", "atlanta")),
        BeatBuildingBlock("bs-zay", "Short Zay 808", "tight percussive clipped 808 bass", BeatBlockCategory.BASS, listOf("bounce", "sharp", "modern")),
        BeatBuildingBlock("bs-dist808", "Overdriven 808", "aggressively distorted clipping 808", BeatBlockCategory.BASS, listOf("phonk", "rage", "crunch")),
        BeatBuildingBlock("bs-moog", "Moog Synth Bass", "thick analog Moog bassline", BeatBlockCategory.BASS, listOf("gfunk", "warm", "fat")),
        BeatBuildingBlock("bs-upright", "Upright Bass", "plucked acoustic upright jazz bass", BeatBlockCategory.BASS, listOf("boombap", "jazz", "warm")),
        BeatBuildingBlock("bs-fretless", "Fretless Bass", "smooth gliding fretless electric bass", BeatBlockCategory.BASS, listOf("soul", "groove", "round")),
        BeatBuildingBlock("bs-slap", "Funky Slap Bass", "tight groovy slap bass", BeatBlockCategory.BASS, listOf("west coast", "retro", "bounce")),
        BeatBuildingBlock("bs-reese", "Dark Reese Bass", "detuned stereo Reese sub bass", BeatBlockCategory.BASS, listOf("cinematic", "dark", "moody")),
        BeatBuildingBlock("bs-sineworm", "West Coast Worm Bass", "bouncy analog sine bass groove", BeatBlockCategory.BASS, listOf("la", "gfunk", "classic")),
        BeatBuildingBlock("bs-plugg", "Bouncy Plugg Bass", "short melodic stereo sub bass", BeatBlockCategory.BASS, listOf("pluggnb", "soft", "clean")),

        // ---- INSTRUMENTS & MELODIES (24) ----
        BeatBuildingBlock("in-rhodes", "Warm Rhodes", "mellow Fender Rhodes electric piano chords", BeatBlockCategory.INSTRUMENT, listOf("jazz", "soul", "lofi", "keys")),
        BeatBuildingBlock("in-dustypiano", "Dusty Vinyl Piano", "warm detuned upright vinyl piano loop", BeatBlockCategory.INSTRUMENT, listOf("boombap", "sad", "nostalgic")),
        BeatBuildingBlock("in-darkpiano", "Dark Minor Piano", "sparse haunting minor-key grand piano", BeatBlockCategory.INSTRUMENT, listOf("trap", "drill", "emotional")),
        BeatBuildingBlock("in-detroitpiano", "Detroit Piano Riff", "fast percussive high-register piano melody", BeatBlockCategory.INSTRUMENT, listOf("flint", "bouncy", "aggressive")),
        BeatBuildingBlock("in-brass", "Brass Stabs", "commanding cinematic horn brass stabs", BeatBlockCategory.INSTRUMENT, listOf("anthem", "epic", "southern")),
        BeatBuildingBlock("in-trumpet", "Muted Trumpet", "smoky muted jazz trumpet phrases", BeatBlockCategory.INSTRUMENT, listOf("noir", "90s", "midnight")),
        BeatBuildingBlock("in-sax", "Soulful Saxophone", "expressive saxophone melody", BeatBlockCategory.INSTRUMENT, listOf("jazz", "smooth", "lounge")),
        BeatBuildingBlock("in-strings", "Cinematic Strings", "dramatic minor orchestral string ostinato", BeatBlockCategory.INSTRUMENT, listOf("epic", "drill", "tension")),
        BeatBuildingBlock("in-violin", "Staccato Violin", "sharp tense pizzicato and staccato violins", BeatBlockCategory.INSTRUMENT, listOf("dark", "classical", "trap")),
        BeatBuildingBlock("in-choir", "Haunting Choir", "ethereal dark gothic choir chops", BeatBlockCategory.INSTRUMENT, listOf("drill", "epic", "ominous")),
        BeatBuildingBlock("in-gospel", "Gospel Vocal Chops", "chopped soulful gospel choir sample", BeatBlockCategory.INSTRUMENT, listOf("uplifting", "kanye", "warm")),
        BeatBuildingBlock("in-vocalchop", "Airy Vocal Chops", "pitch-shifted atmospheric vocal chops", BeatBlockCategory.INSTRUMENT, listOf("melodic", "trapsoul", "modern")),
        BeatBuildingBlock("in-nylonguitar", "Nylon Guitar", "fingerpicked nylon-string acoustic guitar", BeatBlockCategory.INSTRUMENT, listOf("latin", "melodic", "intimate")),
        BeatBuildingBlock("in-elecguitar", "Clean Electric Guitar", "reverb-soaked electric guitar arpeggio", BeatBlockCategory.INSTRUMENT, listOf("emo", "melodic", "sad")),
        BeatBuildingBlock("in-wahguitar", "Funk Wah Guitar", "muted rhythmic wah-wah guitar licks", BeatBlockCategory.INSTRUMENT, listOf("gfunk", "70s", "soul")),
        BeatBuildingBlock("in-flute", "Wooden Flute", "hypnotic airy ethnic flute lead", BeatBlockCategory.INSTRUMENT, listOf("trap", "mystic", "bounce")),
        BeatBuildingBlock("in-bells", "Crystal Bell Lead", "shimmering high-register bell melody", BeatBlockCategory.INSTRUMENT, listOf("pluggnb", "trap", "icy")),
        BeatBuildingBlock("in-musicbox", "Eerie Music Box", "delicate haunted music box motif", BeatBlockCategory.INSTRUMENT, listOf("horror", "dark", "loop")),
        BeatBuildingBlock("in-harp", "Dark Harp", "cascading minor orchestral harp plucks", BeatBlockCategory.INSTRUMENT, listOf("luxury", "trap", "drill")),
        BeatBuildingBlock("in-koto", "Koto Pluck", "crisp Japanese koto plucked strings", BeatBlockCategory.INSTRUMENT, listOf("exotic", "bounce", "minimal")),
        BeatBuildingBlock("in-kalimba", "Warm Kalimba", "organic wooden kalimba melody", BeatBlockCategory.INSTRUMENT, listOf("afro", "lofi", "chill")),
        BeatBuildingBlock("in-gfunksynth", "G-Funk Lead Synth", "smooth portamento high analog sine synth lead", BeatBlockCategory.INSTRUMENT, listOf("whine", "west coast", "90s")),
        BeatBuildingBlock("in-junopad", "Analog Juno Pad", "wide shimmering Juno-106 chorus pads", BeatBlockCategory.INSTRUMENT, listOf("cloud", "dreamy", "retro")),
        BeatBuildingBlock("in-ragesynth", "Detuned Rage Saw", "massive detuned supersaw synth lead", BeatBlockCategory.INSTRUMENT, listOf("hypertrap", "energy", "synth")),

        // ---- SOUND COMBINATIONS (16) ----
        BeatBuildingBlock("cb-1", "808 + Rhodes + Vinyl", "deep 808 sub bass paired with dusty Rhodes chords and soft vinyl crackle", BeatBlockCategory.COMBO, listOf("lofi", "chill", "trap", "warm")),
        BeatBuildingBlock("cb-2", "Sliding 808 + Choir", "sliding UK drill 808s layered under haunting gothic choir swells", BeatBlockCategory.COMBO, listOf("drill", "dark", "epic")),
        BeatBuildingBlock("cb-3", "SP-1200 + Upright + Trumpet", "SP-1200 crunchy boom bap drums with walking upright bass and muted trumpet", BeatBlockCategory.COMBO, listOf("jazz", "90s", "boombap")),
        BeatBuildingBlock("cb-4", "Cowbell + Dist. 808 + Tape", "metallic phonk cowbell hook over distorted 808s and worn cassette hiss", BeatBlockCategory.COMBO, listOf("phonk", "drift", "memphis")),
        BeatBuildingBlock("cb-5", "Guitar + Melodic 808 + Chops", "fingerpicked acoustic guitar blended with gliding 808s and airy vocal chops", BeatBlockCategory.COMBO, listOf("melodic", "emotional", "trap")),
        BeatBuildingBlock("cb-6", "Brass + Triplets + Sub", "heroic brass horn stabs over rapid triplet hi-hats and heavy sub drops", BeatBlockCategory.COMBO, listOf("anthem", "hype", "trap")),
        BeatBuildingBlock("cb-7", "G-Funk Lead + Talkbox + Slap", "high portamento G-funk synth lead with groovy slap bass and clap bounce", BeatBlockCategory.COMBO, listOf("west coast", "la", "summer")),
        BeatBuildingBlock("cb-8", "Gospel Chops + Boom Bap", "chopped soulful gospel choir layered over punchy MPC boom bap drums", BeatBlockCategory.COMBO, listOf("soul", "uplifting", "classic")),
        BeatBuildingBlock("cb-9", "Rage Saw + Clipped 808", "wide detuned hypertrap supersaw chords driving an overdriven clipping 808", BeatBlockCategory.COMBO, listOf("rage", "festival", "intense")),
        BeatBuildingBlock("cb-10", "Strings + Drill Snare + Piano", "tense cinematic string stabs, minor grand piano, and skippy drill snares", BeatBlockCategory.COMBO, listOf("ny drill", "cinematic", "dark")),
        BeatBuildingBlock("cb-11", "Flute + Zay 808 + Shaker", "hypnotic wooden flute riff paired with tight Zay 808s and percussive shakers", BeatBlockCategory.COMBO, listOf("modern", "bounce", "catchy")),
        BeatBuildingBlock("cb-12", "Juno Pads + Bell Lead", "shimmering analog Juno chorus pads topped with crystalline pluggnb bells", BeatBlockCategory.COMBO, listOf("pluggnb", "cloud", "dreamy")),
        BeatBuildingBlock("cb-13", "Kalimba + Rimshot + Sub", "warm kalimba plucks with crisp Afro rimshot bounce and round sub bass", BeatBlockCategory.COMBO, listOf("afro", "summer", "groove")),
        BeatBuildingBlock("cb-14", "Music Box + Harp + Sub", "eerie music box ticks woven with dark harp arpeggios and deep sub swells", BeatBlockCategory.COMBO, listOf("horror", "suspense", "minimal")),
        BeatBuildingBlock("cb-15", "Wah Guitar + Rhodes + Break", "rhythmic funk wah guitar, Rhodes stabs, and chopped vintage drum break", BeatBlockCategory.COMBO, listOf("70s", "groove", "classic")),
        BeatBuildingBlock("cb-16", "Detroit Piano + Double Kick", "urgent staccato Detroit piano loop over rapid double-time kicks and claps", BeatBlockCategory.COMBO, listOf("flint", "fast", "raw")),

        // ---- EFFECT CHAINS (18) ----
        BeatBuildingBlock("fx-sidechain", "Sidechain Pump", "pumping kick-triggered sidechain compression", BeatBlockCategory.EFFECT, listOf("duck", "bounce", "glue")),
        BeatBuildingBlock("fx-tape", "Analog Tape Sat.", "warm analog tape saturation and subtle wow flutter", BeatBlockCategory.EFFECT, listOf("vintage", "lofi", "warm")),
        BeatBuildingBlock("fx-bitcrush", "12-Bit Grit", "vintage 12-bit sampler bitcrush grit", BeatBlockCategory.EFFECT, listOf("sp1200", "crunch", "old school")),
        BeatBuildingBlock("fx-vinyl", "Vinyl Crackle", "organic vinyl record crackle and dust texture", BeatBlockCategory.EFFECT, listOf("nostalgic", "lofi", "boombap")),
        BeatBuildingBlock("fx-plate", "Plate Reverb", "lush dark plate reverb tails", BeatBlockCategory.EFFECT, listOf("space", "depth", "snare")),
        BeatBuildingBlock("fx-slap", "Tape Slapback", "subtle analog tape slapback delay", BeatBlockCategory.EFFECT, listOf("echo", "groove", "classic")),
        BeatBuildingBlock("fx-halftimefx", "Half-Time Gross Beat", "moody half-time slowed melody processing", BeatBlockCategory.EFFECT, listOf("dark", "trap", "pitch")),
        BeatBuildingBlock("fx-pitchvocal", "Pitch-Shifted Chops", "formant pitch-shifted micro vocal chops", BeatBlockCategory.EFFECT, listOf("sample", "soul", "modern")),
        BeatBuildingBlock("fx-lowpass", "Low-Pass Filter Sweep", "warm resonant low-pass filter sweep", BeatBlockCategory.EFFECT, listOf("underwater", "intro", "trapsoul")),
        BeatBuildingBlock("fx-parcomp", "Parallel Drum Comp.", "aggressive parallel drum bus compression", BeatBlockCategory.EFFECT, listOf("punch", "knock", "heavy")),
        BeatBuildingBlock("fx-chorus", "Stereo Chorus", "lush wide analog stereo chorus shimmer", BeatBlockCategory.EFFECT, listOf("dreamy", "pads", "pluggnb")),
        BeatBuildingBlock("fx-spring", "Spring Reverb", "gritty vintage spring reverb wash", BeatBlockCategory.EFFECT, listOf("dub", "raw", "guitar")),
        BeatBuildingBlock("fx-softclip", "Soft Clipper Bus", "hard-hitting soft-clipped master bus crunch", BeatBlockCategory.EFFECT, listOf("loud", "trap", "808")),
        BeatBuildingBlock("fx-subexciter", "Sub-Harmonic Exciter", "rich sub-harmonic low-end saturation", BeatBlockCategory.EFFECT, listOf("bass", "warm", "phone")),
        BeatBuildingBlock("fx-reverse", "Reverse Swells", "haunting reversed melody transition swells", BeatBlockCategory.EFFECT, listOf("drop", "cinematic", "intro")),
        BeatBuildingBlock("fx-cassette", "Cassette Wobble", "lo-fi cassette pitch warble and hiss", BeatBlockCategory.EFFECT, listOf("phonk", "lofi", "nostalgic")),
        BeatBuildingBlock("fx-delaythrow", "Ping-Pong Delay", "rhythmic stereo ping-pong delay throws", BeatBlockCategory.EFFECT, listOf("space", "wide", "bounce")),
        BeatBuildingBlock("fx-transient", "Transient Snap", "sharp transient shaping for crisp drum attack", BeatBlockCategory.EFFECT, listOf("tight", "clear", "punch")),

        // ---- MIXING STYLES (12) ----
        BeatBuildingBlock("mx-analog", "Punchy Analog Master", "punchy warm analog-console master", BeatBlockCategory.MIX, listOf("balanced", "pro", "studio")),
        BeatBuildingBlock("mx-cassette", "Warm Cassette Glue", "warm glued cassette mix with soft transients", BeatBlockCategory.MIX, listOf("lofi", "vintage", "cozy")),
        BeatBuildingBlock("mx-radio", "Crisp Radio-Ready", "crisp polished modern radio-ready mix", BeatBlockCategory.MIX, listOf("clean", "bright", "loud")),
        BeatBuildingBlock("mx-wide", "Wide Modern Stereo", "expansive wide stereo field with centered sub", BeatBlockCategory.MIX, listOf("immersive", "headphones", "trap")),
        BeatBuildingBlock("mx-raw", "Raw Underground", "raw gritty underground unpolished mix", BeatBlockCategory.MIX, listOf("street", "dirty", "authentic")),
        BeatBuildingBlock("mx-club", "Sub-Heavy Club Mix", "massive sub-heavy club-system mix", BeatBlockCategory.MIX, listOf("bass", "loud", "car")),
        BeatBuildingBlock("mx-pocket", "Dry Tight Pocket", "dry intimate tight-pocket mix with zero mud", BeatBlockCategory.MIX, listOf("boombap", "minimal", "clean")),
        BeatBuildingBlock("mx-rolled", "Dusty Rolled-Off Highs", "warm rolled-off high frequencies and soft mids", BeatBlockCategory.MIX, listOf("lofi", "sleep", "study")),
        BeatBuildingBlock("mx-vocalspace", "Vocal-Ready Headroom", "open midrange carved with room for vocals", BeatBlockCategory.MIX, listOf("rapper", "type beat", "clean")),
        BeatBuildingBlock("mx-cinematic", "Cavernous Cinematic", "deep cinematic front-to-back reverb staging", BeatBlockCategory.MIX, listOf("film", "dark", "epic")),
        BeatBuildingBlock("mx-blownout", "Blown-Out Tape", "loud heavily driven blown-out tape mix", BeatBlockCategory.MIX, listOf("phonk", "rage", "distorted")),
        BeatBuildingBlock("mx-minimal", "Sparse Clean Mix", "minimal spacious arrangement with crisp separation", BeatBlockCategory.MIX, listOf("modern", "bouncy", "air")),

        // ---- MOODS (16) ----
        BeatBuildingBlock("md-dark", "Dark & Menacing", "dark menacing atmosphere", BeatBlockCategory.MOOD, listOf("evil", "tense", "street")),
        BeatBuildingBlock("md-midnight", "Nostalgic Midnight", "nostalgic late-night midnight mood", BeatBlockCategory.MOOD, listOf("city", "rain", "reflective")),
        BeatBuildingBlock("md-triumph", "Triumphant Anthem", "triumphant victorious anthem energy", BeatBlockCategory.MOOD, listOf("epic", "boss", "win")),
        BeatBuildingBlock("md-hazy", "Hazy & Dreamy", "hazy dreamy floating vibe", BeatBlockCategory.MOOD, listOf("cloud", "smoke", "chill")),
        BeatBuildingBlock("md-hype", "Energetic Hype", "high-energy explosive hype mood", BeatBlockCategory.MOOD, listOf("gym", "club", "turn up")),
        BeatBuildingBlock("md-introspect", "Introspective Chill", "introspective mellow storytelling vibe", BeatBlockCategory.MOOD, listOf("deep", "calm", "lyrics")),
        BeatBuildingBlock("md-gritty", "Gritty Street", "gritty raw concrete street energy", BeatBlockCategory.MOOD, listOf("nyc", "tough", "real")),
        BeatBuildingBlock("md-euphoric", "Euphoric Bounce", "uplifting euphoric bouncy groove", BeatBlockCategory.MOOD, listOf("happy", "bright", "dance")),
        BeatBuildingBlock("md-rain", "Melancholic Rain", "melancholic rainy-window emotional mood", BeatBlockCategory.MOOD, listOf("sad", "heartbreak", "blue")),
        BeatBuildingBlock("md-hypnotic", "Hypnotic Trance", "hypnotic repetitive head-nodding vibe", BeatBlockCategory.MOOD, listOf("loop", "focus", "minimal")),
        BeatBuildingBlock("md-rebel", "Rebellious Raw", "rebellious defiant underground energy", BeatBlockCategory.MOOD, listOf("punk", "loud", "rage")),
        BeatBuildingBlock("md-luxury", "Luxurious Smooth", "luxurious sleek champagne-lounge mood", BeatBlockCategory.MOOD, listOf("rich", "smooth", "clean")),
        BeatBuildingBlock("md-eerie", "Eerie Suspense", "eerie suspenseful thriller atmosphere", BeatBlockCategory.MOOD, listOf("horror", "creepy", "cinematic")),
        BeatBuildingBlock("md-sunny", "Sunny West Coast", "warm sunny palm-tree cruising mood", BeatBlockCategory.MOOD, listOf("summer", "la", "feel good")),
        BeatBuildingBlock("md-aggressive", "Aggressive Rage", "intense aggressive adrenaline energy", BeatBlockCategory.MOOD, listOf("hard", "workout", "mosh")),
        BeatBuildingBlock("md-drive", "Late-Night Drive", "smooth cruising late-night highway vibe", BeatBlockCategory.MOOD, listOf("car", "neon", "chill")),

        // ---- CREATIVE KEYWORDS (20) ----
        BeatBuildingBlock("kw-swung", "Swung Triplets", "swung triplet groove", BeatBlockCategory.KEYWORD, listOf("bounce", "feel")),
        BeatBuildingBlock("kw-offgrid", "Off-Grid Dilla Feel", "off-grid unquantized human swing", BeatBlockCategory.KEYWORD, listOf("dilla", "drunk", "groove")),
        BeatBuildingBlock("kw-pocket", "Head-Nodding Pocket", "effortless head-nodding pocket bounce", BeatBlockCategory.KEYWORD, listOf("neck", "groove")),
        BeatBuildingBlock("kw-drop", "Hard-Hitting Drop", "dramatic tension into a hard-hitting beat drop", BeatBlockCategory.KEYWORD, listOf("intro", "energy")),
        BeatBuildingBlock("kw-switch", "Beat Switch", "dynamic mid-track beat switch", BeatBlockCategory.KEYWORD, listOf("evolve", "arrangement")),
        BeatBuildingBlock("kw-loop", "Hypnotic Loop", "memorable hypnotic 4-bar loop", BeatBlockCategory.KEYWORD, listOf("catchy", "repeat")),
        BeatBuildingBlock("kw-sparse", "Sparse Arrangement", "sparse stripped-back arrangement leaving vocal room", BeatBlockCategory.KEYWORD, listOf("minimal", "clean")),
        BeatBuildingBlock("kw-counter", "Counter-Melody", "intricate weaving counter-melody", BeatBlockCategory.KEYWORD, listOf("rich", "layers")),
        BeatBuildingBlock("kw-tension", "Rising Tension", "slow-building cinematic tension and release", BeatBlockCategory.KEYWORD, listOf("epic", "build")),
        BeatBuildingBlock("kw-chop", "Choppy Sample Edits", "creative choppy micro-sampled edits", BeatBlockCategory.KEYWORD, listOf("mpc", "flip")),
        BeatBuildingBlock("kw-drift", "Warm Analog Drift", "subtle organic pitch drift and warmth", BeatBlockCategory.KEYWORD, listOf("tape", "human")),
        BeatBuildingBlock("kw-heavy", "Heavy Low End", "chest-thumping authoritative low end", BeatBlockCategory.KEYWORD, listOf("sub", "bass")),
        BeatBuildingBlock("kw-intro", "Atmospheric Intro", "moody filtered atmospheric intro", BeatBlockCategory.KEYWORD, listOf("hook", "start")),
        BeatBuildingBlock("kw-callresp", "Call & Response", "rhythmic call-and-response melody phrasing", BeatBlockCategory.KEYWORD, listOf("hook", "groove")),
        BeatBuildingBlock("kw-bounce", "Infectious Bounce", "infectious syncopated bounce", BeatBlockCategory.KEYWORD, listOf("dance", "club")),
        BeatBuildingBlock("kw-soulful", "Soul-Stirring Flip", "emotional soul-stirring sample flip", BeatBlockCategory.KEYWORD, listOf("vintage", "deep")),
        BeatBuildingBlock("kw-relentless", "Relentless Energy", "relentless driving forward momentum", BeatBlockCategory.KEYWORD, listOf("fast", "energy")),
        BeatBuildingBlock("kw-crisp", "Razor-Crisp Top End", "silky razor-crisp hi-hat top end", BeatBlockCategory.KEYWORD, listOf("polish", "bright")),
        BeatBuildingBlock("kw-noir", "Film Noir Texture", "smoky late-night film noir atmosphere", BeatBlockCategory.KEYWORD, listOf("jazz", "dark")),
        BeatBuildingBlock("kw-anthem", "Arena Hook", "stadium-sized unforgettable hook", BeatBlockCategory.KEYWORD, listOf("big", "chorus"))
    )

    val presets: List<HipHopPreset> = listOf(
        HipHopPreset(
            id = "hp-concrete-gold",
            title = "Concrete & Gold",
            subgenre = "90s Boom Bap",
            bpm = 90,
            key = "A minor",
            durationSec = 90,
            mood = "Gritty Nostalgia",
            caption = "90s East Coast boom bap hip-hop beat, crunchy 12-bit SP-1200 boom bap drums, upright acoustic jazz bass, warm detuned vinyl piano loop, smoky muted jazz trumpet phrases, organic vinyl record crackle, warm analog tape saturation, off-grid unquantized human swing, vocal-ready headroom, nostalgic late-night midnight mood, 90 BPM",
            accentIndex = 1
        ),
        HipHopPreset(
            id = "hp-obsidian-drill",
            title = "Obsidian Skyline",
            subgenre = "UK Drill",
            bpm = 142,
            key = "F# minor",
            durationSec = 90,
            mood = "Dark & Menacing",
            caption = "UK drill instrumental, syncopated counter-bounce drill hi-hats, snappy off-beat drill snare, heavy portamento sliding 808 bass, ethereal dark gothic choir chops, sparse haunting minor-key grand piano, dramatic tension into a hard-hitting beat drop, dark plate reverb tails, wide modern stereo mix, dark menacing atmosphere, 142 BPM",
            accentIndex = 0
        ),
        HipHopPreset(
            id = "hp-midnight-velvet",
            title = "Midnight Velvet",
            subgenre = "Lo-Fi Hip-Hop",
            bpm = 82,
            key = "Eb major",
            durationSec = 120,
            mood = "Introspective Chill",
            caption = "Warm dusty lo-fi hip-hop chillhop beat, soft brushed jazz snare, swung MPC 3000 drum pocket, mellow Fender Rhodes electric piano chords, organic vinyl record crackle and dust texture, lo-fi cassette pitch warble and hiss, deep warm sub 808, rolled-off high frequencies, cozy late-night study vibe, 82 BPM",
            accentIndex = 2
        ),
        HipHopPreset(
            id = "hp-nitro-drift",
            title = "Nitro Drift",
            subgenre = "Memphis Phonk",
            bpm = 130,
            key = "C minor",
            durationSec = 60,
            mood = "Aggressive Energy",
            caption = "Lo-fi Memphis phonk beat, driving Memphis metallic cowbell rhythm, aggressively distorted clipping 808 bass, saturated clipping distortion kick, worn cassette hiss and pitch wobble, hard-hitting soft-clipped master bus crunch, blown-out tape mix, relentless driving forward momentum, dark menacing energy, 130 BPM",
            accentIndex = 3
        ),
        HipHopPreset(
            id = "hp-amber-crown",
            title = "Amber Crown",
            subgenre = "Soulful Trap",
            bpm = 134,
            key = "D minor",
            durationSec = 120,
            mood = "Triumphant Anthem",
            caption = "Modern melodic trap instrumental, chopped soulful gospel choir sample, commanding cinematic horn brass stabs, punchy sustained Spinz-style 808, rapid rolling triplet hi-hats, lush dark plate reverb tails, punchy warm analog-console master, dynamic mid-track beat switch, triumphant victorious anthem energy, 134 BPM",
            accentIndex = 1
        ),
        HipHopPreset(
            id = "hp-pacific-sunset",
            title = "Pacific Sunset",
            subgenre = "West Coast G-Funk",
            bpm = 96,
            key = "G minor",
            durationSec = 90,
            mood = "Sunny Cruise",
            caption = "West Coast G-funk hip-hop beat, smooth portamento high analog sine synth lead, thick analog Moog bassline, layered crisp handclaps and snaps, muted rhythmic wah-wah guitar licks, warm analog tape saturation, punchy analog-console master, infectious syncopated bounce, warm sunny palm-tree cruising mood, 96 BPM",
            accentIndex = 0
        ),
        HipHopPreset(
            id = "hp-chrome-riot",
            title = "Chrome Riot",
            subgenre = "Rage / Hypertrap",
            bpm = 150,
            key = "E minor",
            durationSec = 60,
            mood = "Explosive Hype",
            caption = "Futuristic rage hypertrap beat, massive detuned supersaw synth lead, wide stereo chorus shimmer, aggressively distorted clipping 808, sizzling open hi-hats, hard-hitting punchy kick drum, hard-hitting soft-clipped master bus crunch, sub-heavy club-system mix, intense aggressive adrenaline energy, 150 BPM",
            accentIndex = 3
        ),
        HipHopPreset(
            id = "hp-glass-horizon",
            title = "Glass Horizon",
            subgenre = "Pluggnb",
            bpm = 136,
            key = "B major",
            durationSec = 90,
            mood = "Hazy & Dreamy",
            caption = "Dreamy pluggnb beat, shimmering high-register bell melody, wide shimmering Juno-106 chorus pads, bouncy melodic stereo sub bass, crisp TR-808 drum kit, rhythmic stereo ping-pong delay throws, expansive wide stereo field, sparse stripped-back arrangement, hazy dreamy floating vibe, 136 BPM",
            accentIndex = 2
        ),
        HipHopPreset(
            id = "hp-rain-on-brooklyn",
            title = "Rain on Fulton",
            subgenre = "NY Drill",
            bpm = 144,
            key = "C# minor",
            durationSec = 90,
            mood = "Gritty Cinema",
            caption = "Brooklyn NY drill beat, tense cinematic minor orchestral string ostinato, sliding drill 808 bass, syncopated counter-bounce drill hi-hats, pitch-shifted micro vocal chops, dramatic tension into a hard-hitting beat drop, cavernous front-to-back reverb staging, gritty raw concrete street energy, 144 BPM",
            accentIndex = 3
        ),
        HipHopPreset(
            id = "hp-neo-pocket",
            title = "Velvet Pocket",
            subgenre = "Neo-Soul Hip-Hop",
            bpm = 86,
            key = "Ab major",
            durationSec = 120,
            mood = "Luxurious Smooth",
            caption = "Warm neo-soul hip-hop beat, off-grid unquantized human swing, subtle snare ghost notes, smooth gliding fretless electric bass, mellow Fender Rhodes electric piano chords, expressive saxophone melody, pumping kick-triggered sidechain compression, warm glued cassette mix, effortless head-nodding pocket bounce, 86 BPM",
            accentIndex = 1
        ),
        HipHopPreset(
            id = "hp-desert-mirage",
            title = "Desert Mirage",
            subgenre = "Afrobeat Trap",
            bpm = 108,
            key = "A minor",
            durationSec = 90,
            mood = "Euphoric Bounce",
            caption = "Afrobeat trap fusion beat, warm wooden kalimba melody, hypnotic airy ethnic flute lead, syncopated conga, shaker, and woodblock percussion, crisp woody snare rimshot, deep warm sub 808 bassline, crisp polished modern radio-ready mix, infectious syncopated bounce, uplifting euphoric groove, 108 BPM",
            accentIndex = 2
        ),
        HipHopPreset(
            id = "hp-late-call",
            title = "3AM Voicemail",
            subgenre = "Trap Soul",
            bpm = 118,
            key = "Bb minor",
            durationSec = 120,
            mood = "Melancholic Rain",
            caption = "Late-night R&B trap soul beat, warm resonant low-pass filter sweep, reverb-soaked electric guitar arpeggio, pitch-shifted atmospheric vocal chops, deep warm sub 808 bassline, tight crisp rimshot and rolling hi-hat accents, vocal-ready headroom, melancholic rainy-window emotional mood, 118 BPM",
            accentIndex = 0
        )
    )

    fun isBlockActive(caption: String, block: BeatBuildingBlock): Boolean {
        return caption.contains(block.promptPhrase, ignoreCase = true)
    }

    fun toggleBlockInCaption(caption: String, block: BeatBuildingBlock): String {
        val current = caption.trim()
        if (isBlockActive(current, block)) {
            val regex = Regex(
                "(?i)(?:,\\s*)?${Regex.escape(block.promptPhrase)}(?:\\s*,)?"
            )
            val cleaned = current.replace(regex) { match ->
                val raw = match.value
                if (raw.trimStart().startsWith(",") && raw.trimEnd().endsWith(",")) ", " else ""
            }
            return cleaned
                .replace(Regex("\\s*,\\s*,+"), ", ")
                .replace(Regex("^\\s*,\\s*|\\s*,\\s*$"), "")
                .replace(Regex("\\s{2,}"), " ")
                .trim()
        }
        return if (current.isEmpty()) {
            block.promptPhrase.replaceFirstChar { it.uppercase() }
        } else {
            val sep = if (current.endsWith(",") || current.endsWith(".")) " " else ", "
            "$current$sep${block.promptPhrase}"
        }
    }

    fun shuffleRecipe(): Pair<String, Int> {
        val sg = blocks.filter { it.category == BeatBlockCategory.SUBGENRE }.random()
        val dr = blocks.filter { it.category == BeatBlockCategory.DRUMS }.random()
        val bs = blocks.filter { it.category == BeatBlockCategory.BASS }.random()
        val instr = blocks.filter { it.category == BeatBlockCategory.INSTRUMENT }.random()
        val fx = blocks.filter { it.category == BeatBlockCategory.EFFECT }.random()
        val mx = blocks.filter { it.category == BeatBlockCategory.MIX }.random()
        val md = blocks.filter { it.category == BeatBlockCategory.MOOD }.random()
        val kw = blocks.filter { it.category == BeatBlockCategory.KEYWORD }.random()
        val bpm = sg.suggestedBpm ?: listOf(84, 90, 96, 118, 128, 136, 140, 144).random()
        val caption = listOf(
            sg.promptPhrase.replaceFirstChar { it.uppercase() },
            dr.promptPhrase,
            bs.promptPhrase,
            instr.promptPhrase,
            fx.promptPhrase,
            mx.promptPhrase,
            kw.promptPhrase,
            md.promptPhrase,
            "$bpm BPM"
        ).joinToString(", ")
        return caption to bpm
    }
}

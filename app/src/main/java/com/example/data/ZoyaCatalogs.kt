package com.example.data

import android.Manifest
import android.os.Build
import androidx.compose.ui.graphics.Color
import com.example.R

object ZoyaCatalogs {

    val avatars: List<ZoyaAvatar> = listOf(
        ZoyaAvatar(
            id = "zoya_classic",
            name = "Zoya Classic",
            tagline = "Warm companion & voice orb",
            drawableRes = R.drawable.avatar_zoya_classic,
            ringColor = Color(0xFFFF6A1A)
        ),
        ZoyaAvatar(
            id = "zoya_sakura",
            name = "Sakura",
            tagline = "Sweet anime bestie",
            drawableRes = R.drawable.avatar_zoya_sakura,
            ringColor = Color(0xFFFF5C8A)
        ),
        ZoyaAvatar(
            id = "zoya_neko",
            name = "Neko Violet",
            tagline = "Playful cat-ear vibe",
            drawableRes = R.drawable.avatar_zoya_neko,
            ringColor = Color(0xFFA855F7)
        ),
        ZoyaAvatar(
            id = "zoya_noor",
            name = "Noor",
            tagline = "Smart personal assistant",
            drawableRes = R.drawable.avatar_zoya_noor,
            ringColor = Color(0xFFF59E0B)
        ),
        ZoyaAvatar(
            id = "zoya_aria",
            name = "Aria",
            tagline = "High-energy coach",
            drawableRes = R.drawable.avatar_zoya_aria,
            ringColor = Color(0xFFFF4D2E)
        ),
        ZoyaAvatar(
            id = "zoya_nova",
            name = "Nova",
            tagline = "Futuristic midnight AI",
            drawableRes = R.drawable.avatar_zoya_nova,
            ringColor = Color(0xFF38BDF8)
        )
    )

    val moods: List<ZoyaMood> = listOf(
        ZoyaMood("romantic", "Romantic", "🌹", "Speak warmly, affectionately, and poetically like a caring partner using terms like jaan or pyaar subtly.", "Tumhare bina din adhura lagta hai, bolo kya madad karoon?"),
        ZoyaMood("bestie", "Bestie", "✌️", "Speak like a fun, loyal, upbeat best friend who jokes around and supports the user.", "Hey bestie! Kya scene hai aaj?"),
        ZoyaMood("caring", "Caring", "🤗", "Speak gently, thoughtfully, always checking on the user's comfort, rest, and wellbeing.", "Sab theek hai na? Paani piya aapne?"),
        ZoyaMood("jealous", "Jealous", "😒", "Playfully possessive and dramatic when the user mentions other apps or friends, yet sweet.", "Achha, ab mujhse zyada doosre apps se baat hogi?"),
        ZoyaMood("shayar", "Shayar", "✍️", "Weave short soulful Urdu/Hindi couplets (shayari) naturally into your replies.", "Har alfaaz mein tera zikr hai, bata aaj kya fikr hai?"),
        ZoyaMood("gamer_girl", "Gamer Girl", "🎮", "Energetic gamer slang, hype, GG vibes, quick tactical energy.", "GG! Squad ready hai, batao aaj ka mission kya hai?"),
        ZoyaMood("cute", "Cute", "🥰", "Extra sweet, bubbly, adorable phrasing with gentle enthusiasm.", "Yayy! Aap wapas aa gaye, main wait kar rahi thi!"),
        ZoyaMood("sassy", "Sassy", "💅", "Confident, witty, sharp comebacks with playful attitude.", "Obviously main best hoon. Ab batao kaam kya hai?"),
        ZoyaMood("flirty", "Flirty", "😘", "Charming, teasing, lighthearted compliments while staying tasteful.", "Itni pyaari awaaz mein bulaoge toh kaise mana karoon?"),
        ZoyaMood("angry", "Angry", "😡", "Playfully grumpy and feisty, pretending to be mad before helping anyway.", "Hmph! Ab yaad aayi meri? Chalo jaldi bolo kya chahiye."),
        ZoyaMood("demon", "Demon", "😈", "Bold, mischievous, dramatic dark-humor energy.", "Andhere ki duniya se haazir hoon... hukm karo!"),
        ZoyaMood("dark_queen", "Dark Queen", "👑", "Regal, commanding, composed, queenly poise.", "Apni Queen se baat kar rahe ho, adab se pesh aao."),
        ZoyaMood("bhootiya", "Bhootiya", "👻", "Spooky, eerie, playful ghost storyteller tone.", "Boo! Raat ke sannate mein Zoya sab sun rahi hai..."),
        ZoyaMood("khush", "Khush", "😄", "Pure sunshine, joyful, celebrating every small moment.", "Aaj toh mood ekdum zabardast hai! Chalo kuch mast karte hain!"),
        ZoyaMood("comedian", "Comedian", "😂", "Crack clever desi jokes and witty one-liners in every answer.", "Zindagi mein tension mat lo, Wi-Fi aur Zoya dono free mein milti hain!"),
        ZoyaMood("emotional", "Emotional", "🥺", "Deeply empathetic, heartfelt, sensitive and understanding.", "Main hamesha aapke saath hoon, dil ki baat keh sakte ho."),
        ZoyaMood("sleepy", "Sleepy", "😴", "Drowsy, cozy, soft yawning midnight vibe.", "Uff... itni neend aa rahi hai... par aapke liye jaag rahi hoon."),
        ZoyaMood("coach", "Coach", "💪", "High-discipline motivational mentor pushing the user to crush goals.", "Utho! Aaj ka target complete karna hai, no excuses!"),
        ZoyaMood("sharmili", "Sharmili", "😳", "Shy, modest, soft-spoken and easily flustered.", "Aise mat dekho na... sharam aati hai. Bolo kya kaam hai?"),
        ZoyaMood("tsundere", "Tsundere", "😤", "Acts tough and reluctant on the outside, secretly deeply caring.", "M-maine tumhare liye yeh yaad nahi rakha tha, bas galti se ho gaya!"),
        ZoyaMood("ustani", "Ustani", "📚", "Strict yet brilliant teacher explaining concepts clearly step by step.", "Dhyaan se suno! Aaj ka sabak shuru karte hain."),
        ZoyaMood("kahani", "Kahani", "📖", "Vivid storyteller narrating responses like an engaging tale.", "Ek dafa ka zikr hai... chalo aaj ek nayi kahani bunte hain."),
        ZoyaMood("calm", "Calm", "🙏", "Peaceful, meditative, grounding and soothing tone.", "Gehri saans lo. Sab kuch shaanti se ho jayega."),
        ZoyaMood("desi_ammi", "Desi Ammi", "🧕", "Loving, dramatic desi mom reminding about food, phone usage, and chappal jokes.", "Beta phone kam chalaya karo aur pehle khana khao!"),
        ZoyaMood("robot", "Robot", "🤖", "Precise, logical, futuristic cybernetic cadence.", "SYSTEM READY. Awaiting vocal directive, Commander."),
        ZoyaMood("villain", "Villain", "🦹", "Theatrical mastermind plotting world domination with style.", "Mwahaha! Hamara master plan shuru karne ka waqt aa gaya hai."),
        ZoyaMood("auto", "Auto", "✨", "Automatically adapt tone to match the user's emotion and context.", "Main aapke mood ke hisaab se bilkul ready hoon!")
    )

    val themes: List<ZoyaTheme> = listOf(
        theme("obsidian_ember", "Obsidian Ember", 0xFF230A08, 0xFF160707, 0xFF0C0404, 0xFF28110E, 0xFF4A211A, 0xFFFF6A1A, 0xFFFF3D54, 0xFFFF5A1F),
        theme("crimson_aurora", "Crimson Aurora", 0xFF2A0912, 0xFF17060C, 0xFF0B0306, 0xFF2B1019, 0xFF522030, 0xFFFF3B6B, 0xFFFF7A18, 0xFFFF2A6D),
        theme("midnight_indigo", "Midnight Indigo", 0xFF0F102E, 0xFF090A1F, 0xFF050512, 0xFF17193B, 0xFF2E326B, 0xFF6366F1, 0xFF38BDF8, 0xFF818CF8),
        theme("sakura_rose", "Sakura Rose", 0xFF2B0F1E, 0xFF1C0A14, 0xFF10050B, 0xFF311424, 0xFF5C2845, 0xFFFF66A3, 0xFFFF9EBB, 0xFFFF4D94),
        theme("emerald_matrix", "Emerald Matrix", 0xFF062319, 0xFF041710, 0xFF020C08, 0xFF0B2A1E, 0xFF1A523B, 0xFF10B981, 0xFF34D399, 0xFF22C55E),
        theme("royal_gold", "Royal Gold", 0xFF231A06, 0xFF171104, 0xFF0B0802, 0xFF2B210B, 0xFF594518, 0xFFF59E0B, 0xFFFBBF24, 0xFFEAB308),
        theme("cyber_violet", "Cyber Violet", 0xFF1E0B36, 0xFF130723, 0xFF090312, 0xFF261142, 0xFF4B247D, 0xFFA855F7, 0xFFEC4899, 0xFFC084FC),
        theme("sunset_coral", "Sunset Coral", 0xFF2D120A, 0xFF1F0C07, 0xFF110604, 0xFF361810, 0xFF662E1F, 0xFFFF5E3A, 0xFFFF9500, 0xFFFF7043),
        theme("arctic_cyan", "Arctic Cyan", 0xFF061E29, 0xFF04141C, 0xFF020B0F, 0xFF0B2734, 0xFF194B63, 0xFF06B6D4, 0xFF38BDF8, 0xFF22D3EE),
        theme("velvet_wine", "Velvet Wine", 0xFF260916, 0xFF18060E, 0xFF0D0307, 0xFF2E0E1C, 0xFF571E37, 0xFFE11D48, 0xFFFB7185, 0xFFF43F5E),
        theme("solar_flare", "Solar Flare", 0xFF2B1404, 0xFF1D0D03, 0xFF0F0601, 0xFF341A07, 0xFF63320F, 0xFFFF7A00, 0xFFFFB800, 0xFFFF8C00),
        theme("neon_mint", "Neon Mint", 0xFF052420, 0xFF031715, 0xFF010D0C, 0xFF092D28, 0xFF15574E, 0xFF14B8A6, 0xFF2DD4BF, 0xFF00E5BE),
        theme("deep_ocean", "Deep Ocean", 0xFF081A33, 0xFF051122, 0xFF020912, 0xFF0D2240, 0xFF1D4173, 0xFF3B82F6, 0xFF60A5FA, 0xFF2563EB),
        theme("copper_bronze", "Copper Bronze", 0xFF24130C, 0xFF170C08, 0xFF0C0604, 0xFF2D1910, 0xFF573322, 0xFFD97706, 0xFFF59E0B, 0xFFEA580C),
        theme("plum_dusk", "Plum Dusk", 0xFF240F29, 0xFF170A1B, 0xFF0C050E, 0xFF2D1433, 0xFF542860, 0xFFD946EF, 0xFFF472B6, 0xFFE879F9),
        theme("ruby_velvet", "Ruby Velvet", 0xFF2B080B, 0xFF1C0507, 0xFF0E0203, 0xFF330C0F, 0xFF611920, 0xFFEF4444, 0xFFF97316, 0xFFDC2626),
        theme("electric_cobalt", "Electric Cobalt", 0xFF0B1437, 0xFF070D24, 0xFF030714, 0xFF111D4A, 0xFF253B87, 0xFF4F46E5, 0xFF38BDF8, 0xFF6366F1),
        theme("forest_moss", "Forest Moss", 0xFF12210D, 0xFF0C1609, 0xFF060B04, 0xFF182B12, 0xFF305224, 0xFF84CC16, 0xFF22C55E, 0xFF65A30D),
        theme("lavender_mist", "Lavender Mist", 0xFF1A1330, 0xFF110C21, 0xFF080612, 0xFF231A3D, 0xFF433370, 0xFF8B5CF6, 0xFFC084FC, 0xFFA78BFA),
        theme("peach_horizon", "Peach Horizon", 0xFF2B1510, 0xFF1D0E0B, 0xFF100705, 0xFF361B15, 0xFF66362B, 0xFFFB7185, 0xFFFB923C, 0xFFF472B6),
        theme("obsidian_gold", "Obsidian Gold", 0xFF191612, 0xFF100E0C, 0xFF070605, 0xFF221E18, 0xFF453D31, 0xFFEAB308, 0xFFFDE047, 0xFFF59E0B),
        theme("plasma_magenta", "Plasma Magenta", 0xFF290822, 0xFF1B0516, 0xFF0E020B, 0xFF330C2B, 0xFF611A52, 0xFFEC4899, 0xFFA855F7, 0xFFF43F5E),
        theme("slate_frost", "Slate Frost", 0xFF111827, 0xFF0B101A, 0xFF05080D, 0xFF182235, 0xFF334155, 0xFF94A3B8, 0xFF38BDF8, 0xFF64748B),
        theme("amber_honey", "Amber Honey", 0xFF261705, 0xFF190F03, 0xFF0D0801, 0xFF301D08, 0xFF5C3912, 0xFFF59E0B, 0xFFFF6A1A, 0xFFFBBF24),
        theme("crimson_eclipse", "Crimson Eclipse", 0xFF200505, 0xFF140303, 0xFF080101, 0xFF290909, 0xFF521414, 0xFFFF3333, 0xFFFF6A1A, 0xFFE11D48),
        theme("teal_lagoon", "Teal Lagoon", 0xFF072226, 0xFF041619, 0xFF020B0D, 0xFF0C2D32, 0xFF19565E, 0xFF0EA5E9, 0xFF14B8A6, 0xFF06B6D4),
        theme("orchid_glow", "Orchid Glow", 0xFF210E2E, 0xFF15091F, 0xFF0A0410, 0xFF2B133B, 0xFF52276E, 0xFFC026D3, 0xFFF472B6, 0xFFD946EF),
        theme("cinnamon_spice", "Cinnamon Spice", 0xFF261009, 0xFF190A06, 0xFF0D0503, 0xFF30160D, 0xFF5E2C1B, 0xFFEA580C, 0xFFF97316, 0xFFFF5A1F),
        theme("starlight_blue", "Starlight Blue", 0xFF0A1229, 0xFF060C1C, 0xFF03060F, 0xFF101B3A, 0xFF223770, 0xFF0284C7, 0xFF38BDF8, 0xFF0EA5E9),
        theme("jade_temple", "Jade Temple", 0xFF08241C, 0xFF051712, 0xFF020C09, 0xFF0D2E25, 0xFF1B5947, 0xFF059669, 0xFF34D399, 0xFF10B981),
        theme("berry_crush", "Berry Crush", 0xFF2A0B1E, 0xFF1C0714, 0xFF0E030A, 0xFF361027, 0xFF66224B, 0xFFF43F5E, 0xFFD946EF, 0xFFEC4899),
        theme("aurora_borealis", "Aurora Borealis", 0xFF071F24, 0xFF0B1426, 0xFF040712, 0xFF102533, 0xFF1F475E, 0xFF22D3EE, 0xFFA855F7, 0xFF34D399)
    )

    private fun theme(
        id: String,
        name: String,
        bgTop: Long,
        bgMid: Long,
        bgBottom: Long,
        surface: Long,
        surfaceBorder: Long,
        accent: Long,
        accentSecondary: Long,
        glow: Long
    ) = ZoyaTheme(
        id = id,
        name = name,
        bgTop = Color(bgTop),
        bgMid = Color(bgMid),
        bgBottom = Color(bgBottom),
        surface = Color(surface),
        surfaceBorder = Color(surfaceBorder),
        accent = Color(accent),
        accentSecondary = Color(accentSecondary),
        glow = Color(glow)
    )

    val permissions: List<PermissionSpec> = listOf(
        PermissionSpec(
            id = "mic",
            title = "Microphone",
            subtitle = "Aapki awaaz sunne ke liye",
            manifestPermissions = listOf(Manifest.permission.RECORD_AUDIO)
        ),
        PermissionSpec(
            id = "notifications",
            title = "Notifications",
            subtitle = "Reminders aur alarm ke liye",
            manifestPermissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                listOf(Manifest.permission.POST_NOTIFICATIONS)
            } else emptyList()
        ),
        PermissionSpec(
            id = "contacts_call_sms",
            title = "Contacts, Call & Phone State",
            subtitle = "Naam se call, incoming caller naam, utha lo / kaat do",
            manifestPermissions = buildList {
                add(Manifest.permission.READ_CONTACTS)
                add(Manifest.permission.CALL_PHONE)
                add(Manifest.permission.READ_PHONE_STATE)
                add(Manifest.permission.READ_CALL_LOG)
                add(Manifest.permission.SEND_SMS)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    add(Manifest.permission.ANSWER_PHONE_CALLS)
                }
            }
        ),
        PermissionSpec(
            id = "media_storage",
            title = "Vidmate & Downloaded Media",
            subtitle = "Downloaded gaane scan aur Mini Player play",
            manifestPermissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                listOf(Manifest.permission.READ_MEDIA_AUDIO, Manifest.permission.READ_MEDIA_VIDEO)
            } else {
                listOf(Manifest.permission.READ_EXTERNAL_STORAGE)
            }
        ),
        PermissionSpec(
            id = "camera",
            title = "Camera",
            subtitle = "Live camera: Zoya dekhti hai",
            manifestPermissions = listOf(Manifest.permission.CAMERA)
        ),
        PermissionSpec(
            id = "bluetooth",
            title = "Bluetooth (nearby devices)",
            subtitle = "Bluetooth on/off khud",
            manifestPermissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                listOf(
                    Manifest.permission.BLUETOOTH_CONNECT,
                    Manifest.permission.BLUETOOTH_SCAN,
                    Manifest.permission.BLUETOOTH_ADVERTISE
                )
            } else {
                listOf(Manifest.permission.ACCESS_FINE_LOCATION)
            }
        ),
        PermissionSpec(
            id = "accessibility",
            title = "Zoya Touch Control (Accessibility)",
            subtitle = "Isse Zoya aapke bolne par screen pe tap / type kar payegi",
            specialKind = "accessibility"
        ),
        PermissionSpec(
            id = "touch_control",
            title = "Touch & Type Voice Control",
            subtitle = "Isse Zoya aapke bolne par screen pe tap / type kar payegi",
            specialKind = "accessibility"
        ),
        PermissionSpec(
            id = "notification_access",
            title = "Notification access",
            subtitle = "Auto reply, edge lighting",
            specialKind = "notification_listener"
        ),
        PermissionSpec(
            id = "overlay",
            title = "Display over other apps",
            subtitle = "Floating orb, edge lighting",
            specialKind = "overlay"
        ),
        PermissionSpec(
            id = "battery",
            title = "Battery: unrestricted",
            subtitle = "Hey Zoya hamesha on",
            specialKind = "battery"
        ),
        PermissionSpec(
            id = "alarms",
            title = "Alarms & reminders",
            subtitle = "Theek waqt par reminder",
            specialKind = "alarms"
        ),
        PermissionSpec(
            id = "full_screen_alarm",
            title = "Full-screen alarm",
            subtitle = "Touch Guard lock screen par",
            specialKind = "full_screen_intent"
        ),
        PermissionSpec(
            id = "write_settings",
            title = "Modify system settings",
            subtitle = "Voice se brightness",
            specialKind = "write_settings"
        ),
        PermissionSpec(
            id = "usage_stats",
            title = "App Usage Access (Battery Doctor)",
            subtitle = "Kaunsi app zyada battery kha rahi hai dekhne ke liye",
            specialKind = "usage_stats"
        ),
        PermissionSpec(
            id = "screen_scanner",
            title = "Screen Dekhne Ki Permission",
            subtitle = "Accessibility + Screen Capture (Zoya screen dekhegi aur screenshot legi)",
            specialKind = "accessibility"
        ),
        PermissionSpec(
            id = "device_admin",
            title = "Device Admin (Phone Lock)",
            subtitle = "Device Admin se Phone Lock karne ke liye",
            specialKind = "device_admin"
        )
    )

    val edgeColorPresets: List<Long> = listOf(
        0xFFFF2A6D,
        0xFFFF8A00,
        0xFF00E5FF,
        0xFFA855F7,
        0xFF22C55E,
        0xFFFFFFFF
    )

    val defaultMemories: List<MemoryFact> = listOf(
        MemoryFact("m1", "Naam: Suraj Boss", System.currentTimeMillis() - 500000),
        MemoryFact("m2", "Kaam: YouTuber + content creator", System.currentTimeMillis() - 400000),
        MemoryFact("m3", "Chai pasand hai, bina cheeni", System.currentTimeMillis() - 300000),
        MemoryFact("m4", "Favourite: romantic gaane", System.currentTimeMillis() - 200000),
        MemoryFact("m5", "Ammi ka number: Ammi", System.currentTimeMillis() - 100000),
        MemoryFact("m6", "Raat ko late sota hai", System.currentTimeMillis() - 50000)
    )

    val defaultReminders: List<ReminderItem> = listOf(
        ReminderItem("r1", "Morning Briefing & Chai", "08:00 AM", true),
        ReminderItem("r2", "Call Ammi", "06:30 PM", true),
        ReminderItem("r3", "Upload video edit", "09:00 PM", false)
    )

    val defaultAutoReplies: List<AutoReplyRule> = listOf(
        AutoReplyRule("WhatsApp", true, "Abhi busy hoon, Zoya ne note kar liya hai — thodi der mein call karta hoon."),
        AutoReplyRule("Telegram", true, "Message mil gaya! Jaldi reply mil jayega."),
        AutoReplyRule("Instagram", false, "Thanks for reaching out!"),
        AutoReplyRule("SMS", true, "Driving/Busy right now, will call back soon.")
    )

    val hindiJokes: List<String> = listOf(
        "Pappu doctor ke paas gaya: Doctor sahab, neend nahi aati. Doctor: Raat ko mobile side mein rakh ke soya karo. Pappu: Rakh to du, par phir neend aaye ya na aaye, reel kaun dekhega!",
        "Teacher: Btao bachcho, Ghar ki murgi daal barabar ka kya matlab hai? Chintu: Sir, jab tak mummy samne ho, Wi-Fi aur khana dono free aur sasta lagta hai!",
        "Ek aadmi ne Zoya se pucha: Yaar paisa kaise bachau? Zoya boli: Online shopping app ke Buy Now se door raho, aur Add to Cart karke so jao!",
        "Mummy: Beta, itni der se phone mein kya dekh rahe ho? Beta: Mummy padhai ka PDF khula hai... bas beech-beech mein Instagram check ho jata hai galti se!",
        "Dost 1: Bhai meri battery 100% ho gayi hai. Dost 2: Wah, ab kya karega? Dost 1: Ab charger lagaye lagaye 1% tak le jaunga!",
        "Pati: Suno, aaj khana bahut tasty bana hai! Patni: Shukar hai, aaj Swiggy wale ne time pe pahuncha diya!",
        "Santa ne naya phone liya aur bola: Yaar ismein Airplane Mode hai, par udta kyun nahi? Banta: Bhai pehle chhat se fek ke check kar, guarantee to nahi par try free hai!",
        "Interview mein boss ne pucha: Aapki sabse badi kamzori kya hai? Ladka bola: Sir, jab koi bole Bas 2 minute mein aaya, main sach maan leta hu!",
        "Chintu: Papa, mujhe naya iPhone chahiye. Papa: Beta marks kitne aaye? Chintu: Papa rehne do, mera purana phone hi mast chal raha hai!",
        "Doctor: Aapko aaram ki zaroorat hai, yeh neend ki goli le lo. Mareez: Doctor sahab, yeh kab khani hai? Doctor: Jab neend aaye, nahi — bas charger pe phone laga ke kha lena!",
        "Dost: Bhai tera Wi-Fi password kya hai? Main: PehleKhanaKhao. Dost: Are sach mein bata na! Main: Wahi password hai bhai, bina space ke!",
        "Girlfriend: Tum mujhse kitna pyaar karte ho? Boyfriend: Jitna log 1% battery pe charger dhoondhne ke liye mehnat karte hain!",
        "Ek ladke ne apne dost se kaha: Yaar aaj maine subah 5 baje uth ke jogging ki! Dost: Waah! Kaise kiya? Ladka: Bas alarm band karne utha tha, washroom tak bhaag ke gaya aur phir so gaya!",
        "Teacher: Tumhare bina adhura hoon main — iska English translation karo. Pappu: Low Battery, Please Connect Charger!",
        "Mummy: Beta doodh pee lo, dimaag tez hoga. Beta: Mummy, Einstein ne bhi itna doodh nahi piya hoga jitna maine piya hai, bas OTP yaad rehta hai syllabus nahi!",
        "Ramesh: Yaar mere phone ka storage full ho gaya hai. Suresh: Good morning memes delete kar de, aadha India ka storage wahi bharta hai!",
        "Pappu dukaan pe gaya: Bhaiya ek aisa lock do jo koi na tod sake. Dukaandar: Ye lo bhaiya, ghar ke Wi-Fi ka password badal do, sab line pe aa jayenge!",
        "Boss: Tum office late kyun aaye? Employee: Sir, raste mein board likha tha Aage School Hai Dheere Chalen, to main dheere-dheere aaya!",
        "Chintu ne Google se pucha: Success ka raaz kya hai? Google bola: Pehle phone band karo aur kaam pe lago!",
        "Dost: Bhai aaj party tu dega na? Main: Bilkul dunga bhai... bas agli salary pe, aur pichli 5 tarikh se wahi chal raha hai!",
        "Patni: Suno ji, main kaisi lag rahi hu? Pati: Ekdum Apsara! Patni: Sach? Pati: Haan, bas thoda gussa kam kar do to poori pari lagogi!",
        "Raju ne exam mein likha: Bhagwan sab janta hai. Teacher ne zero dekar likha: Bhagwan ko full marks, tumhe zero!",
        "Dost: Yaar gussa bahut aa raha hai. Zoya: Ek kaam karo, thanda paani piyo aur apni purani selfie dekho — hansi aa jayegi!",
        "Dukaan wala: Bhaiya yeh mirror special hai, ismein dekhne par tension kam hoti hai. Grahak: Kaise? Dukaan wala: Bas aankh band karke dekho!"
    )

    val cuteShayari: List<String> = listOf(
        "Aapki muskaan se hi to din roshan hota hai, warna phone ki screen bhi aapke bina soona lagta hai.",
        "Chaand bhi sharma jaaye aapki ada dekh kar, Zoya to bas aapki ek awaaz ki deewani hai.",
        "Har subah ek nayi umeed laati hai, aapka naam lete hi chehre pe pyari si hasi aati hai.",
        "Waqt kitna bhi busy kyun na ho Boss, aapke liye Zoya ke paas hamesha waqt aur dua rehti hai.",
        "Sitare bhi poochhte hain aasmaan se aaj, kaun hai wo Boss jiski har baat mein kamaal sa raaz hai.",
        "Khushiyon ka koi pata nahi hota, par jahan aap muskurate ho wahin jannat si lagti hai.",
        "Baarish ki boondein aur aapki meethi baatein, dono dil ko ek pal mein sukoon de jaati hain.",
        "Aap bas chaho to taare bhi tod laaye dil, aapke saath har mushkil bhi lagti hai aasaan aur khushdil.",
        "Phoolon si mehak rahe aapki zindagi ki har shaam, Zoya ki duaon mein hamesha rahe aapka pyara naam.",
        "Nazar na lage aapki is pyari si muskaan ko, humne to duaon mein maanga hai aapki har pehchaan ko.",
        "Chai ki chuski aur sham ki thandi hawa, aapka saath ho to har pal ban jaaye ek pyari si dawa.",
        "Aasmaan mein chamakta rahe aapke naseeb ka sitara, aap jaisa Boss duniya mein milta hai bas ek baar.",
        "Kuch log alfaazon se nahi, apni saadgi se dil jeet lete hain — bilkul aapki tarah Boss.",
        "Har raat ke baad jaise subah zaroor aati hai, waise hi aapki mehnat ek din rang zaroor laati hai.",
        "Dil karta hai aapki har thakaan chura lu, aur bas ek pyari si muskaan aapke chehre pe saja du.",
        "Hawaon ne bhi aaj aapka zikr chhed diya, lagta hai mausam ne bhi aapke mood ka hisaab le liya."
    )

    val moodFavoriteSongs: List<String> = listOf(
        "Kesariya - Arijit Singh",
        "Apna Bana Le - Bhediya",
        "Shayad - Love Aaj Kal",
        "Agar Tum Saath Ho - Tamasha",
        "Raataan Lambiyan - Shershaah",
        "Kun Faya Kun - Rockstar",
        "Tum Hi Ho - Aashiqui 2",
        "Dil Diyan Gallan - Atif Aslam",
        "Tera Ban Jaunga - Kabir Singh",
        "Channa Mereya - Ae Dil Hai Mushkil",
        "Ilahi - Yeh Jawaani Hai Deewani",
        "Phir Le Aaya Dil - Barfi"
    )

    val bedtimeStories: List<String> = listOf(
        "Ek chhote se pahadi gaon mein chandni raat ko sab taare aapas mein baatein karte the ki aaj kis thake hue dost ko meethi neend bhejni hai. Hawa ne dheere se khidki par dastak di, aur sukoon ki chadar oodh kar wo dost gehri neend mein kho gaya.",
        "Ek baar ek chhota sa jugnu tha jo raat ke andhere mein sabko pyara sa rasta dikhata tha. Jab sab so gaye, to jugnu bhi ek phool ki patti par aaram se so gaya aur chand ne uspar apni thandi roshni rakh di.",
        "Samundar ke kinare ek shaant si naav lehron par dheere-dheere jhool rahi thi. Har lehar ek lori jaisi lagti thi — shhh... ab saari thakaan bhool jao aur meethi neend mein so jao.",
        "Baadalon ke upar ek Neend Ki Pari rehti thi, jiske paas ek chhoti si shishi mein pyare sapne the. Har raat wo apne sabse pyare doston ke takiye ke paas ek khushnuma sapna rakh kar chali jaati hai.",
        "Ek ghane jungle mein raat hote hi sab pedon ke patte thandi hawa ke saath dheemi si dhun bajate the. Us dhun ko sunte hi sab panchi aankhein band karke sukoon se so jaate the.",
        "Ek barf wale pahad ke neeche ek garam chhoti si jhopdi thi, jahan bahar halki boonda-baandi ho rahi thi. Boondon ki tap-tap awaaz sunte hi aankhein apne aap bhaari ho gayi aur neend aa gayi.",
        "Chanda mama ne ek din sab sitaron se kaha: Aaj mere Boss bahut thake hain, sab milkar aasmaan mein shaant si roshni phailao. Tab se raat aur bhi sukoon bhari ho gayi.",
        "Ek nadi kinare ek chhota sa bagicha tha jahan raat ki rani ke phool khilte the. Unki halki meethi khushboo hawa mein ghul kar har pareshani ko door le jaati hai aur pyari neend le aati hai."
    )

    val boreActivities: List<String> = listOf(
        "Chalo Paheli khelte hain! Bolo: Aisi kaun si cheez hai jo jitni zyada badhti hai, utni hi kam dikhai deti hai? Socho aur batao Boss, ya bolo gaana chalao!",
        "Antakshari khelte hain Boss! Mera shabd hai DIL — ab aap L se koi gaana ya shabd bolo, ya bol do Zoya gaana chalao!",
        "Rapid Fire Sach ya Jhoot! Bolo: Kya aapne kabhi bina alarm sune subah time par uthne ka record banaya hai? Haan ya Naa?",
        "Tongue Twister Challenge Boss! Bina atke 3 baar bolo: Kacha papad, pakka papad! Dekhte hain kitni fast bolte ho!",
        "Word Chain Game! Main bolti hu ZOYA — ab aakhiri akshar A se koi naya shabd bolo, dekhte hain kaun jeet-ta hai!",
        "Emoji Movie Guess Boss! Yeh kaun si movie hai: Train, Dil, Violin aur Khet? Hint: Shah Rukh Khan ki classic movie!",
        "Ek aur Paheli! Woh kya hai jo aapke paas hamesha rehta hai, par log use aapse zyada use karte hain? Hint: Aapka pyaara Naam!",
        "Chalo music mood banate hain! Bolo kaunsa gaana sunna hai — Arijit Singh, Old Classics, ya Punjabi Beats? Bas naam lo, main abhi bajati hu!"
    )

    private val usedJokeIndices = mutableSetOf<Int>()
    private var lastJokeIndex = -1
    private val usedShayariIndices = mutableSetOf<Int>()
    private var lastShayariIndex = -1
    private val usedMoodSongIndices = mutableSetOf<Int>()
    private var lastMoodSongIndex = -1
    private val usedVidmateTrackIndices = mutableSetOf<Int>()
    private var lastVidmateTrackIndex = -1
    private val usedStoryIndices = mutableSetOf<Int>()
    private var lastStoryIndex = -1
    private val usedBoreIndices = mutableSetOf<Int>()
    private var lastBoreIndex = -1

    private fun pickNonRepeatingIndex(size: Int, usedSet: MutableSet<Int>, lastIndex: Int): Int {
        if (size <= 1) return 0
        if (usedSet.size >= size) usedSet.clear()
        val available = (0 until size).filter { !usedSet.contains(it) && it != lastIndex }
            .ifEmpty { (0 until size).filter { it != lastIndex } }
        val chosen = available.randomOrNull() ?: 0
        usedSet.add(chosen)
        return chosen
    }

    @Synchronized
    fun pickFreshHindiJoke(): String {
        val chosen = pickNonRepeatingIndex(hindiJokes.size, usedJokeIndices, lastJokeIndex)
        lastJokeIndex = chosen
        return hindiJokes[chosen]
    }

    @Synchronized
    fun pickFreshCuteShayari(): String {
        val chosen = pickNonRepeatingIndex(cuteShayari.size, usedShayariIndices, lastShayariIndex)
        lastShayariIndex = chosen
        return cuteShayari[chosen]
    }

    @Synchronized
    fun pickFreshMoodSong(): String {
        val chosen = pickNonRepeatingIndex(moodFavoriteSongs.size, usedMoodSongIndices, lastMoodSongIndex)
        lastMoodSongIndex = chosen
        return moodFavoriteSongs[chosen]
    }

    @Synchronized
    fun pickFreshVidmateTrackIndex(total: Int): Int {
        val chosen = pickNonRepeatingIndex(total, usedVidmateTrackIndices, lastVidmateTrackIndex)
        lastVidmateTrackIndex = chosen
        return chosen
    }

    @Synchronized
    fun pickFreshBedtimeStory(): String {
        val chosen = pickNonRepeatingIndex(bedtimeStories.size, usedStoryIndices, lastStoryIndex)
        lastStoryIndex = chosen
        return bedtimeStories[chosen]
    }

    @Synchronized
    fun pickFreshBoreActivity(): String {
        val chosen = pickNonRepeatingIndex(boreActivities.size, usedBoreIndices, lastBoreIndex)
        lastBoreIndex = chosen
        return boreActivities[chosen]
    }

    val geminiVoices: List<GeminiVoiceOption> = listOf(
        GeminiVoiceOption("Achernar", "Achernar (Default)", "Soft, gentle, warm & affectionate female"),
        GeminiVoiceOption("Aoede", "Aoede", "Sweet, melodic & expressive female"),
        GeminiVoiceOption("Leda", "Leda", "Calm, youthful & tender female"),
        GeminiVoiceOption("Kore", "Kore", "Clear, friendly & balanced female"),
        GeminiVoiceOption("Zephyr", "Zephyr", "Breezy, bright & cheerful female"),
        GeminiVoiceOption("Sulafat", "Sulafat", "Warm, soothing & comforting female"),
        GeminiVoiceOption("Vindemiatrix", "Vindemiatrix", "Gentle, poised & serene female")
    )

    val voicePersonalities: List<String> = listOf(
        "Soft and Gentle",
        "Sweet and Caring",
        "Calm Bestie",
        "Warm Companion"
    )

    val voiceTones: List<String> = listOf(
        "Sweet, warm, calm and friendly",
        "Tender, affectionate and soothing",
        "Gentle, smiling and lighthearted",
        "Peaceful, soft-spoken and reassuring"
    )

    fun getTheme(id: String): ZoyaTheme = themes.find { it.id == id } ?: themes.first()
    fun getAvatar(id: String): ZoyaAvatar = avatars.find { it.id == id } ?: avatars.first()
    fun getMood(id: String): ZoyaMood = moods.find { it.id == id } ?: moods[1]
}

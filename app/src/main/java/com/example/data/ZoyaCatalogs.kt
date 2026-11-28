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
            title = "Contacts, Call & SMS",
            subtitle = "Naam se call/WhatsApp, SMS",
            manifestPermissions = listOf(
                Manifest.permission.READ_CONTACTS,
                Manifest.permission.CALL_PHONE,
                Manifest.permission.SEND_SMS
            )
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
                listOf(Manifest.permission.BLUETOOTH_CONNECT)
            } else emptyList()
        ),
        PermissionSpec(
            id = "accessibility",
            title = "Accessibility (sab se zaroori)",
            subtitle = "WhatsApp send, YouTube, lock",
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

    fun getTheme(id: String): ZoyaTheme = themes.find { it.id == id } ?: themes.first()
    fun getAvatar(id: String): ZoyaAvatar = avatars.find { it.id == id } ?: avatars.first()
    fun getMood(id: String): ZoyaMood = moods.find { it.id == id } ?: moods[1]
}

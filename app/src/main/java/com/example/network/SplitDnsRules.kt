package com.example.network

object SplitDnsRules {

    private val sanctionedGameKeywords = listOf(
        "pubg", "igamecj", "tencent", "proximabeta", "qcloud",
        "riotgames", "valorant", "leagueoflegends", "pvp.net",
        "activision", "callofduty", "demonware", "codm",
        "supercell", "clashroyale", "clashofclans", "brawlstars",
        "garena", "freefire", "ff.garena",
        "epicgames", "unrealengine", "fortnite",
        "ea.com", "origin.com", "eafifa",
        "rockstargames", "socialclub",
        "steampowered", "steamcommunity", "steamstatic",
        "discord", "discordapp",
        "roblox", "rbxcdn",
        "hoyoverse", "mihoyo", "genshin",
        "mobilelegends", "moonton",
        "ubisoft", "blizzard", "battle.net",
        "playstation", "xboxlive", "minecraft", "mojang",
        "konami", "efootball", "google.com", "googleapis", "gstatic"
    )

    fun isSanctionedOrAuthDomain(domain: String?): Boolean {
        if (domain.isNullOrBlank()) return true
        val lower = domain.lowercase()
        return sanctionedGameKeywords.any { lower.contains(it) }
    }

    fun probeDomainForGame(packageName: String): String {
        val pkg = packageName.lowercase()
        return when {
            pkg.contains("tencent") || pkg.contains("pubg") -> "pubgmobile.com"
            pkg.contains("callofduty") || pkg.contains("activision") -> "callofduty.com"
            pkg.contains("riot") || pkg.contains("valorant") -> "riotgames.com"
            pkg.contains("supercell") || pkg.contains("clash") || pkg.contains("brawl") -> "supercell.com"
            pkg.contains("freefire") || pkg.contains("garena") -> "ff.garena.com"
            pkg.contains("epic") || pkg.contains("fortnite") -> "epicgames.com"
            pkg.contains("ea.gp") || pkg.contains("fifa") -> "ea.com"
            pkg.contains("mobile.legends") || pkg.contains("moonton") -> "mobilelegends.com"
            pkg.contains("roblox") -> "roblox.com"
            pkg.contains("hoyoverse") || pkg.contains("genshin") -> "hoyoverse.com"
            else -> "epicgames.com"
        }
    }
}

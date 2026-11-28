package com.example.data.model

data class DnsServerProfile(
    val id: String,
    val name: String,
    val subtitle: String,
    val dohUrl: String,
    val dotHostname: String,
    val primaryIp: String,
    val secondaryIp: String,
    val isAntiSanction: Boolean = false,
    val isCustom: Boolean = false,
    val customEntityId: Int? = null
)

data class DnsBenchmarkResult(
    val profile: DnsServerProfile,
    val latencyMs: Int?,
    val unblocked: Boolean
)

object BuiltInDnsProfiles {
    const val AUTO_FASTEST_ID = "auto_fastest"

    val presets: List<DnsServerProfile> = listOf(
        DnsServerProfile(
            id = AUTO_FASTEST_ID,
            name = "Auto Fastest (Radar + Anti-Sanction)",
            subtitle = "Races anti-sanction & anycast nodes per ISP",
            dohUrl = "https://dns.radar.game/dns-query",
            dotHostname = "dns.radar.game",
            primaryIp = "10.202.10.10",
            secondaryIp = "10.202.10.11",
            isAntiSanction = true
        ),
        DnsServerProfile(
            id = "radar_game",
            name = "Radar Game DNS",
            subtitle = "10.202.10.10 • Anti-sanction gaming resolver",
            dohUrl = "https://dns.radar.game/dns-query",
            dotHostname = "dns.radar.game",
            primaryIp = "10.202.10.10",
            secondaryIp = "10.202.10.11",
            isAntiSanction = true
        ),
        DnsServerProfile(
            id = "electro_gaming",
            name = "Electro Gaming",
            subtitle = "78.157.42.100 • Low-jitter anti-sanction route",
            dohUrl = "https://dns.electrotm.org/dns-query",
            dotHostname = "dns.electrotm.org",
            primaryIp = "78.157.42.100",
            secondaryIp = "78.157.42.101",
            isAntiSanction = true
        ),
        DnsServerProfile(
            id = "shecan_pro",
            name = "Shecan Pro",
            subtitle = "178.22.122.100 • Anti-sanction developer & game DNS",
            dohUrl = "https://free.shecan.ir/dns-query",
            dotHostname = "free.shecan.ir",
            primaryIp = "178.22.122.100",
            secondaryIp = "185.51.200.2",
            isAntiSanction = true
        ),
        DnsServerProfile(
            id = "dns_403",
            name = "403.online Gaming",
            subtitle = "10.202.10.202 • Anti-403 & Riot/Epic/EA unblocker",
            dohUrl = "https://dns.403.online/dns-query",
            dotHostname = "dns.403.online",
            primaryIp = "10.202.10.202",
            secondaryIp = "10.202.10.102",
            isAntiSanction = true
        ),
        DnsServerProfile(
            id = "begzar_dns",
            name = "Begzar Anti-Sanction",
            subtitle = "185.55.226.26 • Fast unblocked game auth route",
            dohUrl = "https://dns.begzar.ir/dns-query",
            dotHostname = "dns.begzar.ir",
            primaryIp = "185.55.226.26",
            secondaryIp = "185.55.225.25",
            isAntiSanction = true
        ),
        DnsServerProfile(
            id = "cloudflare_gaming",
            name = "Cloudflare Warp DNS",
            subtitle = "1.1.1.1 • Ultra-low global anycast latency",
            dohUrl = "https://cloudflare-dns.com/dns-query",
            dotHostname = "one.one.one.one",
            primaryIp = "1.1.1.1",
            secondaryIp = "1.0.0.1",
            isAntiSanction = false
        ),
        DnsServerProfile(
            id = "google_dns",
            name = "Google Gaming DNS",
            subtitle = "8.8.8.8 • Stable global backbone routing",
            dohUrl = "https://dns.google/dns-query",
            dotHostname = "dns.google",
            primaryIp = "8.8.8.8",
            secondaryIp = "8.8.4.4",
            isAntiSanction = false
        ),
        DnsServerProfile(
            id = "quad9_ecs",
            name = "Quad9 Anycast",
            subtitle = "9.9.9.9 • Encrypted threat-free routing",
            dohUrl = "https://dns.quad9.net/dns-query",
            dotHostname = "dns.quad9.net",
            primaryIp = "9.9.9.9",
            secondaryIp = "149.112.112.112",
            isAntiSanction = false
        ),
        DnsServerProfile(
            id = "adguard_unfiltered",
            name = "AdGuard Unfiltered",
            subtitle = "94.140.14.140 • Zero filtering for game servers",
            dohUrl = "https://unfiltered.adguard-dns.com/dns-query",
            dotHostname = "unfiltered.adguard-dns.com",
            primaryIp = "94.140.14.140",
            secondaryIp = "94.140.14.141",
            isAntiSanction = false
        )
    )

    fun findById(id: String, customProfiles: List<DnsServerProfile>): DnsServerProfile {
        return presets.firstOrNull { it.id == id }
            ?: customProfiles.firstOrNull { it.id == id }
            ?: presets.first()
    }
}

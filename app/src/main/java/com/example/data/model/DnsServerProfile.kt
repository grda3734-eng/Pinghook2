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
            name = "Auto Fastest (Smart Radar)",
            subtitle = "Races 29 verified anti-sanction & anycast nodes per ISP",
            dohUrl = "https://dns.403.online/dns-query",
            dotHostname = "dns.403.online",
            primaryIp = "10.202.10.202",
            secondaryIp = "10.202.10.102",
            isAntiSanction = true
        ),

        // --- Dedicated Anti-Sanction & Gaming Resolvers ---
        DnsServerProfile(
            id = "radar_game",
            name = "Radar Game DNS",
            subtitle = "10.202.10.10 • Anti-sanction gaming resolver",
            dohUrl = "https://10.202.10.10/dns-query",
            dotHostname = "radar.game",
            primaryIp = "10.202.10.10",
            secondaryIp = "10.202.10.11",
            isAntiSanction = true
        ),
        DnsServerProfile(
            id = "electro_gaming",
            name = "Electro Gaming",
            subtitle = "78.157.42.100 • Low-jitter anti-sanction gaming route",
            dohUrl = "https://37.152.182.112/dns-query",
            dotHostname = "electrotm.org",
            primaryIp = "78.157.42.100",
            secondaryIp = "78.157.42.101",
            isAntiSanction = true
        ),
        DnsServerProfile(
            id = "shecan_pro",
            name = "Shecan Anti-Sanction",
            subtitle = "178.22.122.100 • Encrypted DoH/DoT game & dev unblocker",
            dohUrl = "https://free.shecan.ir/dns-query",
            dotHostname = "free.shecan.ir",
            primaryIp = "178.22.122.100",
            secondaryIp = "185.51.200.2",
            isAntiSanction = true
        ),
        DnsServerProfile(
            id = "dns_403",
            name = "403.online Gaming",
            subtitle = "10.202.10.202 • Riot, Epic, EA & Steam anti-403",
            dohUrl = "https://dns.403.online/dns-query",
            dotHostname = "dns.403.online",
            primaryIp = "10.202.10.202",
            secondaryIp = "10.202.10.102",
            isAntiSanction = true
        ),
        DnsServerProfile(
            id = "shelter_gaming",
            name = "Shelter Gaming DNS",
            subtitle = "94.103.125.157 • Dedicated multiplayer & anti-sanction",
            dohUrl = "",
            dotHostname = "",
            primaryIp = "94.103.125.157",
            secondaryIp = "94.103.125.158",
            isAntiSanction = true
        ),
        DnsServerProfile(
            id = "begzar_dns",
            name = "Begzar Anti-Sanction",
            subtitle = "185.55.226.26 • Fast unblocked game launcher route",
            dohUrl = "",
            dotHostname = "",
            primaryIp = "185.55.226.26",
            secondaryIp = "185.55.225.25",
            isAntiSanction = true
        ),

        // --- Global Anycast, Unfiltered & Encrypted DoH/DoT Resolvers ---
        DnsServerProfile(
            id = "cloudflare_gaming",
            name = "Cloudflare Standard",
            subtitle = "1.1.1.1 • Ultra-low global anycast latency",
            dohUrl = "https://cloudflare-dns.com/dns-query",
            dotHostname = "one.one.one.one",
            primaryIp = "1.1.1.1",
            secondaryIp = "1.0.0.1"
        ),
        DnsServerProfile(
            id = "cloudflare_security",
            name = "Cloudflare Security",
            subtitle = "1.1.1.2 • Anycast + malware & phishing shield",
            dohUrl = "https://security.cloudflare-dns.com/dns-query",
            dotHostname = "security.cloudflare-dns.com",
            primaryIp = "1.1.1.2",
            secondaryIp = "1.0.0.2"
        ),
        DnsServerProfile(
            id = "google_dns",
            name = "Google Public DNS",
            subtitle = "8.8.8.8 • High-availability global backbone routing",
            dohUrl = "https://dns.google/dns-query",
            dotHostname = "dns.google",
            primaryIp = "8.8.8.8",
            secondaryIp = "8.8.4.4"
        ),
        DnsServerProfile(
            id = "quad9_unfiltered",
            name = "Quad9 Unfiltered",
            subtitle = "9.9.9.10 • Raw unblocked anycast with DNSSEC",
            dohUrl = "https://dns10.quad9.net/dns-query",
            dotHostname = "dns10.quad9.net",
            primaryIp = "9.9.9.10",
            secondaryIp = "149.112.112.10"
        ),
        DnsServerProfile(
            id = "quad9_ecs",
            name = "Quad9 Secure",
            subtitle = "9.9.9.9 • Encrypted threat-protected anycast",
            dohUrl = "https://dns.quad9.net/dns-query",
            dotHostname = "dns.quad9.net",
            primaryIp = "9.9.9.9",
            secondaryIp = "149.112.112.112"
        ),
        DnsServerProfile(
            id = "controld_unfiltered",
            name = "Control D Unfiltered",
            subtitle = "76.76.2.0 • Zero-log, zero-filter gaming anycast",
            dohUrl = "https://freedns.controld.com/p0",
            dotHostname = "p0.freedns.controld.com",
            primaryIp = "76.76.2.0",
            secondaryIp = "76.76.10.0"
        ),
        DnsServerProfile(
            id = "controld_malware",
            name = "Control D Security",
            subtitle = "76.76.2.1 • Malware protection without game blocks",
            dohUrl = "https://freedns.controld.com/p1",
            dotHostname = "p1.freedns.controld.com",
            primaryIp = "76.76.2.1",
            secondaryIp = "76.76.10.1"
        ),
        DnsServerProfile(
            id = "dns4eu_unfiltered",
            name = "DNS4EU Unfiltered (EU)",
            subtitle = "86.54.11.100 • European low-latency raw resolver",
            dohUrl = "https://unfiltered.joindns4.eu/dns-query",
            dotHostname = "unfiltered.joindns4.eu",
            primaryIp = "86.54.11.100",
            secondaryIp = "86.54.11.200"
        ),
        DnsServerProfile(
            id = "dns4eu_protective",
            name = "DNS4EU Protective (EU)",
            subtitle = "86.54.11.1 • EU anycast with threat defense",
            dohUrl = "https://protective.joindns4.eu/dns-query",
            dotHostname = "protective.joindns4.eu",
            primaryIp = "86.54.11.1",
            secondaryIp = "86.54.11.201"
        ),
        DnsServerProfile(
            id = "adguard_unfiltered",
            name = "AdGuard Unfiltered",
            subtitle = "94.140.14.140 • Zero filtering for game telemetry",
            dohUrl = "https://unfiltered.adguard-dns.com/dns-query",
            dotHostname = "unfiltered.adguard-dns.com",
            primaryIp = "94.140.14.140",
            secondaryIp = "94.140.14.141"
        ),
        DnsServerProfile(
            id = "adguard_default",
            name = "AdGuard AdBlock DNS",
            subtitle = "94.140.14.14 • Blocks ads, trackers & phishing",
            dohUrl = "https://dns.adguard-dns.com/dns-query",
            dotHostname = "dns.adguard-dns.com",
            primaryIp = "94.140.14.14",
            secondaryIp = "94.140.15.15"
        ),
        DnsServerProfile(
            id = "gcore_anycast",
            name = "Gcore Global Anycast",
            subtitle = "95.85.95.85 • 210+ edge PoPs, zero logging",
            dohUrl = "https://dns.gcore.com/dns-query",
            dotHostname = "dns.gcore.com",
            primaryIp = "95.85.95.85",
            secondaryIp = "2.56.220.2"
        ),
        DnsServerProfile(
            id = "dns_sb",
            name = "DNS.SB Privacy (DE)",
            subtitle = "185.222.222.222 • Unfiltered European anycast",
            dohUrl = "https://doh.dns.sb/dns-query",
            dotHostname = "dot.dns.sb",
            primaryIp = "185.222.222.222",
            secondaryIp = "45.11.45.11"
        ),
        DnsServerProfile(
            id = "digitale_gesellschaft",
            name = "Digitale Gesellschaft (CH)",
            subtitle = "185.95.218.42 • Swiss zero-log encrypted DNS",
            dohUrl = "https://dns.digitale-gesellschaft.ch/dns-query",
            dotHostname = "dns.digitale-gesellschaft.ch",
            primaryIp = "185.95.218.42",
            secondaryIp = "185.95.218.43"
        ),
        DnsServerProfile(
            id = "ffmuc_dns",
            name = "FFMUC Munich (DE)",
            subtitle = "5.1.66.255 • Fast German community resolver",
            dohUrl = "https://doh.ffmuc.net/dns-query",
            dotHostname = "dot.ffmuc.net",
            primaryIp = "5.1.66.255",
            secondaryIp = "185.150.99.255"
        ),
        DnsServerProfile(
            id = "libredns_gr",
            name = "LibreDNS (GR)",
            subtitle = "116.202.176.26 • Uncensored encrypted EU node",
            dohUrl = "https://doh.libredns.gr/dns-query",
            dotHostname = "dot.libredns.gr",
            primaryIp = "116.202.176.26",
            secondaryIp = "116.202.176.26"
        ),
        DnsServerProfile(
            id = "uncensoreddns",
            name = "UncensoredDNS Anycast",
            subtitle = "91.239.100.100 • Danish unfiltered anycast",
            dohUrl = "https://anycast.uncensoreddns.org/dns-query",
            dotHostname = "anycast.uncensoreddns.org",
            primaryIp = "91.239.100.100",
            secondaryIp = "89.233.43.71"
        ),
        DnsServerProfile(
            id = "opendns_standard",
            name = "Cisco OpenDNS",
            subtitle = "208.67.222.222 • Enterprise global anycast backbone",
            dohUrl = "https://doh.opendns.com/dns-query",
            dotHostname = "dns.opendns.com",
            primaryIp = "208.67.222.222",
            secondaryIp = "208.67.220.220"
        ),
        DnsServerProfile(
            id = "yandex_basic",
            name = "Yandex Basic DNS",
            subtitle = "77.88.8.8 • Fast CIS & Middle East peering",
            dohUrl = "https://common.dot.dns.yandex.net/dns-query",
            dotHostname = "common.dot.dns.yandex.net",
            primaryIp = "77.88.8.8",
            secondaryIp = "77.88.8.1"
        ),
        DnsServerProfile(
            id = "alidns_global",
            name = "AliDNS Anycast",
            subtitle = "223.5.5.5 • Low-latency Asian & MENA peering",
            dohUrl = "https://dns.alidns.com/dns-query",
            dotHostname = "dns.alidns.com",
            primaryIp = "223.5.5.5",
            secondaryIp = "223.6.6.6"
        ),
        DnsServerProfile(
            id = "switch_ch",
            name = "SWITCH DNS (CH)",
            subtitle = "130.59.31.248 • Swiss academic DNSSEC backbone",
            dohUrl = "https://dns.switch.ch/dns-query",
            dotHostname = "dns.switch.ch",
            primaryIp = "130.59.31.248",
            secondaryIp = "130.59.31.251"
        ),
        DnsServerProfile(
            id = "cleanbrowsing_sec",
            name = "CleanBrowsing Security",
            subtitle = "185.228.168.9 • Malware & phishing protection",
            dohUrl = "https://doh.cleanbrowsing.org/doh/security-filter/",
            dotHostname = "security-filter-dns.cleanbrowsing.org",
            primaryIp = "185.228.168.9",
            secondaryIp = "185.228.169.9"
        ),
        DnsServerProfile(
            id = "wikimedia_dns",
            name = "Wikimedia Encrypted",
            subtitle = "185.71.138.138 • Strict privacy DoH/DoT anycast",
            dohUrl = "https://wikimedia-dns.org/dns-query",
            dotHostname = "wikimedia-dns.org",
            primaryIp = "185.71.138.138",
            secondaryIp = "185.71.138.138"
        )
    )

    fun findById(id: String, customProfiles: List<DnsServerProfile>): DnsServerProfile {
        return presets.firstOrNull { it.id == id }
            ?: customProfiles.firstOrNull { it.id == id }
            ?: presets.first()
    }
}

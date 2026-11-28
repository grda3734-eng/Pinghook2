package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "games")
data class GameEntity(
    @PrimaryKey
    val packageName: String,
    val appName: String,
    val lastPingMs: Int? = null,
    val lastJitterMs: Int? = null,
    val lastPacketLossPercent: Int? = null,
    val dnsPresetId: String = "auto_fastest",
    val protocol: String = "DOH",
    val isolatedTunnel: Boolean = true,
    val splitDnsEnabled: Boolean = true,
    val relayProfileId: Int? = null,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "custom_dns")
data class CustomDnsEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val name: String,
    val dohUrl: String,
    val dotHostname: String,
    val primaryIp: String,
    val secondaryIp: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "relay_profiles")
data class RelayProfileEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val name: String,
    val type: String = "SOCKS5",
    val host: String,
    val port: Int,
    val username: String = "",
    val password: String = "",
    val rawConfig: String = "",
    val lastPingMs: Int? = null,
    val createdAt: Long = System.currentTimeMillis()
)

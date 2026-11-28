package com.example.network

import com.example.data.model.GameRegionCode

object GameRegionRadar {

    data class RegionTarget(
        val region: GameRegionCode,
        val host: String,
        val port: Int = 443
    )

    fun targetsForGame(packageName: String): List<RegionTarget> {
        val pkg = packageName.lowercase()
        return when {
            pkg.contains("tencent") || pkg.contains("pubg") -> listOf(
                RegionTarget(GameRegionCode.ME_DUBAI, "me-dubai.ping.aws.amazon.com", 443),
                RegionTarget(GameRegionCode.ME_BAHRAIN, "dynamodb.me-south-1.amazonaws.com", 443),
                RegionTarget(GameRegionCode.TR_ISTANBUL, "tr-ist.cloudflare.com", 443),
                RegionTarget(GameRegionCode.EU_FRANKFURT, "dynamodb.eu-central-1.amazonaws.com", 443),
                RegionTarget(GameRegionCode.ASIA_SINGAPORE, "dynamodb.ap-southeast-1.amazonaws.com", 443)
            )
            pkg.contains("riot") || pkg.contains("valorant") -> listOf(
                RegionTarget(GameRegionCode.ME_DUBAI, "dynamodb.me-central-1.amazonaws.com", 443),
                RegionTarget(GameRegionCode.ME_BAHRAIN, "dynamodb.me-south-1.amazonaws.com", 443),
                RegionTarget(GameRegionCode.TR_ISTANBUL, "riotgames.com", 443),
                RegionTarget(GameRegionCode.EU_FRANKFURT, "dynamodb.eu-central-1.amazonaws.com", 443),
                RegionTarget(GameRegionCode.ASIA_SINGAPORE, "dynamodb.ap-southeast-1.amazonaws.com", 443)
            )
            else -> listOf(
                RegionTarget(GameRegionCode.ME_DUBAI, "dynamodb.me-central-1.amazonaws.com", 443),
                RegionTarget(GameRegionCode.ME_BAHRAIN, "dynamodb.me-south-1.amazonaws.com", 443),
                RegionTarget(GameRegionCode.TR_ISTANBUL, "185.22.184.1", 443),
                RegionTarget(GameRegionCode.EU_FRANKFURT, "dynamodb.eu-central-1.amazonaws.com", 443),
                RegionTarget(GameRegionCode.ASIA_SINGAPORE, "dynamodb.ap-southeast-1.amazonaws.com", 443)
            )
        }
    }
}

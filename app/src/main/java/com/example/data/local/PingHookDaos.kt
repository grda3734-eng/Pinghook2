package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface GameDao {
    @Query("SELECT * FROM games ORDER BY addedAt DESC")
    fun observeAllGames(): Flow<List<GameEntity>>

    @Query("SELECT * FROM games WHERE packageName = :packageName LIMIT 1")
    fun observeGame(packageName: String): Flow<GameEntity?>

    @Query("SELECT * FROM games WHERE packageName = :packageName LIMIT 1")
    suspend fun getGame(packageName: String): GameEntity?

    @Query("SELECT packageName FROM games")
    suspend fun getAllPackageNames(): List<String>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertGamesIgnore(games: List<GameEntity>)

    @Update
    suspend fun updateGame(game: GameEntity)

    @Query(
        "UPDATE games SET lastPingMs = :pingMs, lastJitterMs = :jitterMs, lastPacketLossPercent = :lossPercent WHERE packageName = :packageName"
    )
    suspend fun updateMetrics(
        packageName: String,
        pingMs: Int,
        jitterMs: Int,
        lossPercent: Int
    )

    @Query("DELETE FROM games WHERE packageName = :packageName")
    suspend fun deleteByPackageName(packageName: String)
}

@Dao
interface CustomDnsDao {
    @Query("SELECT * FROM custom_dns ORDER BY createdAt DESC")
    fun observeCustomDns(): Flow<List<CustomDnsEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomDns(dns: CustomDnsEntity)

    @Query("DELETE FROM custom_dns WHERE id = :id")
    suspend fun deleteById(id: Int)
}

@Dao
interface RelayProfileDao {
    @Query("SELECT * FROM relay_profiles ORDER BY createdAt DESC")
    fun observeRelays(): Flow<List<RelayProfileEntity>>

    @Query("SELECT * FROM relay_profiles WHERE id = :id LIMIT 1")
    suspend fun getRelayById(id: Int): RelayProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRelay(relay: RelayProfileEntity)

    @Query("UPDATE relay_profiles SET lastPingMs = :pingMs WHERE id = :id")
    suspend fun updateRelayPing(id: Int, pingMs: Int?)

    @Query("DELETE FROM relay_profiles WHERE id = :id")
    suspend fun deleteById(id: Int)
}

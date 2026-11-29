package com.domainlens.app.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Upsert

/**
 * 缓存整份 DomainReport 的 JSON。缓存粒度是“域名”，TTL 由仓库层判断（24h），
 * 这样重复查询同一域名不会反复打 WHOIS/RDAP，降低被限流概率。
 */
@Entity(tableName = "domain_cache")
data class DomainCacheEntity(
    @PrimaryKey val domain: String,
    val payload: String,
    val fetchedAt: Long
)

@Dao
interface DomainCacheDao {

    @Query("SELECT * FROM domain_cache WHERE domain = :domain LIMIT 1")
    suspend fun find(domain: String): DomainCacheEntity?

    @Upsert
    suspend fun upsert(entity: DomainCacheEntity)

    @Query("DELETE FROM domain_cache WHERE fetchedAt < :cutoff")
    suspend fun deleteOlderThan(cutoff: Long)

    @Query("DELETE FROM domain_cache")
    suspend fun clear()

    @Query("SELECT COUNT(*) FROM domain_cache")
    suspend fun count(): Int
}

@Entity(tableName = "scan_cache")
data class ScanCacheEntity(
    @PrimaryKey val domain: String,
    val payload: String,
    val scannedAt: Long
)

@Dao
interface ScanCacheDao {

    @Query("SELECT * FROM scan_cache WHERE domain = :domain LIMIT 1")
    suspend fun find(domain: String): ScanCacheEntity?

    @Upsert
    suspend fun upsert(entity: ScanCacheEntity)

    @Query("DELETE FROM scan_cache WHERE scannedAt < :cutoff")
    suspend fun deleteOlderThan(cutoff: Long)

    @Query("DELETE FROM scan_cache")
    suspend fun clear()
}

@Database(
    entities = [DomainCacheEntity::class, ScanCacheEntity::class],
    version = 3,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun cacheDao(): DomainCacheDao
    abstract fun scanCacheDao(): ScanCacheDao
}
package com.daddyssafety.core.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "cached_children")
data class CachedChildEntity(
    @PrimaryKey val id: String,
    val familyId: String,
    val displayName: String,
    val ageGroup: String,
    val deviceId: String?,
    val enrollmentMode: String,
    val active: Boolean
)

@Entity(tableName = "cached_devices")
data class CachedDeviceEntity(
    @PrimaryKey val id: String,
    val familyId: String,
    val childId: String?,
    val deviceName: String,
    val model: String,
    val androidApiLevel: Int,
    val enrollmentMode: String,
    val isDeviceOwner: Boolean,
    val online: Boolean,
    val lastSeenEpochMs: Long,
    val revokedAtEpochMs: Long?
)

@Entity(tableName = "cached_audit_logs")
data class CachedAuditLogEntity(
    @PrimaryKey val id: String,
    val familyId: String,
    val actorUid: String,
    val actorRole: String,
    val action: String,
    val targetId: String?,
    val details: String,
    val createdAtEpochMs: Long
)

@Dao
interface FamilyCacheDao {
    @Query("SELECT * FROM cached_children WHERE familyId = :familyId ORDER BY displayName ASC")
    fun observeChildren(familyId: String): Flow<List<CachedChildEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChildren(items: List<CachedChildEntity>)

    @Query("DELETE FROM cached_children WHERE familyId = :familyId")
    suspend fun clearChildren(familyId: String)

    @Query("SELECT * FROM cached_devices WHERE familyId = :familyId ORDER BY lastSeenEpochMs DESC")
    fun observeDevices(familyId: String): Flow<List<CachedDeviceEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDevices(items: List<CachedDeviceEntity>)

    @Query("DELETE FROM cached_devices WHERE familyId = :familyId")
    suspend fun clearDevices(familyId: String)

    @Query("SELECT * FROM cached_audit_logs WHERE familyId = :familyId ORDER BY createdAtEpochMs DESC LIMIT 50")
    fun observeAuditLogs(familyId: String): Flow<List<CachedAuditLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAuditLogs(items: List<CachedAuditLogEntity>)

    @Query("DELETE FROM cached_children")
    suspend fun wipeAllChildren()

    @Query("DELETE FROM cached_devices")
    suspend fun wipeAllDevices()

    @Query("DELETE FROM cached_audit_logs")
    suspend fun wipeAllAuditLogs()
}

@Database(
    entities = [
        CachedChildEntity::class,
        CachedDeviceEntity::class,
        CachedAuditLogEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class DaddySafetyDatabase : RoomDatabase() {
    abstract fun familyCacheDao(): FamilyCacheDao
}

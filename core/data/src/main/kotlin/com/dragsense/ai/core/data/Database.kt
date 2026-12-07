package com.dragsense.ai.core.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Relation
import androidx.room.RoomDatabase
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "sessions")
internal data class SessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val mode: String,
    val startedAtEpochMs: Long,
)

@Entity(
    tableName = "shots",
    foreignKeys = [
        ForeignKey(
            entity = SessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("sessionId")],
)
internal data class ShotEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val outcome: String,
    val score: Int,
    val errorX: Float,
    val errorY: Float,
    val overshoot: Float,
    val reactionMs: Int,
    val durationMs: Int,
    val fingerDistance: Float,
    val straightness: Float,
    val sensitivity: Int,
    val path: String,
)

internal data class SessionWithShots(
    @Embedded val session: SessionEntity,
    @Relation(parentColumn = "id", entityColumn = "sessionId") val shots: List<ShotEntity>,
)

@Dao
internal abstract class SessionDao {
    @Transaction
    @Query("SELECT * FROM sessions ORDER BY startedAtEpochMs DESC, id DESC")
    abstract fun observeAll(): Flow<List<SessionWithShots>>

    @Insert
    abstract suspend fun insertSession(session: SessionEntity): Long

    @Insert
    abstract suspend fun insertShots(shots: List<ShotEntity>)

    @Transaction
    open suspend fun insert(session: SessionEntity, shots: List<ShotEntity>): Long {
        val id = insertSession(session)
        insertShots(shots.map { it.copy(sessionId = id) })
        return id
    }

    @Query("DELETE FROM sessions WHERE id = :id")
    abstract suspend fun delete(id: Long)

    @Query("DELETE FROM sessions")
    abstract suspend fun deleteAll()
}

@Database(entities = [SessionEntity::class, ShotEntity::class], version = 1, exportSchema = false)
internal abstract class DragSenseDatabase : RoomDatabase() {
    abstract fun sessions(): SessionDao
}

package cn.edu.zzy.timetable.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase

/** A term is edited and synchronized as one snapshot, including hidden courses. */
@Entity(tableName = "terms")
internal data class TermRow(@PrimaryKey val termKey: String, val payload: String) {
    constructor(table: Timetable) : this(
        TermOption(table.year, table.term).storageKey, table.toJson().toString(),
    )
}

@Dao
internal interface TermDao {
    @Query("SELECT * FROM terms") suspend fun all(): List<TermRow>
    @Query("SELECT payload FROM terms WHERE termKey = :key") suspend fun get(key: String): String?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun save(row: TermRow)
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun importLegacy(rows: List<TermRow>)
    @Query("DELETE FROM terms") suspend fun clear()
}

@Database(entities = [TermRow::class], version = 1, exportSchema = false)
internal abstract class TimetableDatabase : RoomDatabase() {
    abstract fun terms(): TermDao

    companion object {
        @Volatile private var instance: TimetableDatabase? = null

        fun get(context: Context): TimetableDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, TimetableDatabase::class.java, "timetable.db")
                .build().also { instance = it }
        }
    }
}

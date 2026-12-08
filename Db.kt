package com.michael.arcworkout

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity data class Workout(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String,            // RUN, WALK, ARM, SKIP
    val startTs: Long,
    val durationSec: Long,
    val distanceM: Double = 0.0,
    val steps: Int = 0,
    val count: Int = 0,          // ARM: number of sets, SKIP: jump count
    val note: String = ""
)
@Entity data class RoutePoint(@PrimaryKey(autoGenerate = true) val id: Long = 0, val workoutId: Long, val lat: Double, val lon: Double, val ts: Long)
@Entity data class ArmSet(@PrimaryKey(autoGenerate = true) val id: Long = 0, val workoutId: Long, val exercise: String, val weightKg: Double, val reps: Int, val durationSec: Int)
@Entity data class StepDay(@PrimaryKey val day: String, val steps: Int)
@Entity data class DayNote(@PrimaryKey val day: String, val note: String)
@Entity data class DayOverride(@PrimaryKey val day: String, val items: String)

@Dao interface ArcDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertWorkout(w: Workout): Long
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertWorkouts(w: List<Workout>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertPoints(p: List<RoutePoint>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertSets(s: List<ArmSet>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertStepDay(s: StepDay)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertStepDays(s: List<StepDay>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertNote(n: DayNote)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertNotes(n: List<DayNote>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertOverride(o: DayOverride)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertOverrides(o: List<DayOverride>)

    @Query("SELECT * FROM Workout ORDER BY startTs DESC") fun workoutsFlow(): Flow<List<Workout>>
    @Query("SELECT * FROM DayNote") fun notesFlow(): Flow<List<DayNote>>
    @Query("SELECT * FROM DayOverride") fun overridesFlow(): Flow<List<DayOverride>>
    @Query("SELECT * FROM Workout") suspend fun allWorkouts(): List<Workout>
    @Query("SELECT * FROM DayNote") suspend fun allNotes(): List<DayNote>
    @Query("SELECT * FROM DayOverride") suspend fun allOverrides(): List<DayOverride>
    @Query("SELECT * FROM RoutePoint") suspend fun allPoints(): List<RoutePoint>
    @Query("SELECT * FROM ArmSet") suspend fun allSets(): List<ArmSet>
    @Query("SELECT * FROM ArmSet") fun setsFlow(): Flow<List<ArmSet>>
    @Query("SELECT * FROM StepDay") suspend fun allStepDays(): List<StepDay>
    @Query("SELECT * FROM RoutePoint WHERE workoutId=:id ORDER BY ts") suspend fun points(id: Long): List<RoutePoint>
    @Query("SELECT * FROM ArmSet WHERE workoutId=:id ORDER BY id") suspend fun sets(id: Long): List<ArmSet>

    @Query("DELETE FROM DayNote WHERE day=:d") suspend fun delNote(d: String)
    @Query("DELETE FROM DayOverride WHERE day=:d") suspend fun delOverride(d: String)
    @Query("DELETE FROM Workout WHERE id=:id") suspend fun delWorkout(id: Long)
    @Query("DELETE FROM RoutePoint WHERE workoutId=:id") suspend fun delPoints(id: Long)
    @Query("DELETE FROM ArmSet WHERE workoutId=:id") suspend fun delSets(id: Long)
}

@Database(
    entities = [Workout::class, RoutePoint::class, ArmSet::class, StepDay::class, DayNote::class, DayOverride::class],
    version = 1, exportSchema = false
)
abstract class ArcDb : RoomDatabase() {
    abstract fun dao(): ArcDao
    companion object {
        @Volatile private var inst: ArcDb? = null
        fun get(c: Context): ArcDb = inst ?: synchronized(this) {
            inst ?: Room.databaseBuilder(c.applicationContext, ArcDb::class.java, "arcworkout.db").build().also { inst = it }
        }
    }
}

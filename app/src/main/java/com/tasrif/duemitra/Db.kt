package com.tasrif.duemitra

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface BillDao {
    @Query("SELECT * FROM bills ORDER BY dueDate ASC")
    fun all(): Flow<List<Bill>>

    @Query("SELECT * FROM bills")
    suspend fun list(): List<Bill>

    @Query("SELECT * FROM bills WHERE id = :id LIMIT 1")
    suspend fun get(id: Long): Bill?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(b: Bill): Long

    @Update
    suspend fun update(b: Bill)

    @Delete
    suspend fun delete(b: Bill)

    @Query("SELECT * FROM payments ORDER BY paidAt DESC")
    fun payments(): Flow<List<Payment>>

    @Query("SELECT * FROM payments")
    suspend fun paymentList(): List<Payment>

    @Query("SELECT * FROM payments WHERE billId = :billId")
    suspend fun paymentsOf(billId: Long): List<Payment>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPayment(p: Payment): Long

    @Query("DELETE FROM payments WHERE billId = :billId")
    suspend fun deletePaymentsOf(billId: Long)

    @Query("DELETE FROM bills")
    suspend fun clearBills()

    @Query("DELETE FROM payments")
    suspend fun clearPayments()
}

@Dao
interface KhataDao {
    @Query("SELECT * FROM people ORDER BY name COLLATE NOCASE ASC")
    fun people(): Flow<List<Person>>

    @Query("SELECT * FROM people")
    suspend fun peopleList(): List<Person>

    @Query("SELECT * FROM people WHERE id = :id LIMIT 1")
    suspend fun person(id: Long): Person?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPerson(p: Person): Long

    @Update
    suspend fun updatePerson(p: Person)

    @Delete
    suspend fun deletePerson(p: Person)

    @Query("SELECT * FROM entries ORDER BY date DESC, id DESC")
    fun entries(): Flow<List<KEntry>>

    @Query("SELECT * FROM entries")
    suspend fun entryList(): List<KEntry>

    @Query("SELECT * FROM entries WHERE personId = :personId")
    suspend fun entriesOf(personId: Long): List<KEntry>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEntry(e: KEntry): Long

    @Update
    suspend fun updateEntry(e: KEntry)

    @Delete
    suspend fun deleteEntry(e: KEntry)

    @Query("DELETE FROM entries WHERE personId = :personId")
    suspend fun deleteEntriesOf(personId: Long)

    @Query("DELETE FROM people")
    suspend fun clearPeople()

    @Query("DELETE FROM entries")
    suspend fun clearEntries()
}

@Database(entities = [Bill::class, Payment::class, Person::class, KEntry::class], version = 2, exportSchema = false)
abstract class AppDb : RoomDatabase() {
    abstract fun bills(): BillDao
    abstract fun khata(): KhataDao

    companion object {
        @Volatile private var INSTANCE: AppDb? = null

        /** v1.2: credit card bank + last 4 digits. Old bills are kept as they are. */
        val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE bills ADD COLUMN bank TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE bills ADD COLUMN last4 TEXT NOT NULL DEFAULT ''")
            }
        }
        fun get(context: Context): AppDb = INSTANCE ?: synchronized(this) {
            INSTANCE ?: Room.databaseBuilder(context.applicationContext, AppDb::class.java, "duemitra.db")
                .addMigrations(MIGRATION_1_2)
                .build().also { INSTANCE = it }
        }
    }
}

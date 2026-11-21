package cl.duoc.costostock.data.room

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [VoucherEntity::class, ImpactoEntity::class], version = 3, exportSchema = false)
abstract class CostoStockDatabase : RoomDatabase() {
    abstract fun voucherDao(): VoucherDao
    abstract fun impactoDao(): ImpactoDao

    companion object {
        @Volatile
        private var INSTANCE: CostoStockDatabase? = null

        fun getDatabase(context: Context): CostoStockDatabase {
            return INSTANCE ?: synchronized(this) {
                Room.databaseBuilder(
                    context.applicationContext,
                    CostoStockDatabase::class.java,
                    "costostock_db"
                )
                    .fallbackToDestructiveMigration()
                    .build().also { INSTANCE = it }
            }
        }
    }
}
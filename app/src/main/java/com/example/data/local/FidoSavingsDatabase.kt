package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [
        UserEntity::class,
        GroupEntity::class,
        GroupMemberEntity::class,
        ContributionTypeEntity::class,
        ContributionEntity::class,
        LoanApplicationEntity::class,
        LoanEntity::class,
        LoanRepaymentEntity::class,
        MeetingEntity::class,
        MeetingAttendanceEntity::class,
        MeetingMinuteEntity::class,
        NotificationEntity::class,
        AuditLogEntity::class,
        SyncQueueEntity::class
    ],
    version = 1,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class FidoSavingsDatabase : RoomDatabase() {
    abstract fun dao(): FidoSavingsDao

    companion object {
        @Volatile
        private var INSTANCE: FidoSavingsDatabase? = null

        fun getInstance(context: Context): FidoSavingsDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    FidoSavingsDatabase::class.java,
                    "fido_savings_db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

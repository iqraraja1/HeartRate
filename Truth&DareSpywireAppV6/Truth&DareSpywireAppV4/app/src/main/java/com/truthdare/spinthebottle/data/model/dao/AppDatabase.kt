package com.truthdare.spinthebottle.data.model.dao

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.truthdare.spinthebottle.data.model.Notification
import com.truthdare.spinthebottle.data.model.Player
import com.truthdare.spinthebottle.data.model.Question
import com.truthdare.spinthebottle.data.model.VictimPlayer

@Database(
    entities = [Player::class, Question::class, VictimPlayer::class, Notification::class],
    version = 2
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun playerDao(): PlayerDao
    abstract fun victimPlayerDao(): VictimPlayerDao
    abstract fun questionDao(): QuestionDao
    abstract fun notificationDao(): NotificationDao

    //    fallbackToDestructiveMigration()
    companion object {
        @Volatile
        private var instance: AppDatabase? = null
        fun getDatabase(context: Context): AppDatabase {
            return instance ?: synchronized(this) {
                val tempInstance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "truth_dare_db"
                ) .addMigrations(MIGRATION_1_2).build()
                instance = tempInstance
                tempInstance
            }
        }

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {

                // Create victim player table if it was missing in version 1
                db.execSQL(
                    """
            CREATE TABLE IF NOT EXISTS VictimPlayer (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                victimName TEXT NOT NULL,
                victimGender TEXT NOT NULL
            )
            """
                )

                // Create notification table
                db.execSQL(
                    """
            CREATE TABLE IF NOT EXISTS notification (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                messageId INTEGER NOT NULL,
                message TEXT NOT NULL
            )
            """
                )
            }
        }

    }
}

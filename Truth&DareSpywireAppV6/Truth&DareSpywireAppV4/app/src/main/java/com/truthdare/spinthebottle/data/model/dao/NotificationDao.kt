package com.truthdare.spinthebottle.data.model.dao

import androidx.lifecycle.LiveData
import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.truthdare.spinthebottle.data.model.Notification
import com.truthdare.spinthebottle.data.model.Player
import com.truthdare.spinthebottle.data.model.Question

@Dao
interface NotificationDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(notifications: List<Notification>)

    @Query("SELECT * FROM notification WHERE messageId = :id LIMIT 1")
    fun getMessageById(id: Int): Notification?

}

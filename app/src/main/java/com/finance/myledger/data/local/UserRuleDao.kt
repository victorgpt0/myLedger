package com.finance.myledger.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface UserRuleDao {

    @Query("SELECT * FROM user_rules ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<UserRuleEntity>>

    @Insert
    suspend fun insert(rule: UserRuleEntity)

    @Query("DELETE FROM user_rules WHERE kind = :kind AND matchKey = :key")
    suspend fun delete(kind: String, key: String)

    @Query("DELETE FROM user_rules WHERE id = :id")
    suspend fun deleteById(id: Long)
}

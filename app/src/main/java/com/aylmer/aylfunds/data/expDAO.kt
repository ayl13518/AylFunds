package com.aylmer.aylfunds.data

import androidx.room.Dao

import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface expDAO {

    @Upsert
    suspend fun upsertExpTran(expTrans: ExpTrans): Long

    @Query( "SELECT * FROM expTrans")
    fun getAllExpTrans(): Flow<List<ExpTrans>>

    @Query( "DELETE FROM expTrans WHERE id = :id")
    suspend fun deleteExpTrans(id: Int)

    @Query( "SELECT * FROM expTrans WHERE cast(STRFTIME('%m', dateTrans) as integer) = :id")
    fun getExpByMonth(id: Int): Flow<List<ExpTrans>>

    @Query( "SELECT * FROM expTrans WHERE cast(STRFTIME('%m', dateTrans) as integer) = :month " +
            "AND cast(STRFTIME('%Y', dateTrans) as integer) = :year")
    fun getExpMonthYear(month: Int,year: Int): Flow<List<ExpTrans>>

    @Query( "SELECT * FROM expTrans WHERE cast(STRFTIME('%Y', dateTrans) as integer) = :year")
    fun getExpYear(year: Int): Flow<List<ExpTrans>>

    @Query( "SELECT * FROM expTrans WHERE `id` = :tranId")
    fun getTransactionById(tranId: Long): Flow<ExpTrans>

    @Query( "DELETE FROM expTrans WHERE id = :id")
    suspend fun deleteTransaction(id: Long)

    @Query( "UPDATE expTrans SET budgetId = (SELECT budgetid FROM budgets WHERE name = budName), " +
            "accountId = (SELECT id FROM accounts WHERE name = accName) " +
            "WHERE id = :id ")
    suspend fun updatedId(id: Long)

    @Query( "SELECT * FROM expTrans WHERE cast(STRFTIME('%m', dateTrans) as integer) = :month " +
            "AND cast(STRFTIME('%Y', dateTrans) as integer) = :year " +
            "AND budgetId= :budgetId")
    fun getExpByBudget(month: Int,year: Int,budgetId: Long): Flow<List<ExpTrans>>

    @Query( "SELECT * FROM expTrans WHERE cast(STRFTIME('%m', dateTrans) as integer) = :month " +
            "AND cast(STRFTIME('%Y', dateTrans) as integer) = :year " +
            "AND accountId= :accountId")
    fun getExpByAccount(month: Int,year: Int,accountId: Long): Flow<List<ExpTrans>>

    @Query( "select SUM(CASE WHEN tranType = 'Expense' THEN amount ELSE 0 END) AS totalExpense, " +
            "SUM(CASE WHEN tranType = 'Income' THEN amount ELSE 0 END) AS totalIncome, " +
            "cast(STRFTIME('%m', dateTrans) as integer) as month, " +
            "cast(STRFTIME('%Y', dateTrans) as integer) as year from expTrans " +
            "where dateTrans >= DATE(DATE('now', 'start of month', '-2 months')) " +
            "group by month, year " +
            "order by year desc, month desc")
    fun getPrevMonth(): Flow<List<PrevMonth>>

    // Category last used for this merchant (kept in the note), else the last used expense category.
    // Only returns categories that still exist.
    @Query( "SELECT category FROM (" +
            "SELECT budName AS category, 1 AS priority, dateTrans AS usedOn, id AS usedId FROM expTrans " +
            "WHERE tranType = 'Expense' AND (UPPER(TRIM(note)) = :merchantKey " +
            "OR SUBSTR(UPPER(TRIM(note)), 1, LENGTH(:merchantKey) + 1) = :merchantKey || ' ') " +
            "UNION ALL " +
            "SELECT name, 2, '', 0 FROM preferences WHERE `key` = 'expcat') " +
            "WHERE category IN (SELECT name FROM budgets WHERE type = 'Expense') " +
            "ORDER BY priority, usedOn DESC, usedId DESC LIMIT 1")
    suspend fun getCategoryForMerchant(merchantKey: String): String?



}



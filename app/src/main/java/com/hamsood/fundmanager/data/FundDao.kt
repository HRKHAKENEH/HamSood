package com.hamsood.fundmanager.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface FundDao {
    @Query("SELECT * FROM fund_settings WHERE id = 1")
    suspend fun getSettings(): FundSettings?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveSettings(settings: FundSettings)

    @Insert
    suspend fun insertMember(member: Member): Long

    @Update
    suspend fun updateMember(member: Member)

    @Query("SELECT * FROM members ORDER BY memberId ASC")
    fun getAllMembersFlow(): Flow<List<Member>>

    @Query("SELECT * FROM members ORDER BY memberId ASC")
    suspend fun getAllMembers(): List<Member>

    @Insert
    suspend fun insertMemberAccount(account: MemberAccount)

    @Query("SELECT * FROM member_accounts")
    suspend fun getAllMemberAccounts(): List<MemberAccount>

    @Insert
    suspend fun insertCycle(cycle: Cycle): Long

    @Update
    suspend fun updateCycle(cycle: Cycle)

    @Query("SELECT * FROM cycles WHERE status = 'ACTIVE' LIMIT 1")
    suspend fun getActiveCycle(): Cycle?

    @Query("SELECT * FROM cycles ORDER BY cycleNumber DESC")
    suspend fun getAllCycles(): List<Cycle>

    @Insert
    suspend fun insertShare(share: Share): Long

    @Update
    suspend fun updateShares(shares: List<Share>)

    @Query("SELECT * FROM shares WHERE cycleId = :cycleId")
    suspend fun getSharesByCycle(cycleId: Long): List<Share>

    @Insert
    suspend fun insertShareOwnerships(ownerships: List<ShareOwnership>)

    @Query("SELECT * FROM share_ownerships")
    suspend fun getAllShareOwnerships(): List<ShareOwnership>

    @Query("SELECT * FROM share_ownerships WHERE shareId IN (:shareIds)")
    suspend fun getOwnershipsForShares(shareIds: List<Long>): List<ShareOwnership>

    @Insert
    suspend fun insertWinnerPayoutRecord(record: WinnerPayoutRecord): Long

    @Update
    suspend fun updateWinnerPayoutRecord(record: WinnerPayoutRecord)

    @Query("SELECT * FROM winner_payout_records WHERE cycleId = :cycleId ORDER BY monthNumber DESC, payoutId DESC")
    suspend fun getPayoutRecordsForCycle(cycleId: Long): List<WinnerPayoutRecord>

    @Insert
    suspend fun insertTransaction(tx: FundTransaction)

    @Query("SELECT EXISTS(SELECT 1 FROM transactions WHERE smsHash = :hash)")
    suspend fun isSmsAlreadyProcessed(hash: String): Boolean

    @Query("SELECT * FROM transactions WHERE cycleId = :cycleId ORDER BY timestamp DESC")
    suspend fun getTransactionsForCycle(cycleId: Long): List<FundTransaction>

    @Query("SELECT * FROM transactions ORDER BY timestamp DESC")
    suspend fun getAllTransactions(): List<FundTransaction>

    @Query("UPDATE transactions SET memberId = :memberId WHERE txId = :txId")
    suspend fun assignTransactionToMember(txId: Long, memberId: Long)
}

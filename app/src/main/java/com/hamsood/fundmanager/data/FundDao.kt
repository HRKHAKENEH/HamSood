package com.hamsood.fundmanager.data

import androidx.room.*

@Dao
interface FundDao {
    // امنیت سراسری
    @Query("SELECT * FROM app_security WHERE id = 1")
    suspend fun getSecurityConfig(): AppSecurityConfig?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveSecurityConfig(config: AppSecurityConfig)

    // صندوق‌ها
    @Insert
    suspend fun insertFund(fund: Fund): Long

    @Update
    suspend fun updateFund(fund: Fund)

    @Query("SELECT * FROM funds ORDER BY fundId ASC")
    suspend fun getAllFunds(): List<Fund>

    @Query("SELECT * FROM funds WHERE fundId = :fundId")
    suspend fun getFundById(fundId: Long): Fund?

    // حساب‌های بانکی صندوق
    @Insert
    suspend fun insertFundBankAccount(account: FundBankAccount): Long

    @Delete
    suspend fun deleteFundBankAccount(account: FundBankAccount)

    @Query("SELECT * FROM fund_bank_accounts WHERE fundId = :fundId")
    suspend fun getBankAccountsForFund(fundId: Long): List<FundBankAccount>

    // اعضا و حساب‌هایشان
    @Insert
    suspend fun insertMember(member: Member): Long

    @Update
    suspend fun updateMember(member: Member)

    @Query("SELECT * FROM members WHERE fundId = :fundId ORDER BY memberId ASC")
    suspend fun getMembersForFund(fundId: Long): List<Member>

    @Insert
    suspend fun insertMemberAccount(account: MemberAccount): Long

    @Delete
    suspend fun deleteMemberAccount(account: MemberAccount)

    @Query("SELECT * FROM member_accounts")
    suspend fun getAllMemberAccounts(): List<MemberAccount>

    // دوره‌ها و سهم‌ها
    @Insert
    suspend fun insertCycle(cycle: Cycle): Long

    @Update
    suspend fun updateCycle(cycle: Cycle)

    @Query("SELECT * FROM cycles WHERE fundId = :fundId AND status = 'ACTIVE' LIMIT 1")
    suspend fun getActiveCycleForFund(fundId: Long): Cycle?

    @Query("SELECT * FROM cycles WHERE fundId = :fundId ORDER BY cycleNumber DESC")
    suspend fun getCyclesForFund(fundId: Long): List<Cycle>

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

    // پرداخت به برندگان
    @Insert
    suspend fun insertWinnerPayoutRecord(record: WinnerPayoutRecord): Long

    @Update
    suspend fun updateWinnerPayoutRecord(record: WinnerPayoutRecord)

    @Query("SELECT * FROM winner_payout_records WHERE fundId = :fundId ORDER BY transferStatus ASC, monthNumber DESC, payoutId DESC")
    suspend fun getPayoutRecordsForFund(fundId: Long): List<WinnerPayoutRecord>

    // تراکنش‌ها
    @Insert
    suspend fun insertTransaction(tx: FundTransaction)

    @Query("SELECT EXISTS(SELECT 1 FROM transactions WHERE smsHash = :hash)")
    suspend fun isSmsAlreadyProcessed(hash: String): Boolean

    @Query("SELECT * FROM transactions WHERE fundId = :fundId ORDER BY timestamp DESC")
    suspend fun getTransactionsForFund(fundId: Long): List<FundTransaction>

    @Query("UPDATE transactions SET memberId = :memberId WHERE txId = :txId")
    suspend fun assignTransactionToMember(txId: Long, memberId: Long)
}

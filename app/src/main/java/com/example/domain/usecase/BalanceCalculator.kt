package com.example.domain.usecase

import com.example.core.model.AccountType
import com.example.core.model.TransactionType
import com.example.data.local.entity.AccountEntity
import com.example.data.local.entity.TransactionEntity

data class AccountWithBalance(
    val account: AccountEntity,
    val balance: Long
)

data class BalanceSummary(
    val personalBalance: Long = 0L,
    val businessBalance: Long = 0L,
    val investmentBalance: Long = 0L,
    val totalBalance: Long = 0L,
    val accountBalances: List<AccountWithBalance> = emptyList()
)

object BalanceCalculator {
    fun calculate(
        accounts: List<AccountEntity>,
        transactions: List<TransactionEntity>
    ): BalanceSummary {
        val deltas = mutableMapOf<Long, Long>()

        for (tx in transactions) {
            when (tx.type) {
                TransactionType.PEMASUKAN -> {
                    deltas[tx.accountId] = (deltas[tx.accountId] ?: 0L) + tx.amount
                }
                TransactionType.PENGELUARAN -> {
                    deltas[tx.accountId] = (deltas[tx.accountId] ?: 0L) - tx.amount
                }
                TransactionType.TRANSFER -> {
                    deltas[tx.accountId] = (deltas[tx.accountId] ?: 0L) - tx.amount
                    val netIncoming = (tx.amount - tx.adminFeeAmount).coerceAtLeast(0L)
                    tx.toAccountId?.let { targetId ->
                        deltas[targetId] = (deltas[targetId] ?: 0L) + netIncoming
                    }
                }
            }
        }

        val items = accounts.map { account ->
            AccountWithBalance(
                account = account,
                balance = account.initialBalance + (deltas[account.id] ?: 0L)
            )
        }

        val personal = items.filter { it.account.type == AccountType.PRIBADI }.sumOf { it.balance }
        val business = items.filter { it.account.type == AccountType.BISNIS }.sumOf { it.balance }
        val invest = items.filter { it.account.type == AccountType.INVESTASI }.sumOf { it.balance }

        return BalanceSummary(
            personalBalance = personal,
            businessBalance = business,
            investmentBalance = invest,
            totalBalance = personal + business + invest,
            accountBalances = items
        )
    }
}

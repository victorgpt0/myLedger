package com.finance.myledger.domain.rules

import com.finance.myledger.domain.model.Category
import kotlinx.coroutines.flow.Flow

/** What a persisted user rule does. */
enum class RuleKind {
    TEMPLATE, OWN_ACCOUNT, CATEGORY,
    /** A lender: its rows are loans (transfers with [com.finance.myledger.domain.model.TransactionKind.LOAN]). */
    LOAN_ACCOUNT
}

/**
 * A message shape the user taught the app. [pattern] is a case-insensitive regex built from a
 * real SMS with names, numbers, amounts and dates replaced by wildcards; matching messages reuse
 * [label] and [category] without asking again.
 */
data class LearnedTemplate(
    val pattern: String,
    val label: TransactionLabel,
    val category: Category,
    val display: String
)

/** A row in the saved-rules list shown in the UI. */
data class RuleSummary(
    val id: Long,
    val kind: RuleKind,
    val matchKey: String,
    val display: String,
    val label: TransactionLabel? = null,
    val category: Category? = null
)

/**
 * Snapshot used by the parser on every SMS. Parsing is synchronous, so the rule store keeps an
 * in-memory copy refreshed by [TransactionRuleStore.refresh] before ingestion and by
 * [TransactionRuleStore.observeRules] while screens are open.
 */
data class RuleSnapshot(
    val templates: List<LearnedTemplate> = emptyList(),
    val ownAccountKeys: Set<String> = emptySet(),
    val loanAccountKeys: Set<String> = emptySet(),
    val categoryOverrides: Map<String, Category> = emptyMap(),
    val rules: List<RuleSummary> = emptyList()
) {
    companion object {
        val EMPTY = RuleSnapshot()
    }
}

/**
 * Domain port for local teaching rules. Nothing ever leaves the device.
 */
interface TransactionRuleStore {
    val snapshot: RuleSnapshot

    /** Reloads [snapshot] from storage. */
    suspend fun refresh()

    /**
     * Makes sure [snapshot] has been loaded at least once. Cheap after that: every write through
     * this store refreshes the snapshot itself, so callers don't need to reload per message.
     */
    suspend fun ensureLoaded() = refresh()

    fun observeRules(): Flow<RuleSnapshot>

    suspend fun learnTemplate(template: LearnedTemplate)

    suspend fun setOwnAccount(key: String, display: String, own: Boolean = true)

    suspend fun setCategoryOverride(key: String, display: String, category: Category)

    /** Marks an account as a lender; replaces an own-account rule for the same key. */
    suspend fun setLoanAccount(key: String, display: String)

    suspend fun removeRule(id: Long)
}

/** No-op store for tests and for parsers used outside dependency injection. */
object EmptyTransactionRuleStore : TransactionRuleStore {
    override val snapshot: RuleSnapshot = RuleSnapshot.EMPTY
    override suspend fun refresh() = Unit
    override fun observeRules(): Flow<RuleSnapshot> = kotlinx.coroutines.flow.emptyFlow()
    override suspend fun learnTemplate(template: LearnedTemplate) = Unit
    override suspend fun setOwnAccount(key: String, display: String, own: Boolean) = Unit
    override suspend fun setCategoryOverride(key: String, display: String, category: Category) = Unit
    override suspend fun setLoanAccount(key: String, display: String) = Unit
    override suspend fun removeRule(id: Long) = Unit
}

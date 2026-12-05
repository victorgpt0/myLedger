package com.finance.myledger.data.repository

import com.finance.myledger.data.local.UserRuleDao
import com.finance.myledger.data.local.UserRuleEntity
import com.finance.myledger.domain.model.Category
import com.finance.myledger.domain.rules.LearnedTemplate
import com.finance.myledger.domain.rules.RuleKind
import com.finance.myledger.domain.rules.RuleSnapshot
import com.finance.myledger.domain.rules.RuleSummary
import com.finance.myledger.domain.rules.TransactionLabel
import com.finance.myledger.domain.rules.TransactionRuleStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/** Room-backed [TransactionRuleStore]. Rules are local-only and deduped by kind + match key. */
@Singleton
class RoomTransactionRuleStore @Inject constructor(
    private val dao: UserRuleDao
) : TransactionRuleStore {

    @Volatile
    private var cached: RuleSnapshot = RuleSnapshot.EMPTY

    @Volatile
    private var loaded = false

    override val snapshot: RuleSnapshot get() = cached

    override fun observeRules(): Flow<RuleSnapshot> =
        dao.observeAll().map { rows -> rows.toSnapshot().also { cached = it } }

    override suspend fun refresh() {
        cached = dao.observeAll().first().toSnapshot()
        loaded = true
    }

    // Rules only change through this store (each write calls refresh), so one load per process is enough.
    override suspend fun ensureLoaded() {
        if (!loaded) refresh()
    }

    override suspend fun learnTemplate(template: LearnedTemplate) {
        dao.delete(RuleKind.TEMPLATE.name, template.pattern)
        dao.insert(
            UserRuleEntity(
                kind = RuleKind.TEMPLATE.name,
                matchKey = template.pattern,
                transactionType = template.label.name,
                category = template.category.name,
                display = template.display
            )
        )
        refresh()
    }

    override suspend fun setOwnAccount(key: String, display: String, own: Boolean) {
        dao.delete(RuleKind.OWN_ACCOUNT.name, key)
        if (own) {
            dao.delete(RuleKind.LOAN_ACCOUNT.name, key)
            dao.insert(UserRuleEntity(kind = RuleKind.OWN_ACCOUNT.name, matchKey = key, display = display))
        }
        refresh()
    }

    override suspend fun setCategoryOverride(key: String, display: String, category: Category) {
        dao.delete(RuleKind.CATEGORY.name, key)
        dao.insert(
            UserRuleEntity(
                kind = RuleKind.CATEGORY.name,
                matchKey = key,
                category = category.name,
                display = display
            )
        )
        refresh()
    }

    override suspend fun setLoanAccount(key: String, display: String) {
        // A lender isn't also "my own account": keep one rule per account.
        dao.delete(RuleKind.OWN_ACCOUNT.name, key)
        dao.delete(RuleKind.LOAN_ACCOUNT.name, key)
        dao.insert(UserRuleEntity(kind = RuleKind.LOAN_ACCOUNT.name, matchKey = key, display = display))
        refresh()
    }

    override suspend fun removeRule(id: Long) {
        dao.deleteById(id)
        refresh()
    }

    private fun List<UserRuleEntity>.toSnapshot(): RuleSnapshot {
        val summaries = map { row ->
            RuleSummary(
                id = row.id,
                kind = runCatching { RuleKind.valueOf(row.kind) }.getOrDefault(RuleKind.CATEGORY),
                matchKey = row.matchKey,
                display = row.display,
                label = TransactionLabel.parse(row.transactionType),
                category = row.category?.let { runCatching { Category.valueOf(it) }.getOrNull() }
            )
        }
        return RuleSnapshot(
            templates = summaries.filter { it.kind == RuleKind.TEMPLATE }.mapNotNull { rule ->
                val label = rule.label ?: return@mapNotNull null
                val category = rule.category ?: return@mapNotNull null
                LearnedTemplate(rule.matchKey, label, category, rule.display)
            },
            ownAccountKeys = summaries.filter { it.kind == RuleKind.OWN_ACCOUNT }.map { it.matchKey }.toSet(),
            loanAccountKeys = summaries.filter { it.kind == RuleKind.LOAN_ACCOUNT }.map { it.matchKey }.toSet(),
            categoryOverrides = summaries.filter { it.kind == RuleKind.CATEGORY }
                .mapNotNull { rule -> rule.category?.let { rule.matchKey to it } }.toMap(),
            rules = summaries
        )
    }
}

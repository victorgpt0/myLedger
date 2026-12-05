package com.finance.myledger.domain.rules

import com.finance.myledger.domain.model.Category
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** In-memory rule store for parser/use-case tests. */
class FakeTransactionRuleStore(initial: RuleSnapshot = RuleSnapshot.EMPTY) : TransactionRuleStore {

    private val state = MutableStateFlow(initial)
    override val snapshot: RuleSnapshot get() = state.value

    override suspend fun refresh() = Unit
    override fun observeRules(): Flow<RuleSnapshot> = state

    override suspend fun learnTemplate(template: LearnedTemplate) {
        state.value = state.value.copy(
            templates = state.value.templates + template,
            rules = state.value.rules + RuleSummary(
                id = state.value.rules.size + 1L,
                kind = RuleKind.TEMPLATE,
                matchKey = template.pattern,
                display = template.display,
                label = template.label,
                category = template.category
            )
        )
    }

    override suspend fun setOwnAccount(key: String, display: String, own: Boolean) {
        state.value = state.value.copy(
            ownAccountKeys = if (own) state.value.ownAccountKeys + key else state.value.ownAccountKeys - key
        )
    }

    override suspend fun setCategoryOverride(key: String, display: String, category: Category) {
        state.value = state.value.copy(categoryOverrides = state.value.categoryOverrides + (key to category))
    }

    override suspend fun setLoanAccount(key: String, display: String) {
        state.value = state.value.copy(
            ownAccountKeys = state.value.ownAccountKeys - key,
            loanAccountKeys = state.value.loanAccountKeys + key
        )
    }

    override suspend fun removeRule(id: Long) = Unit
}

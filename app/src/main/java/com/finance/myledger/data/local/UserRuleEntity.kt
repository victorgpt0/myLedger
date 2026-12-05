package com.finance.myledger.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Locally taught rules. [kind] is a [com.finance.myledger.domain.rules.RuleKind] name:
 * TEMPLATE stores a message-shape regex in [matchKey]; OWN_ACCOUNT, LOAN_ACCOUNT and CATEGORY store
 * rule keys. [transactionType] holds a [com.finance.myledger.domain.rules.TransactionLabel] name (a
 * superset of TransactionType names, so older rows still read) and, with [category], is the action
 * for templates and category corrections.
 */
@Entity(
    tableName = "user_rules",
    indices = [Index(value = ["kind", "matchKey"])]
)
data class UserRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val kind: String,
    val matchKey: String,
    val transactionType: String? = null,
    val category: String? = null,
    val display: String,
    val createdAt: Long = System.currentTimeMillis()
)

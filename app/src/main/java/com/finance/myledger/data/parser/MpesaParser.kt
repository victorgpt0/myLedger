package com.finance.myledger.data.parser

import com.finance.myledger.domain.classifier.CategoryClassifier
import com.finance.myledger.domain.model.Direction
import com.finance.myledger.domain.model.Transaction
import com.finance.myledger.domain.model.TransactionKind
import com.finance.myledger.domain.model.TransactionType
import com.finance.myledger.domain.rules.EmptyTransactionRuleStore
import com.finance.myledger.domain.rules.MessageTemplate
import com.finance.myledger.domain.rules.RuleKeys
import com.finance.myledger.domain.rules.TransactionRuleStore
import com.finance.myledger.domain.rules.categoryFor
import com.finance.myledger.domain.rules.isLoanAccount
import com.finance.myledger.domain.rules.withLabel
import com.finance.myledger.domain.rules.ownAccountMatcher
import com.finance.myledger.domain.sms.SmsParser
import com.finance.myledger.domain.sms.normalizeSender
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.regex.Pattern
import javax.inject.Inject

/**
 * Safaricom M-PESA SMS parser. One regex per message shape; samples documented above each pattern.
 * Extensible: additional shapes can be appended to [patterns] without touching the registry.
 *
 * Fee capture: sends, withdrawals, and paybill/till messages often include
 * "Transaction cost, Ksh X.XX" — extracted separately when present. Receive messages typically
 * do not report a cost, so [Transaction.feeAmount] stays null for those.
 *
 * Self-transfer fix: after a normal parse, [SelfTransferDetector] reclassifies known wallet
 * counterparties as [TransactionType.TRANSFER] so they are excluded from income/expense totals.
 */
class MpesaParser @Inject constructor(
    private val rules: TransactionRuleStore
) : SmsParser {

    /** Convenience for pure unit tests that don't need learned rules. */
    constructor() : this(EmptyTransactionRuleStore)

    override val sourceName: String = "MPESA"

    // Bump whenever a pattern is added or fixed: the app re-imports the inbox once so messages
    // dropped by older versions get picked up (the incremental sync cursor has already passed them).
    // 2: cash deposits, dividends, reversals. 3: generic capture of unrecognised shapes.
    // 4: ratiba standing orders, M-Shwari loan/savings, informational balance/mini-statement ignores.
    // 5: date-first till withdrawals and Pochi la Biashara business-account messages.
    // 6: broader balance-enquiry and mini-statement ignores, plus stale review cleanup on backfill.
    // 7: generic capture only trusts real codes, the M-PESA balance, and dated-with-time dates
    //    (a Fuliza "due on" date was being used as the transaction date).
    override val version: Int = 7

    override val senderIds: Set<String> = setOf("MPESA", "M-PESA")

    private val normalizedSenders = senderIds.map(::normalizeSender).toSet()

    /**
     * Sender ID only. Safaricom sends from the alphanumeric ID "MPESA", which ordinary phones
     * can't use — so a look-alike "Confirmed. Ksh…" text from a phone number is rejected even
     * if its body mentions M-PESA.
     */
    override fun matches(sender: String, body: String): Boolean =
        normalizeSender(sender) in normalizedSenders

    override fun parse(sender: String, body: String, timestamp: Long): Transaction? {
        // A message the user taught us is classified before any built-in shape.
        for (template in rules.snapshot.templates) {
            if (!MessageTemplate.matches(template.pattern, body)) continue
            val extracted = genericExtract(body, timestamp) ?: continue
            // What the user taught beats the generic keyword guess at type, kind and direction.
            return toTransaction(extracted, body, timestamp)
                .withLabel(template.label, extracted.direction)
                .copy(category = template.category, needsReview = false)
        }
        for ((pattern, extractor) in patterns) {
            val matcher = pattern.matcher(body)
            if (matcher.find()) {
                return extractor(matcher, body, timestamp)
            }
        }
        // Unknown shapes from the real M-PESA sender are kept rather than silently dropped, but
        // only the balance chain sees them until the user labels them.
        val extracted = genericExtract(body, timestamp) ?: return null
        return toTransaction(extracted, body, timestamp, needsReview = true)
    }

    private data class Extracted(
        val code: String,
        val amount: Double,
        val direction: Direction,
        val kind: TransactionKind,
        val counterparty: String,
        val balanceAfter: Double?,
        val bodyTimestamp: Long?,
        val reversesId: String? = null
    )

    private val patterns: List<Pair<Pattern, (java.util.regex.Matcher, String, Long) -> Transaction?>> =
        listOf(
            // Informational messages from the real M-PESA sender: recognised so the generic
            // capture below cannot turn a balance enquiry or mini statement into a transaction.
            // "SX16TEST16 Confirmed. Your account balance was: M-PESA Account : Ksh148.63 …"
            Pattern.compile(
                """(?i)^\s*([A-Z0-9]{10})\s+(?:Confirmed\.?\s*)?(?:Your\s+)?(?:M-PESA\s+)?account balance (?:was|is):?""",
                Pattern.DOTALL
            ) to { _, _, _ -> null },

            // "UX12TEST12\n[20260608; ;Unit Trust Invest; …;Ksh10.00]Completed … Transaction cost, Ksh0.00."
            // Some sends put "Confirmed." or a period after "Completed" before the next line.
            Pattern.compile(
                """(?is)^\s*([A-Z0-9]{10})\s+(?:Confirmed\.?\s*)?(?:\[\d{4}[^\]]*\]Completed\.?\s*)+""",
                Pattern.DOTALL
            ) to { _, _, _ -> null },

            // Sent to person (fee usually present):
            // "TX04TEST04 Confirmed. Ksh500.00 sent to JOHN DOE 0712345678 on 1/7/26 at 3:15 PM. New M-PESA balance is Ksh1,200.00. Transaction cost, Ksh0.00."
            Pattern.compile(
                """(?i)([A-Z0-9]{10})\s+Confirmed\.\s*Ksh([\d,]+\.?\d*)\s+sent to\s+(.+?)\s+on\s+(\d{1,2}/\d{1,2}/\d{2,4}).*?New M-PESA balance is Ksh([\d,]+\.?\d*)""",
                Pattern.DOTALL
            ) to { m, body, smsTs ->
                toTransaction(
                    Extracted(
                        code = m.group(1),
                        amount = parseAmount(m.group(2)),
                        direction = Direction.OUT,
                        kind = if (FOR_ACCOUNT.matcher(body).find()) TransactionKind.PAYBILL else TransactionKind.SEND_MONEY,
                        counterparty = m.group(3).trim(),
                        balanceAfter = parseAmount(m.group(5)),
                        bodyTimestamp = parseMpesaDate(m.group(4), body, smsTs)
                    ),
                    body,
                    smsTs
                )
            },

            // M-PESA Ratiba / standing order (paybill-like, fee reported in the same shape):
            // "UX23TEST23 Confirmed M-PESA Ratiba. Ksh500.00 sent to ICEA Lion Life Assurance Ltd-PRS
            //  for account 80000/00000 on 10/11/26 at 3:00 PM New M-PESA balance is Ksh770.20.
            //  Transaction cost Ksh10.00.Amount. you can transact within the day is 499,500.00."
            Pattern.compile(
                """(?i)([A-Z0-9]{10})\s+Confirmed\.?\s*(?:M-PESA\s+)?Ratiba\.\s*Ksh([\d,]+\.?\d*)\s+sent to\s+(.+?)\s+on\s+(\d{1,2}/\d{1,2}/\d{2,4}).*?New M-PESA balance is Ksh([\d,]+\.?\d*)""",
                Pattern.DOTALL
            ) to { m, body, smsTs ->
                toTransaction(
                    Extracted(
                        code = m.group(1),
                        amount = parseAmount(m.group(2)),
                        direction = Direction.OUT,
                        kind = TransactionKind.PAYBILL,
                        counterparty = m.group(3).trim(),
                        balanceAfter = parseAmount(m.group(5)),
                        bodyTimestamp = parseMpesaDate(m.group(4), body, smsTs)
                    ),
                    body,
                    smsTs
                )
            },

            // Received from person (fee typically absent):
            // "ABC12DE34F Confirmed. You have received Ksh1,000.00 from JANE DOE 0722334455 on 1/7/26 at 2:00 PM. New M-PESA balance is Ksh2,200.00."
            Pattern.compile(
                """(?i)([A-Z0-9]{10})\s+Confirmed\.\s*You have received Ksh([\d,]+\.?\d*)\s+from\s+(.+?)\s+on\s+(\d{1,2}/\d{1,2}/\d{2,4}).*?New M-PESA balance is Ksh([\d,]+\.?\d*)""",
                Pattern.DOTALL
            ) to { m, body, smsTs ->
                toTransaction(
                    Extracted(
                        code = m.group(1),
                        amount = parseAmount(m.group(2)),
                        direction = Direction.IN,
                        kind = TransactionKind.RECEIVED,
                        counterparty = m.group(3).trim(),
                        balanceAfter = parseAmount(m.group(5)),
                        bodyTimestamp = parseMpesaDate(m.group(4), body, smsTs)
                    ),
                    body,
                    smsTs
                )
            },

            // Pochi la Biashara: money received into the business account (not M-PESA).
            // The business balance is a separate ledger, so it is deliberately not stored as
            // balanceAfter — that field feeds the M-PESA balance chain and gap detection.
            // "RX19TEST19 Confirmed.You have received Ksh90.00 from MARY ATIENO on 24/11/23 at 2:44 PM
            //  New business balance is Ksh5,250.00. To access your funds, Dial *334# …"
            Pattern.compile(
                """(?i)([A-Z0-9]{10})\s+Confirmed\.?\s*You have received Ksh([\d,]+\.?\d*)\s+from\s+(.+?)\s+on\s+(\d{1,2}/\d{1,2}/\d{2,4}).*?New business balance is Ksh([\d,]+\.?\d*)""",
                Pattern.DOTALL
            ) to { m, body, smsTs ->
                toTransaction(
                    Extracted(
                        code = m.group(1),
                        amount = parseAmount(m.group(2)),
                        direction = Direction.IN,
                        kind = TransactionKind.RECEIVED,
                        counterparty = m.group(3).trim(),
                        balanceAfter = null,
                        bodyTimestamp = parseMpesaDate(m.group(4), body, smsTs)
                    ),
                    body,
                    smsTs
                )
            },

            // M-PESA → Pochi business account: a self-transfer, not spending. The M-PESA balance
            // (not the business balance) is the one that belongs in the balance chain.
            // "RX18TEST18 Confirmed, Ksh210.00 has been moved from your M-PESA account to your
            //  business account on 24/11/23 at 2:54 PM.. New business balance is Ksh5,460.00.
            //  New M-PESA balance is Ksh1,311.00. Transaction cost, Ksh0.00."
            Pattern.compile(
                """(?i)([A-Z0-9]{10})\s+Confirmed[,.]?\s*Ksh([\d,]+\.?\d*)\s+has been moved from your M-PESA account to your business account\s+on\s+(\d{1,2}/\d{1,2}/\d{2,4}).*?New M-PESA balance is Ksh([\d,]+\.?\d*)""",
                Pattern.DOTALL
            ) to { m, body, smsTs ->
                toTransaction(
                    Extracted(
                        code = m.group(1),
                        amount = parseAmount(m.group(2)),
                        direction = Direction.OUT,
                        kind = TransactionKind.OTHER,
                        counterparty = "Business account",
                        balanceAfter = parseAmount(m.group(4)),
                        bodyTimestamp = parseMpesaDate(m.group(3), body, smsTs)
                    ),
                    body,
                    smsTs
                )
            },

            // Pochi la Biashara: money sent from the business account to a person. There is no
            // M-PESA balance in the message, so keep balanceAfter null for the same reason above.
            // "RX17TEST17 Confirmed. Ksh650.00 sent to JOHN KAMAU on 17/12/23 at 2:58 PM.
            //  New business balance is Ksh463.00. Transaction cost, Ksh13.00. …"
            Pattern.compile(
                """(?i)([A-Z0-9]{10})\s+Confirmed\.?\s*Ksh([\d,]+\.?\d*)\s+sent to\s+(.+?)\s+on\s+(\d{1,2}/\d{1,2}/\d{2,4}).*?New business balance is Ksh([\d,]+\.?\d*)""",
                Pattern.DOTALL
            ) to { m, body, smsTs ->
                toTransaction(
                    Extracted(
                        code = m.group(1),
                        amount = parseAmount(m.group(2)),
                        direction = Direction.OUT,
                        kind = TransactionKind.SEND_MONEY,
                        counterparty = m.group(3).trim(),
                        balanceAfter = null,
                        bodyTimestamp = parseMpesaDate(m.group(4), body, smsTs)
                    ),
                    body,
                    smsTs
                )
            },

            // Paybill / till payment (fee often present):
            // "XYZ98AB76C Confirmed. Ksh450.00 paid to KPLC PREPAID. on 1/7/26 at 10:00 AM. New M-PESA balance is Ksh750.00. Transaction cost, Ksh15.00."
            // The merchant name is usually followed by "." before " on <date>" — the optional `\.?`
            // keeps the body date in that case. Without it the date was dropped and the SMS delivery
            // time (with seconds) was used, making this row sort after same-minute siblings.
            Pattern.compile(
                """(?i)([A-Z0-9]{10})\s+Confirmed\.\s*Ksh([\d,]+\.?\d*)\s+paid to\s+(.+?)(?:\.?\s+on\s+(\d{1,2}/\d{1,2}/\d{2,4})|\.).*?New M-PESA balance is Ksh([\d,]+\.?\d*)""",
                Pattern.DOTALL
            ) to { m, body, smsTs ->
                toTransaction(
                    Extracted(
                        code = m.group(1),
                        amount = parseAmount(m.group(2)),
                        direction = Direction.OUT,
                        kind = TransactionKind.BUY_GOODS,
                        counterparty = m.group(3).trim().trimEnd('.'),
                        balanceAfter = parseAmount(m.group(5)),
                        bodyTimestamp = m.group(4)?.let { parseMpesaDate(it, body, smsTs) }
                    ),
                    body,
                    smsTs
                )
            },

            // Withdrawal (fee usually present):
            // "QWE11RTY22 Confirmed. Ksh2,000.00 withdrawn from Agent AMOS SHOP on 1/7/26 at 4:30 PM. New M-PESA balance is Ksh500.00. Transaction cost, Ksh28.00."
            Pattern.compile(
                """(?i)([A-Z0-9]{10})\s+Confirmed\.\s*Ksh([\d,]+\.?\d*)\s+withdrawn from\s+(.+?)\s+on\s+(\d{1,2}/\d{1,2}/\d{2,4}).*?New M-PESA balance is Ksh([\d,]+\.?\d*)""",
                Pattern.DOTALL
            ) to { m, body, smsTs ->
                toTransaction(
                    Extracted(
                        code = m.group(1),
                        amount = parseAmount(m.group(2)),
                        direction = Direction.OUT,
                        kind = TransactionKind.WITHDRAWAL,
                        counterparty = m.group(3).trim(),
                        balanceAfter = parseAmount(m.group(5)),
                        bodyTimestamp = parseMpesaDate(m.group(4), body, smsTs)
                    ),
                    body,
                    smsTs
                )
            },

            // Date-first till withdrawal (verb is "Withdraw", not "withdrawn"):
            // "TX13TEST13 Confirmed.on 31/5/25 at 4:10 PMWithdraw Ksh1,600.00 from
            //  2003643 - Rossnet ltd Testimony Enterprises Agg New M-PESA balance is Ksh3,219.12.
            //  Transaction cost, Ksh29.00. …"
            Pattern.compile(
                """(?i)([A-Z0-9]{10})\s+Confirmed\.?\s*on\s+(\d{1,2}/\d{1,2}/\d{2,4})\s+at\s+\d{1,2}:\d{2}\s*[AP]M\s*Withdraw\s+Ksh([\d,]+\.?\d*)\s+from\s+(.+?)\s+New M-PESA balance is Ksh([\d,]+\.?\d*)""",
                Pattern.DOTALL
            ) to { m, body, smsTs ->
                toTransaction(
                    Extracted(
                        code = m.group(1),
                        amount = parseAmount(m.group(3)),
                        direction = Direction.OUT,
                        kind = TransactionKind.WITHDRAWAL,
                        counterparty = m.group(4).trim(),
                        balanceAfter = parseAmount(m.group(5)),
                        bodyTimestamp = parseMpesaDate(m.group(2), body, smsTs)
                    ),
                    body,
                    smsTs
                )
            },

            // Airtime purchase:
            // "AIR55TIME66 Confirmed. You bought Ksh100.00 of airtime on 1/7/26 at 9:00 AM. New M-PESA balance is Ksh400.00."
            Pattern.compile(
                """(?i)([A-Z0-9]{10})\s+Confirmed\.\s*You bought Ksh([\d,]+\.?\d*)\s+of airtime.*?on\s+(\d{1,2}/\d{1,2}/\d{2,4}).*?New M-PESA balance is Ksh([\d,]+\.?\d*)""",
                Pattern.DOTALL
            ) to { m, body, smsTs ->
                toTransaction(
                    Extracted(
                        code = m.group(1),
                        amount = parseAmount(m.group(2)),
                        direction = Direction.OUT,
                        kind = TransactionKind.AIRTIME,
                        counterparty = "Airtime",
                        balanceAfter = parseAmount(m.group(4)),
                        bodyTimestamp = parseMpesaDate(m.group(3), body, smsTs)
                    ),
                    body,
                    smsTs
                )
            },

            // Cash deposit at an agent (date comes first in this shape):
            // "UX06TEST06 Confirmed. On 25/10/26 at 6:27 PM Give Ksh1,500.00 cash to Corner Shop Agent
            //  along Main Road New M-PESA balance is Ksh1,616.20. You can now access M-PESA via *334#"
            Pattern.compile(
                """(?i)([A-Z0-9]{10})\s+Confirmed\.\s*On\s+(\d{1,2}/\d{1,2}/\d{2,4})\s+at\s+\d{1,2}:\d{2}\s*[AP]M\s+Give\s+Ksh([\d,]+\.?\d*)\s+cash to\s+(.+?)\s+New M-PESA balance is Ksh([\d,]+\.?\d*)""",
                Pattern.DOTALL
            ) to { m, body, smsTs ->
                toTransaction(
                    Extracted(
                        code = m.group(1),
                        amount = parseAmount(m.group(3)),
                        direction = Direction.IN,
                        kind = TransactionKind.DEPOSIT,
                        counterparty = m.group(4).trim(),
                        balanceAfter = parseAmount(m.group(5)),
                        bodyTimestamp = parseMpesaDate(m.group(2), body, smsTs)
                    ),
                    body,
                    smsTs
                )
            },

            // Dividend (note "Your new Account balance", not "New M-PESA balance"):
            // "UX07TEST07 Confirmed.  You have received a dividend payment from 2026 Safaricom Final Dividend from
            //  Stanbic Bank of Ksh38.20 on 2/9/26  at 12:14 PM. Your new Account balance is Ksh1,334.20."
            Pattern.compile(
                """(?i)([A-Z0-9]{10})\s+Confirmed\.\s*You have received a dividend payment from\s+(.+?)\s+of Ksh([\d,]+\.?\d*)\s+on\s+(\d{1,2}/\d{1,2}/\d{2,4}).*?(?:New M-PESA|Your new)\s+(?:account\s+)?balance is Ksh([\d,]+\.?\d*)""",
                Pattern.DOTALL
            ) to { m, body, smsTs ->
                toTransaction(
                    Extracted(
                        code = m.group(1),
                        amount = parseAmount(m.group(3)),
                        direction = Direction.IN,
                        kind = TransactionKind.DIVIDEND,
                        // "2026 Safaricom Final Dividend from Stanbic Bank" → the dividend, not the paying bank.
                        counterparty = m.group(2).trim().substringBefore(" from ").ifBlank { m.group(2).trim() },
                        balanceAfter = parseAmount(m.group(5)),
                        bodyTimestamp = parseMpesaDate(m.group(4), body, smsTs)
                    ),
                    body,
                    smsTs
                )
            },

            // M-Shwari loan disbursement: borrowing from your own loan wallet, not income.
            // "SX15TEST15 Confirmed. Your M-Shwari loan has been approved on 29/11/24 3:07 PM and
            //  Ksh2,955.00 less excise duty has been deposited to your M-PESA account. New M-PESA
            //  balance is Ksh3,116.66. Did you know you can top up your M-Shwari loan once …"
            Pattern.compile(
                """(?i)([A-Z0-9]{10})\s+Confirmed\.\s*Your\s+M-Shwari\s+loan\s+has\s+been\s+approved\s+on\s+(\d{1,2}/\d{1,2}/\d{2,4}).*?Ksh([\d,]+\.?\d*)\s+less\s+excise\s+duty\s+has\s+been\s+deposited\s+to\s+your\s+M-PESA\s+account.*?New\s+M-PESA\s+balance\s+is\s+Ksh([\d,]+\.?\d*)""",
                Pattern.DOTALL
            ) to { m, body, smsTs ->
                toTransaction(
                    Extracted(
                        code = m.group(1),
                        amount = parseAmount(m.group(3)),
                        direction = Direction.IN,
                        kind = TransactionKind.OTHER,
                        counterparty = "M-Shwari loan",
                        balanceAfter = parseAmount(m.group(4)),
                        bodyTimestamp = parseMpesaDate(m.group(2), body, smsTs)
                    ),
                    body,
                    smsTs
                )
            },

            // Transfer into an own wallet (M-Shwari savings, Mali, Ziidi, …). The counterparty is
            // left general so SelfTransferDetector decides whether it is a real self-transfer.
            // "SX14TEST14 Confirmed.Ksh225.00 transferred to M-Shwari account on 29/11/24 at 3:06 PM.
            //  M-PESA balance is Ksh161.66 .New M-Shwari saving account balance is Ksh225.00.
            //  Transaction cost Ksh.0.00"
            Pattern.compile(
                """(?i)([A-Z0-9]{10})\s+Confirmed\.?\s*Ksh([\d,]+\.?\d*)\s+transferred\s+to\s+(.+?)\s+on\s+(\d{1,2}/\d{1,2}/\d{2,4}).*?M-PESA\s+balance\s+is\s+Ksh([\d,]+\.?\d*)""",
                Pattern.DOTALL
            ) to { m, body, smsTs ->
                toTransaction(
                    Extracted(
                        code = m.group(1),
                        amount = parseAmount(m.group(2)),
                        direction = Direction.OUT,
                        kind = TransactionKind.OTHER,
                        counterparty = m.group(3).trim(),
                        balanceAfter = parseAmount(m.group(5)),
                        bodyTimestamp = parseMpesaDate(m.group(4), body, smsTs)
                    ),
                    body,
                    smsTs
                )
            },

            // Reversal, either direction. "debited" = money you'd received was taken back;
            // "credited" = a payment you made was refunded.
            // "UX09TEST09  confirmed. Reversal of transaction UX10TEST10 has been successfully reversed  on 21/1/26
            //  at 5:02 PM and Ksh50.00 is debited from your M-PESA account. New M-PESA account balance is Ksh1,052.16."
            // "UX11TEST11 confirmed. Reversal of transaction UX08TEST08 has been successfully reversed  on 19/3/26
            //  at 8:05 AM and Ksh544.00 is credited to your M-PESA account. New M-PESA account balance is Ksh3,057.75."
            Pattern.compile(
                """(?i)([A-Z0-9]{10})\s+confirmed\.\s*Reversal of transaction\s+([A-Z0-9]{10})\s+has been successfully reversed\s+on\s+(\d{1,2}/\d{1,2}/\d{2,4}).*?Ksh([\d,]+\.?\d*)\s+is\s+(debited|credited)\b.*?New M-PESA\s+(?:account\s+)?balance is Ksh([\d,]+\.?\d*)""",
                Pattern.DOTALL
            ) to { m, body, smsTs ->
                val original = m.group(2).uppercase(Locale.US)
                toTransaction(
                    Extracted(
                        code = m.group(1),
                        amount = parseAmount(m.group(4)),
                        direction = if (m.group(5).equals("credited", ignoreCase = true)) Direction.IN else Direction.OUT,
                        kind = TransactionKind.REVERSAL,
                        counterparty = "Reversal of $original",
                        balanceAfter = parseAmount(m.group(6)),
                        bodyTimestamp = parseMpesaDate(m.group(3), body, smsTs),
                        reversesId = original
                    ),
                    body,
                    smsTs
                )
            }
        )

    private fun toTransaction(
        extracted: Extracted,
        body: String,
        smsTimestamp: Long,
        needsReview: Boolean = false
    ): Transaction {
        val counterparty = extracted.counterparty
        // Default type from message direction; overridden below for self-wallet transfers.
        var type = when (extracted.direction) {
            Direction.IN -> TransactionType.INCOME
            Direction.OUT -> TransactionType.EXPENSE
        }
        // Fix double-counting: MALI / ZIIDI / M-SHWARI / etc. must never sum into income/expense.
        if (SelfTransferDetector.isSelfTransfer(counterparty) ||
            rules.snapshot.ownAccountMatcher(counterparty)
        ) {
            type = TransactionType.TRANSFER
        }
        // A lender the user labelled: borrowing and repaying are loans, never income or spending.
        val loan = extracted.kind != TransactionKind.REVERSAL && rules.snapshot.isLoanAccount(counterparty)
        if (loan) type = TransactionType.TRANSFER
        var category = CategoryClassifier.classify(counterparty, body)
        rules.snapshot.categoryFor(counterparty)?.let { category = it }
        return Transaction(
            id = extracted.code.uppercase(Locale.US),
            source = sourceName,
            amount = extracted.amount,
            direction = extracted.direction,
            type = type,
            kind = if (loan) TransactionKind.LOAN else extracted.kind,
            counterparty = counterparty,
            category = category,
            balanceAfter = extracted.balanceAfter,
            feeAmount = parseFee(body),
            timestamp = extracted.bodyTimestamp ?: smsTimestamp,
            rawMessage = body,
            reversesId = extracted.reversesId,
            needsReview = needsReview
        )
    }

    /**
     * Best-effort extraction for a confirmed M-PESA message whose shape no built-in parser knows.
     * Requires a reference code and an amount so ordinary OTP/marketing texts stay ignored.
     */
    private fun genericExtract(body: String, smsTimestamp: Long): Extracted? {
        val code = GENERIC_CODE.find(body)?.groupValues?.get(1) ?: return null
        val amount = GENERIC_AMOUNT.find(body)?.groupValues?.get(1)?.let(::parseAmount) ?: return null
        if (amount <= 0.0) return null
        val balance = GENERIC_BALANCE.find(body)?.groupValues?.get(1)?.let(::parseAmount)
        val direction = when {
            IN_CUES.containsMatchIn(body) -> Direction.IN
            OUT_CUES.containsMatchIn(body) -> Direction.OUT
            else -> Direction.OUT
        }
        val counterparty = COUNTERPARTY_PATTERNS.firstNotNullOfOrNull { pattern ->
            pattern.find(body)?.groupValues?.get(1)?.trim()?.trimEnd('.')?.takeIf { it.isNotBlank() }
        } ?: RuleKeys.UNKNOWN_PARTY
        // Only a date written with its time is the transaction date; a bare date is often something
        // else ("due on 26/12/26"). A date after the SMS arrived can't be when it happened either.
        val date = GENERIC_DATE_TIME.find(body)?.groupValues?.get(1)
            ?.let { parseMpesaDate(it, body, smsTimestamp) }
            ?.takeIf { it <= smsTimestamp + ONE_DAY_MS }
        return Extracted(
            code = code.uppercase(Locale.US),
            amount = amount,
            direction = direction,
            kind = TransactionKind.OTHER,
            counterparty = counterparty,
            balanceAfter = balance,
            bodyTimestamp = date
        )
    }

    /**
     * Extracts "Transaction cost, Ksh X.XX" when present (sends, withdrawals, paybill/till).
     * Returns null when the fragment is missing (typical for receive messages).
     */
    private fun parseFee(body: String): Double? {
        val matcher = FEE_PATTERN.matcher(body)
        if (!matcher.find()) return null
        return parseAmount(matcher.group(1))
    }

    private fun parseAmount(raw: String): Double =
        raw.replace(",", "").toDoubleOrNull() ?: 0.0

    private fun parseMpesaDate(datePart: String, body: String, smsTimestamp: Long): Long {
        val timeMatch = TIME_PATTERN.matcher(body)
        val timePart = if (timeMatch.find()) timeMatch.group(1) else "12:00 AM"
        val combined = "$datePart $timePart"
        for (format in DATE_FORMATS) {
            try {
                val parsed = format.parse(combined)
                if (parsed != null) return parsed.time
            } catch (_: Exception) {
                // try next format
            }
        }
        return smsTimestamp
    }

    companion object {
        private val FEE_PATTERN: Pattern =
            Pattern.compile("""(?i)Transaction cost,?\s*Ksh\.?\s*([\d,]+\.?\d*)""")

        // Paybill confirmations read "sent to KPLC PREPAID for account 123…"; plain sends don't.
        private val FOR_ACCOUNT: Pattern = Pattern.compile("""(?i)sent to\s+.+?\s+for account""")

        private val TIME_PATTERN: Pattern =
            Pattern.compile("""(?i)at\s+(\d{1,2}:\d{2}\s*[AP]M)""")

        private val DATE_FORMATS = listOf(
            SimpleDateFormat("d/M/yy h:mm a", Locale.US),
            SimpleDateFormat("d/M/yyyy h:mm a", Locale.US),
            SimpleDateFormat("d/M/yy hh:mm a", Locale.US),
            SimpleDateFormat("d/M/yyyy hh:mm a", Locale.US)
        )

        // M-PESA codes are 10 uppercase letters and digits with at least one of each, so an
        // ordinary 10-letter word ("Additional…") at the start of a promo is never a code.
        private val GENERIC_CODE = Regex("""^\s*(?=[A-Z0-9]*\d)(?=[A-Z0-9]*[A-Z])([A-Z0-9]{10})\b""")
        private val GENERIC_AMOUNT = Regex("""(?i)Ksh\s*([\d,]+\.?\d*)""")
        // Only the M-PESA balance may enter the balance chain; other wallets' balances in the same
        // message (M-Shwari, Lock Savings, business, loan) would corrupt it.
        private val GENERIC_BALANCE = Regex(
            """(?i)(?:M-PESA\s+(?:account\s+)?balance\s+is|Your\s+new\s+Account\s+balance\s+is)\s*:?\s*Ksh\s*([\d,]+\.?\d*)"""
        )
        private val GENERIC_DATE_TIME = Regex("""(?i)(\d{1,2}/\d{1,2}/\d{2,4})\s*(?:at\s+)?\d{1,2}:\d{2}\s*[AP]M""")
        private const val ONE_DAY_MS = 24L * 60 * 60 * 1000
        private val IN_CUES = Regex("""(?i)\b(received|credited|deposit|given)\b|give\s+Ksh""")
        private val OUT_CUES = Regex("""(?i)\b(sent|paid|withdrawn|bought|debited|transferred)\b""")
        private val COUNTERPARTY_PATTERNS = listOf(
            Regex("""(?is)sent to\s+(.+?)\s+(?:for account\b|on\b|New M-PESA)"""),
            Regex("""(?is)paid to\s+(.+?)(?:\s+on\b|\.)"""),
            Regex("""(?is)received\s+Ksh[\d,.]+\s+from\s+(.+?)\s+on\b"""),
            Regex("""(?is)withdrawn from\s+(.+?)\s+on\b"""),
            Regex("""(?is)give\s+Ksh[\d,.]+\s+cash to\s+(.+?)\s+New M-PESA"""),
            Regex("""(?is)\bfrom\s+(.+?)\s+on\b""")
        )
    }
}

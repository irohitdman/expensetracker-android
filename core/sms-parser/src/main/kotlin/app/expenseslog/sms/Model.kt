package app.expenseslog.sms

import java.time.LocalDateTime

enum class Direction { DEBIT, CREDIT }

enum class Channel { UPI, CARD, BANK_TRANSFER, ATM, AUTO_DEBIT, WALLET, OTHER }

enum class InstrumentType { ACCOUNT, CREDIT_CARD, DEBIT_CARD, WALLET, UPI_LITE, UNKNOWN }

/** Amounts are in paise so money never goes through floating point. */
data class ParsedTransaction(
    val amountPaise: Long,
    val direction: Direction,
    val channel: Channel,
    val instrumentType: InstrumentType,
    val last4: String?,
    val bank: String?,
    /** Merchant or person name as written in the SMS, cleaned up. */
    val counterparty: String?,
    /** UPI id such as `zomato@hdfcbank`, lowercased. */
    val vpa: String?,
    val occurredAt: LocalDateTime,
    /** True when the date or time came from the SMS received time, not the text. */
    val occurredAtFromReceivedTime: Boolean,
    val reference: String?,
    val balancePaise: Long?,
    val availableLimitPaise: Long?,
    val isRefund: Boolean,
    val isCardBillPayment: Boolean,
)

enum class IgnoreReason {
    OTP,
    NOT_FINANCIAL_SENDER,
    PROMOTIONAL,
    REMINDER_OR_MANDATE,
    FAILED_OR_DECLINED,
    BALANCE_OR_STATEMENT,
    NOT_A_TRANSACTION,
}

sealed interface SmsParseResult {
    data class Transaction(val txn: ParsedTransaction) : SmsParseResult

    /** Not a transaction. The SMS must not be stored. */
    data class Ignored(val reason: IgnoreReason) : SmsParseResult

    /** Looks like a money movement but could not be fully parsed: goes to the Review list. */
    data class Unparsed(val reason: String, val bank: String?, val amountPaise: Long?) : SmsParseResult
}

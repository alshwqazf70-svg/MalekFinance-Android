package com.malekfinance

import com.malekfinance.voice.ParsedTransaction
import com.malekfinance.voice.VoiceCommandType
import com.malekfinance.voice.VoiceTransactionParser

data class FinanceAssistantExample(val group: String, val title: String, val phrase: String, val expected: VoiceCommandType)
data class FinanceIntentPreview(val title: String, val detail: String, val mutation: Boolean)

/** Presentation helpers only. Same parser; no database, microphone, cloud, or automatic saving. */
object FinanceAssistantStudio {
    val examples = listOf(
        FinanceAssistantExample("سجّل", "مصروف يومي", "صرفت ألف وخمسمية ريال بنزين", VoiceCommandType.TRANSACTION),
        FinanceAssistantExample("سجّل", "دخل جديد", "استلمت خمسين ألف ريال راتب", VoiceCommandType.TRANSACTION),
        FinanceAssistantExample("سجّل", "شراء بالدين", "ألف حق قات عبده مهدي", VoiceCommandType.DEBT_CREATE_DRAFT),
        FinanceAssistantExample("اسأل", "الرصيد المتاح", "كم رصيدي؟", VoiceCommandType.BALANCE_QUERY),
        FinanceAssistantExample("اسأل", "مصروفاتي", "كم صرفت اليوم؟", VoiceCommandType.SPENDING_QUERY),
        FinanceAssistantExample("اسأل", "دخلي", "كم دخلي هذا الشهر؟", VoiceCommandType.INCOME_QUERY),
        FinanceAssistantExample("خطّط", "فواتيري القادمة", "الفواتير القادمة", VoiceCommandType.UPCOMING_BILLS_QUERY),
        FinanceAssistantExample("خطّط", "حالة الميزانيات", "حالة الميزانية", VoiceCommandType.BUDGET_STATUS_QUERY),
        FinanceAssistantExample("خطّط", "رصيد الادخار", "رصيد الادخار", VoiceCommandType.SAVINGS_BALANCE_QUERY),
        FinanceAssistantExample("راجع", "آخر الحركات", "آخر العمليات", VoiceCommandType.RECENT_TRANSACTIONS_QUERY),
        FinanceAssistantExample("راجع", "المستحق عليّ", "كم علي ديون؟", VoiceCommandType.DEBT_OWED_BY_ME_QUERY),
        FinanceAssistantExample("راجع", "المستحق لي", "كم مستحق لي؟", VoiceCommandType.DEBT_OWED_TO_ME_QUERY)
    )
    private val queries = setOf(VoiceCommandType.BALANCE_QUERY, VoiceCommandType.SPENDING_QUERY, VoiceCommandType.INCOME_QUERY,
        VoiceCommandType.SUMMARY_QUERY, VoiceCommandType.RECENT_TRANSACTIONS_QUERY, VoiceCommandType.DEBT_OWED_BY_ME_QUERY,
        VoiceCommandType.DEBT_OWED_TO_ME_QUERY, VoiceCommandType.SAVINGS_BALANCE_QUERY, VoiceCommandType.UPCOMING_BILLS_QUERY, VoiceCommandType.BUDGET_STATUS_QUERY)
    fun preview(text: String): FinanceIntentPreview? {
        if (text.isBlank()) return null
        val result: ParsedTransaction = VoiceTransactionParser.parse(text)
        val title = when (result.command) {
            VoiceCommandType.BALANCE_QUERY -> "سؤال عن الرصيد"
            VoiceCommandType.SPENDING_QUERY -> "سؤال عن المصروفات"
            VoiceCommandType.INCOME_QUERY -> "سؤال عن الدخل"
            VoiceCommandType.SUMMARY_QUERY -> "ملخص مالي"
            VoiceCommandType.RECENT_TRANSACTIONS_QUERY -> "استعراض أحدث السجلات"
            VoiceCommandType.DEBT_OWED_BY_ME_QUERY -> "ديون مستحقة عليك"
            VoiceCommandType.DEBT_OWED_TO_ME_QUERY -> "ديون مستحقة لك"
            VoiceCommandType.SAVINGS_BALANCE_QUERY -> "رصيد الادخار"
            VoiceCommandType.UPCOMING_BILLS_QUERY -> "استعراض الفواتير"
            VoiceCommandType.BUDGET_STATUS_QUERY -> "حالة الميزانيات"
            VoiceCommandType.TRANSFER_DRAFT -> "مسودة تحويل"
            VoiceCommandType.DEBT_CREATE_DRAFT -> if (result.isCreditPurchase) "مسودة شراء بالدين" else "مسودة دين"
            VoiceCommandType.DEBT_PAYMENT_DRAFT -> "مسودة دفعة دين"
            VoiceCommandType.SAVINGS_CONTRIBUTION_DRAFT -> "مسودة مساهمة ادخار"
            VoiceCommandType.SAVINGS_WITHDRAWAL_DRAFT -> "مسودة سحب ادخار"
            VoiceCommandType.BILL_PAYMENT_DRAFT -> "مسودة دفع فاتورة"
            VoiceCommandType.CANCEL_DRAFT -> "إلغاء المسودة الحالية"
            VoiceCommandType.CORRECT_AMOUNT -> "تصحيح مبلغ المسودة"
            VoiceCommandType.TRANSACTION -> when(result.kind) { "INCOME" -> "مسودة دخل"; "EXPENSE" -> "مسودة مصروف"; else -> "عبارة تحتاج توضيحاً" }
        }
        val mutation = result.command !in queries && result.command != VoiceCommandType.CANCEL_DRAFT
        val detail = when {
            result.command in queries -> "قراءة من سجلاتك فقط، دون إنشاء عملية. اضغط مراجعة العبارة لعرض الإجابة."
            result.command == VoiceCommandType.CANCEL_DRAFT -> "لن يُحذف سجل محفوظ."
            result.amount == null -> "الفهم أولي؛ قد تحتاج إلى مبلغ أو بيانات إضافية في المراجعة."
            else -> "المبلغ المفهوم: ${result.amount} · راجع العملة والمحفظة والتصنيف قبل أي حفظ."
        }
        return FinanceIntentPreview(title, detail, mutation)
    }
    fun rememberPhrase(history: List<String>, phrase: String): List<String> {
        val clean = phrase.trim()
        if (clean.isEmpty()) return history
        return (listOf(clean) + history.filter { it != clean }).take(6)
    }
}

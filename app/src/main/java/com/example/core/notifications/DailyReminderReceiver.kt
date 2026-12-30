package com.example.core.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.core.currency.CurrencyEngine
import com.example.core.database.AppDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class DailyReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope.launch {
            try {
                val db = AppDatabase.getInstance(context, scope)
                val overdue = db.debtDao().getOverdueDebts(System.currentTimeMillis())
                val (dayStart, dayEnd) = CurrencyEngine.dayBounds(0)
                val todayTxs = db.transactionDao().getTransactionsBetweenOnce(dayStart, dayEnd)
                val todayExpensesCount = todayTxs.count { it.type == "EXPENSE" }

                if (overdue.isNotEmpty()) {
                    NotificationHelper.postNotification(
                        context = context,
                        channelId = NotificationHelper.CHANNEL_DEBTS,
                        notificationId = 2001,
                        title = "تنبيه: ديون متأخرة",
                        body = "لديك ${overdue.size} دين تجاوز موعد الاستحقاق. افتح قسم الديون للمراجعة."
                    )
                }

                val summaryMsg = if (todayExpensesCount == 0) {
                    "لم تسجل أي مصاريف اليوم بعد. خذ لحظة لتسجيل مصاريفك في المحاسب الذكي."
                } else {
                    "سجلت اليوم $todayExpensesCount مصروف/مصاريف. راجع ملخصك اليومي للتأكد من دقته."
                }
                NotificationHelper.postNotification(
                    context = context,
                    channelId = NotificationHelper.CHANNEL_DAILY,
                    notificationId = 2002,
                    title = "ملخص وتذكير اليوم",
                    body = summaryMsg
                )
            } finally {
                pendingResult.finish()
            }
        }
    }
}

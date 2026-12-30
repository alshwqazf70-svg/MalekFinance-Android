package com.malekfinance.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.malekfinance.FinanceDatabaseProvider
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.ExistingPeriodicWorkPolicy
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.malekfinance.FinanceBillPolicy
import com.malekfinance.FinanceDb
import com.malekfinance.FinanceBillOperations
import com.malekfinance.R
import com.malekfinance.MainActivity
import java.util.concurrent.TimeUnit

object BillReminderScheduler {
    internal const val CHANNEL_ID = "malek_finance_bill_reminders"

    private fun workName(billId: Long) = "malek-finance-bill-reminder-$billId"

    private val reconciliationMutex = Mutex()

    /** Configure data-layer callbacks and persistent daily recovery on app startup. */
    fun initialize(context: Context) {
        val app = context.applicationContext
        FinanceBillOperations.setReminderUpdater { db, id -> reconcile(app, db, id) }
        WorkManager.getInstance(app).enqueueUniquePeriodicWork(
            "malek-finance-bill-daily-sync", ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<BillReminderSyncWorker>(1, TimeUnit.DAYS).build()
        )
        requestSync(app)
    }

    fun requestSync(context: Context) {
        WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
            "malek-finance-bill-startup-sync", ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<BillReminderSyncWorker>().build()
        )
    }

    suspend fun reconcile(context: Context, db: FinanceDb, billId: Long) = reconciliationMutex.withLock {
        val bill = db.billDao().findById(billId)
        if (bill != null && FinanceBillPolicy.shouldScheduleReminder(bill)) schedule(context, bill.id, bill.nextDueAt)
        else cancel(context, billId)
    }


    fun canPostNotifications(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return false
        val compat = NotificationManagerCompat.from(context)
        if (!compat.areNotificationsEnabled()) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            ensureNotificationChannel(context)
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (manager.getNotificationChannel(CHANNEL_ID)?.importance == NotificationManager.IMPORTANCE_NONE) return false
        }
        return true
    }

    fun ensureNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    "تذكيرات الفواتير",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply { description = "تنبيهات مواعيد الفواتير في MK Finance — إدارة أموالك" }
            )
        }
    }

    fun schedule(context: Context, billId: Long, dueAt: Long) {
        val now = System.currentTimeMillis()
        val reminderAt = FinanceBillPolicy.reminderAt(dueAt, now)
        val request = OneTimeWorkRequestBuilder<BillReminderWorker>()
            .setInputData(workDataOf("billId" to billId, "scheduledDueAt" to dueAt))
            .setInitialDelay((reminderAt - now).coerceAtLeast(0), TimeUnit.MILLISECONDS)
            .addTag(workName(billId))
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            workName(billId),
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    fun cancel(context: Context, billId: Long) {
        WorkManager.getInstance(context).cancelUniqueWork(workName(billId))
    }
}

class BillReminderWorker(
    appContext: Context,
    workerParameters: WorkerParameters
) : CoroutineWorker(appContext, workerParameters) {

    override suspend fun doWork(): Result {
        val billId = inputData.getLong("billId", -1L)
        val scheduledDueAt = inputData.getLong("scheduledDueAt", -1L)
        if (billId <= 0L || scheduledDueAt <= 0L) return Result.failure()

        val db = try {
            FinanceDatabaseProvider.get(applicationContext)
        } catch (_: Exception) {
            return Result.retry()
        }

        try {
            val bill = db.billDao().findById(billId) ?: return Result.success()
            val occurrenceKey = FinanceBillPolicy.occurrenceKey(scheduledDueAt)
            if (!bill.isActive || bill.nextDueAt != scheduledDueAt ||
                bill.lastReminderOccurrenceKey == occurrenceKey
            ) return Result.success()
            val latestBill = db.billDao().findById(billId) ?: return Result.success()
            if (!latestBill.isActive || latestBill.nextDueAt != scheduledDueAt ||
                latestBill.lastReminderOccurrenceKey == occurrenceKey
            ) return Result.success()

            BillReminderScheduler.ensureNotificationChannel(applicationContext)
            if (!BillReminderScheduler.canPostNotifications(applicationContext)) return Result.success()

            val openApp = PendingIntent.getActivity(
                applicationContext,
                billId.hashCode(),
                Intent(applicationContext, MainActivity::class.java)
                    .putExtra("billId", billId)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val now = System.currentTimeMillis()
            val isDue = now >= latestBill.nextDueAt
            val remainingText = FinanceBillPolicy.remainingReminderText(latestBill.nextDueAt, now)
            val notification = NotificationCompat.Builder(applicationContext, BillReminderScheduler.CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_launcher_monochrome)
                .setContentTitle(if (isDue) "فاتورة مستحقة" else "تذكير بموعد فاتورة")
                .setContentText(latestBill.title + " — " + remainingText)
                .setContentIntent(openApp)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .build()

            NotificationManagerCompat.from(applicationContext).notify(billId.hashCode(), notification)
            db.billDao().markReminderDelivered(billId, scheduledDueAt, occurrenceKey)
            return Result.success()
        } catch (_: SecurityException) {
            return Result.success()
        } catch (_: Exception) {
            return Result.retry()
        }
    }
}

/** WorkManager persists this periodic reconciliation through app restarts and device reboot. */
class BillReminderSyncWorker(appContext: Context, parameters: WorkerParameters) : CoroutineWorker(appContext, parameters) {
    override suspend fun doWork(): Result = try {
        val db = FinanceDatabaseProvider.get(applicationContext)
        db.billDao().observeAll().first().forEach { bill ->
            BillReminderScheduler.reconcile(applicationContext, db, bill.id)
        }
        Result.success()
    } catch (cancelled: kotlinx.coroutines.CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        Result.retry()
    }
}

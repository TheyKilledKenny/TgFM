package it.tgfm

import it.tgfm.R
import it.tgfm.Words

import android.app.*
import android.content.Context
import android.content.Intent
import android.os.IBinder
import androidx.core.content.ContextCompat
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update

/** Keeps user-initiated transfers alive while the SAF picker/another app is visible. */
class TransferService: Service() {
 companion object {
  private val active = MutableStateFlow(0)
  suspend fun during(context: Context, transfer: suspend () -> Unit) {
   active.update { it + 1 }
   try {
    ContextCompat.startForegroundService(context, Intent(context, TransferService::class.java))
    transfer()
   } finally { active.update { it - 1 } }
  }
 }
 private val scope = MainScope()
 override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
  val manager = getSystemService(NotificationManager::class.java)
  manager.createNotificationChannel(NotificationChannel("transfer", Words.get(R.string.tgfm_transfers), NotificationManager.IMPORTANCE_LOW))
  val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
  startForeground(1, Notification.Builder(this, "transfer").setSmallIcon(R.drawable.ic_tgfm).setContentTitle(Words.get(R.string.tgfm_transfer_in_progress)).setContentText(Words.get(R.string.tap_to_see_progress_or_cancel)).setContentIntent(open).setOngoing(true).build())
  // Even an already-finished transfer must fulfill Android's foreground start request.
  scope.launch { active.first { it == 0 }; stopSelfResult(startId) }
  return START_NOT_STICKY
 }
 override fun onDestroy() { scope.cancel(); super.onDestroy() }
 override fun onBind(intent: Intent?): IBinder? = null
 override fun onTimeout(startId: Int, fgsType: Int) { stopSelf() }
}

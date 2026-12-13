package com.scooterdash

import android.app.Notification
import android.content.ComponentName
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/**
 * Reads this phone's notifications AND the active media session (Spotify, YouTube Music...).
 * The user must enable "Notification access" for the app once.
 */
class NotifService : NotificationListenerService() {
    private var msm: MediaSessionManager? = null
    private var controller: MediaController? = null

    private val cb = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) = publish()
        override fun onPlaybackStateChanged(state: PlaybackState?) = publish()
    }
    private val sessionsListener =
        MediaSessionManager.OnActiveSessionsChangedListener { list -> attach(list) }

    override fun onListenerConnected() {
        super.onListenerConnected()
        val cn = ComponentName(this, NotifService::class.java)
        msm = getSystemService(MediaSessionManager::class.java)
        try {
            msm?.addOnActiveSessionsChangedListener(sessionsListener, cn)
            attach(msm?.getActiveSessions(cn))
        } catch (e: SecurityException) { /* access not granted yet */ }
        refreshNotifs()
    }

    override fun onListenerDisconnected() {
        msm?.removeOnActiveSessionsChangedListener(sessionsListener)
        controller?.unregisterCallback(cb)
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) = refreshNotifs()
    override fun onNotificationRemoved(sbn: StatusBarNotification?) = refreshNotifs()

    private fun attach(list: List<MediaController>?) {
        controller?.unregisterCallback(cb)
        controller = list?.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
            ?: list?.firstOrNull()
        controller?.registerCallback(cb)
        DashState.controller = controller
        publish()
    }

    private fun publish() {
        val c = controller
        if (c == null) {
            DashState.music.value = MusicState()
            return
        }
        val m = c.metadata
        val art = m?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: m?.getBitmap(MediaMetadata.METADATA_KEY_ART)
        DashState.music.value = MusicState(
            title = m?.getString(MediaMetadata.METADATA_KEY_TITLE) ?: "",
            artist = m?.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: "",
            art = art,
            playing = c.playbackState?.state == PlaybackState.STATE_PLAYING
        )
    }

    private fun refreshNotifs() {
        val pm = packageManager
        val all = try { activeNotifications } catch (e: Exception) { emptyArray<StatusBarNotification>() }
        DashState.notifs.value = all
            .filter {
                it.packageName != packageName &&
                    !it.isOngoing &&
                    it.notification.category != Notification.CATEGORY_TRANSPORT &&
                    (it.notification.flags and Notification.FLAG_GROUP_SUMMARY) == 0
            }
            .sortedByDescending { it.postTime }
            .take(20)
            .map { sbn ->
                val ex = sbn.notification.extras
                val app = try {
                    pm.getApplicationLabel(pm.getApplicationInfo(sbn.packageName, 0)).toString()
                } catch (e: Exception) { sbn.packageName }
                NotifItem(
                    sbn.key, app,
                    ex.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: "",
                    ex.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: "",
                    sbn.postTime
                )
            }
    }
}

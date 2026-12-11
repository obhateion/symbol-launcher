package dev.simvol;

/** Exists only so Android lets the music widget see the current track. It does not read notifications. */
public final class MediaAccess extends android.service.notification.NotificationListenerService {}
